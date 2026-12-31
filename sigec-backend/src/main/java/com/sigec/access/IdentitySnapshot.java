package com.sigec.access;

import java.util.Set;
import java.util.UUID;

public record IdentitySnapshot(UUID personId, UUID accountId, UUID scopeId, String scopeKind,
        UUID institutionId, UUID countryId, String institution, String country, String profile,
        Set<Permission> permissions) {

    public record Permission(String action, String resource) { }

    public boolean hasPermission(String action, String resource) {
        return permissions.contains(new Permission(action, resource));
    }
}
