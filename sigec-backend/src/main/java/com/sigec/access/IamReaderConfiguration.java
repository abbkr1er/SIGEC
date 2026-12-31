package com.sigec.access;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class IamReaderConfiguration {

    @Bean
    @ConditionalOnProperty("SIGEC_IAM_JDBC_URL")
    IdentityPermissions identityPermissions(
            @Value("${SIGEC_IAM_JDBC_URL}") String jdbcUrl,
            @Value("${SIGEC_IAM_USERNAME}") String username,
            @Value("${SIGEC_IAM_PASSWORD_FILE}") String passwordFile) throws IOException, SQLException {
        PGSimpleDataSource source = new PGSimpleDataSource();
        source.setURL(jdbcUrl);
        source.setUser(username);
        source.setPassword(Files.readString(Path.of(passwordFile), StandardCharsets.UTF_8).stripTrailing());
        try (var connection = source.getConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                        SELECT pg_has_role(current_user, 'sigec_identity_reader', 'MEMBER')
                          AND NOT r.rolsuper AND NOT r.rolcreaterole AND NOT r.rolcreatedb
                          AND has_table_privilege(current_user, 'access.account', 'SELECT')
                          AND NOT has_table_privilege(current_user, 'access.account', 'UPDATE')
                        FROM pg_roles r WHERE r.rolname = current_user
                        """)) {
            if (!result.next() || !result.getBoolean(1)) {
                throw new IllegalStateException("IAM connection must use the read-only identity role");
            }
        }
        return new JdbcIdentityPermissions(source);
    }
}
