package com.sigec.access;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

/** Explicit local fixture command; its name excludes it from the normal test suite. */
class LocalDemoBootstrap {
    @Test
    void migrateOnlyTheLoopbackDemoDatabase() throws Exception {
        if (!Boolean.getBoolean("sigec.demo.local")) {
            throw new IllegalStateException("Explicit sigec.demo.local flag required");
        }
        Path cwd = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        Path secret = cwd.resolve(".secrets/postgres-password");
        if (!Files.isRegularFile(secret)) secret = cwd.getParent().resolve(".secrets/postgres-password");
        String password = Files.readString(secret).trim();
        Flyway flyway = Flyway.configure().dataSource(
                "jdbc:postgresql://127.0.0.1:55432/sigec_demo", "sigec_owner", password).load();
        flyway.migrate();
        flyway.validate();
        assertEquals("008", flyway.info().current().getVersion().getVersion());
    }
}
