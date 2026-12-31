package com.sigec.notification;

import com.sigec.notification.SmtpOutboxDispatcher.OutboundMail;
import com.sigec.notification.SmtpOutboxDispatcher.SmtpGateway;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Minimal SMTP client restricted to the private Mailpit test service or loopback. */
public final class MailpitSmtpGateway implements SmtpGateway {

    private final String host;
    private final int port;

    public MailpitSmtpGateway(String host, int port) {
        if (!("mailpit".equals(host) || "localhost".equals(host) || "127.0.0.1".equals(host))
                || port < 1 || port > 65535) {
            throw new IllegalArgumentException("Only the local Mailpit test service is allowed");
        }
        this.host = host;
        this.port = port;
    }

    @Override
    public void send(OutboundMail mail) throws IOException {
        if (!controlled(mail.sender()) || !controlled(mail.recipient())
                || mail.messageId() == null || !mail.messageId().matches("[a-f0-9-]+@sigec\\.example\\.test")) {
            throw new IOException("Mail destination is outside the test domain");
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 5000);
            socket.setSoTimeout(5000);
            BufferedReader input = new BufferedReader(new InputStreamReader(socket.getInputStream(),
                    StandardCharsets.UTF_8));
            BufferedWriter output = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(),
                    StandardCharsets.UTF_8));
            expect(input, 220);
            command(output, input, "HELO sigec.local", 250);
            command(output, input, "MAIL FROM:<" + mail.sender() + ">", 250);
            command(output, input, "RCPT TO:<" + mail.recipient() + ">", 250);
            command(output, input, "DATA", 354);
            output.write("From: <" + mail.sender() + ">\r\n");
            output.write("To: <" + mail.recipient() + ">\r\n");
            output.write("Subject: =?UTF-8?B?" + Base64.getEncoder().encodeToString(
                    mail.subject().getBytes(StandardCharsets.UTF_8)) + "?=\r\n");
            output.write("Message-ID: <" + mail.messageId() + ">\r\n");
            output.write("MIME-Version: 1.0\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n");
            for (String line : mail.body().split("\\R", -1)) {
                output.write(line.startsWith(".") ? "." + line : line);
                output.write("\r\n");
            }
            output.write(".\r\n");
            output.flush();
            expect(input, 250);
        }
    }

    private static boolean controlled(String address) {
        return address != null && address.length() <= 254
                && address.matches("[A-Za-z0-9._+-]+@(?:[A-Za-z0-9-]+\\.)*example\\.test");
    }

    private static void command(BufferedWriter output, BufferedReader input, String command,
            int expected) throws IOException {
        output.write(command + "\r\n");
        output.flush();
        expect(input, expected);
    }

    private static void expect(BufferedReader input, int expected) throws IOException {
        for (int lineCount = 0; lineCount < 100; lineCount++) {
            String line = input.readLine();
            if (line == null || line.length() < 4 || !line.substring(0, 3).matches("[0-9]{3}")) {
                throw new IOException("Invalid SMTP reply");
            }
            int code = Integer.parseInt(line.substring(0, 3));
            if (line.charAt(3) == ' ') {
                if (code != expected) {
                    throw new IOException("SMTP rejected command: " + code);
                }
                return;
            }
            if (line.charAt(3) != '-') {
                throw new IOException("Invalid SMTP reply continuation");
            }
        }
        throw new IOException("SMTP reply too long");
    }
}
