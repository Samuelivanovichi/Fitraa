package com.fitraa.domain.security;

import com.fitraa.domain.exception.ForbiddenOperationException;
import java.util.Objects;
import java.util.UUID;

public final class OwnershipGuard {

    private OwnershipGuard() {
    }

    public static void assertOwnedBy(UUID resourceOwnerId, UUID authenticatedUserId) {
        if (resourceOwnerId == null || authenticatedUserId == null || !Objects.equals(resourceOwnerId, authenticatedUserId)) {
            throw new ForbiddenOperationException("Você não tem permissão para acessar ou modificar este recurso.");
        }
    }
}
