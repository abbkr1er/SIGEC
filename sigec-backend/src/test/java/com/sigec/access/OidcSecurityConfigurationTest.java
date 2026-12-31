package com.sigec.access;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import tools.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = OidcSecurityConfigurationTest.Probe.class)
@Import({OidcSecurityConfiguration.class, OidcSecurityConfigurationTest.Probe.class,
        IdentityCapabilitiesController.class, OidcSecurityConfigurationTest.FixtureReader.class})
class OidcSecurityConfigurationTest {
    private static final String ISSUER = "http://127.0.0.1:8080/realms/sigec-poc";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final KeyPair KEY = createKey();
    private static final HttpServer JWKS = startJwksServer();
    private static final AtomicBoolean ENABLED = new AtomicBoolean(true);

    @Autowired MockMvc mvc;

    @DynamicPropertySource
    static void jwksUri(DynamicPropertyRegistry registry) {
        registry.add("sigec.oidc.jwks-uri", () ->
                "http://127.0.0.1:" + JWKS.getAddress().getPort() + "/certs");
    }

    @AfterAll
    static void closeServer() {
        JWKS.stop(0);
    }

    @Test
    void apiRequiresValidSignedAccessToken() throws Exception {
        ENABLED.set(true);
        mvc.perform(get("/api/oidc-probe")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/oidc-probe").header("Authorization", "Bearer malformed"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/oidc-probe").header("Authorization", "Bearer " + token(ISSUER,
                List.of("sigec-api"), 300, -5, KEY))).andExpect(status().isOk());
        mvc.perform(get("/api/oidc-probe").header("Authorization", "Bearer " + token(
                "https://foreign.example.test", List.of("sigec-api"), 300, -5, KEY)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/oidc-probe").header("Authorization", "Bearer " + token(ISSUER,
                List.of("sigec-angular"), 300, -5, KEY))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/oidc-probe").header("Authorization", "Bearer " + token(ISSUER,
                List.of("sigec-api"), -300, -500, KEY))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/oidc-probe").header("Authorization", "Bearer " + token(ISSUER,
                List.of("sigec-api"), 300, 300, KEY))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/oidc-probe").header("Authorization", "Bearer " + token(ISSUER,
                List.of("sigec-api"), 300, -5, createKey()))).andExpect(status().isUnauthorized());
    }

    @Test
    void capabilitiesComeFromLocalReaderAndRevocationTakesEffectOnNextRequest() throws Exception {
        ENABLED.set(true);
        String bearer = "Bearer " + token(ISSUER, List.of("sigec-api"), 300, -5, KEY);
        mvc.perform(get("/api/v1/me/capabilities").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.personId").value("00000000-0000-0000-0000-000000000001"))
                .andExpect(jsonPath("$.allowedSections[0]").value("dossiers"))
                .andExpect(jsonPath("$.allowedSections.length()").value(1));
        ENABLED.set(false);
        mvc.perform(get("/api/v1/me/capabilities").header("Authorization", bearer))
                .andExpect(status().isForbidden());
    }

    private static String token(String issuer, List<String> audience, long expirationOffset,
            long notBeforeOffset, KeyPair signingKey) throws Exception {
        long now = Instant.now().getEpochSecond();
        String header = base64(JSON.writeValueAsBytes(Map.of("alg", "RS256", "typ", "JWT", "kid", "local-key")));
        String body = base64(JSON.writeValueAsBytes(Map.of(
                "iss", issuer, "aud", audience, "sub", "synthetic-subject",
                "iat", now - 10, "nbf", now + notBeforeOffset, "exp", now + expirationOffset)));
        String signed = header + "." + body;
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(signingKey.getPrivate());
        signature.update(signed.getBytes(StandardCharsets.US_ASCII));
        return signed + "." + base64(signature.sign());
    }

    private static HttpServer startJwksServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            RSAPublicKey publicKey = (RSAPublicKey) KEY.getPublic();
            byte[] jwks = JSON.writeValueAsBytes(Map.of("keys", List.of(Map.of(
                    "kty", "RSA", "kid", "local-key", "alg", "RS256", "use", "sig",
                    "n", base64(unsigned(publicKey.getModulus())),
                    "e", base64(unsigned(publicKey.getPublicExponent()))))));
            server.createContext("/certs", exchange -> {
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, jwks.length);
                try (var out = exchange.getResponseBody()) { out.write(jwks); }
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static byte[] unsigned(BigInteger value) {
        byte[] bytes = value.toByteArray();
        return bytes[0] == 0 ? Arrays.copyOfRange(bytes, 1, bytes.length) : bytes;
    }

    private static String base64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static KeyPair createKey() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    @RestController
    static class Probe {
        @GetMapping("/api/oidc-probe")
        String check() { return "ok"; }
    }

    @TestConfiguration
    static class FixtureReader {
        @Bean
        IdentityPermissions identityPermissions() {
            return new IdentityPermissions() {
                @Override
                public IdentitySnapshot resolve(String issuer, String subject) {
                    if (!ENABLED.get() || !ISSUER.equals(issuer) || !"synthetic-subject".equals(subject)) {
                        throw new org.springframework.security.access.AccessDeniedException("Inactive fixture");
                    }
                    return new IdentitySnapshot(
                            UUID.fromString("00000000-0000-0000-0000-000000000001"),
                            UUID.fromString("00000000-0000-0000-0000-000000000002"),
                            UUID.fromString("00000000-0000-0000-0000-000000000003"),
                            "INSTITUTION", UUID.fromString("00000000-0000-0000-0000-000000000004"),
                            UUID.fromString("00000000-0000-0000-0000-000000000005"),
                            "Synthetic bank", "ZZ", "bank",
                            Set.of(new IdentitySnapshot.Permission("OPEN", "ui.section.dossiers")));
                }

                @Override
                public boolean permitsInstitution(IdentitySnapshot identity, String action,
                        String resource, UUID institutionId) {
                    return false;
                }

                @Override
                public void requireRegulatoryApprover(IdentitySnapshot identity, UUID requestId) {
                    throw new org.springframework.security.access.AccessDeniedException("Fixture denies approval");
                }
            };
        }
    }
}
