package com.fitraa.domain.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fitraa.domain.exception.ForbiddenOperationException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OwnershipGuardTest {

    @Test
    void shouldAllowWhenOwnerMatchesAuthenticatedUser() {
        UUID userId = UUID.randomUUID();
        assertThatCode(() -> OwnershipGuard.assertOwnedBy(userId, userId))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldThrowForbiddenWhenOwnerDiffersFromAuthenticatedUser() {
        UUID ownerId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();

        assertThatThrownBy(() -> OwnershipGuard.assertOwnedBy(ownerId, otherUserId))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void shouldThrowForbiddenWhenEitherIdIsNull() {
        UUID userId = UUID.randomUUID();

        assertThatThrownBy(() -> OwnershipGuard.assertOwnedBy(null, userId))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> OwnershipGuard.assertOwnedBy(userId, null))
                .isInstanceOf(ForbiddenOperationException.class);
    }
}
