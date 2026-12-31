package com.sigec.access;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class OidcSecurityConfiguration {

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http,
            ObjectProvider<IdentityPermissions> identityReader) throws Exception {
        return http
                .csrf(csrf -> csrf.disable()) // Bearer-only API; no browser cookie authenticates requests.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api", "/api/**").access((authentication, context) -> {
                            if (!(authentication.get() instanceof JwtAuthenticationToken token)) {
                                return new AuthorizationDecision(false);
                            }
                            IdentityPermissions reader = identityReader.getIfAvailable();
                            if (reader == null) return new AuthorizationDecision(false);
                            try {
                                IdentitySnapshot identity = reader.resolve(
                                        token.getToken().getIssuer().toString(), token.getToken().getSubject());
                                context.getRequest().setAttribute(
                                        IdentityCapabilitiesController.IDENTITY_ATTRIBUTE, identity);
                                return new AuthorizationDecision(true);
                            } catch (RuntimeException exception) {
                                return new AuthorizationDecision(false);
                            }
                        })
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder(
            @Value("${sigec.oidc.issuer}") String issuer,
            @Value("${sigec.oidc.jwks-uri}") String jwksUri) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwksUri)
                .jwsAlgorithm(SignatureAlgorithm.RS256).build();
        decoder.setJwtValidator(tokenValidator(issuer));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> tokenValidator(String issuer) {
        OAuth2TokenValidator<Jwt> defaults = JwtValidators.createDefaultWithIssuer(issuer);
        return jwt -> {
            OAuth2TokenValidatorResult defaultResult = defaults.validate(jwt);
            if (defaultResult.hasErrors()) return defaultResult;
            List<String> audiences = jwt.getAudience();
            return audiences != null && audiences.contains("sigec-api")
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid audience", null));
        };
    }
}
