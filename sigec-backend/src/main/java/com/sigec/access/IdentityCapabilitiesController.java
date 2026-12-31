package com.sigec.access;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class IdentityCapabilitiesController {
    public static final String IDENTITY_ATTRIBUTE = "sigec.authorizedIdentity";
    private static final List<String> SECTIONS = List.of(
            "overview", "operations", "dossiers", "transfers", "repatriations",
            "retrocession", "allocation", "tasks", "tracking", "regulatory", "compliance",
            "alerts", "reports", "reconciliation", "referentials", "institutions",
            "access", "audit", "notifications", "integrations");

    @GetMapping("/api/v1/me/capabilities")
    public ResponseEntity<Capabilities> current(HttpServletRequest request) {
        if (!(request.getAttribute(IDENTITY_ATTRIBUTE) instanceof IdentitySnapshot identity)) {
            throw new AccessDeniedException("Identity unavailable");
        }
        List<String> allowed = SECTIONS.stream()
                .filter(section -> identity.hasPermission("OPEN", "ui.section." + section)).toList();
        Capabilities body = new Capabilities(identity.personId(), identity.profile(),
                identity.institution(), identity.country(), allowed);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    public record Capabilities(UUID personId, String profile, String institution,
            String country, List<String> allowedSections) { }
}
