package com.sigec.access;

import java.util.UUID;

public interface IdentityPermissions {
    IdentitySnapshot resolve(String issuer, String subject);

    boolean permitsInstitution(IdentitySnapshot identity, String action, String resource,
            UUID institutionId);

    void requireRegulatoryApprover(IdentitySnapshot identity, UUID requestId);
}
