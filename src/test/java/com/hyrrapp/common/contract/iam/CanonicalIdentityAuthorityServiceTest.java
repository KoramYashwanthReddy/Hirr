package com.hyrrapp.common.contract.iam;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CanonicalIdentityAuthorityServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final CanonicalIdentityAuthorityService service = new CanonicalIdentityAuthorityService(users);

    private UserPrincipal principal() {
        return UserPrincipal.builder().id(42L).email("user@example.test").role(Role.USER)
                .credentialVersion(3).enabled(true).accountNonLocked(true)
                .supportRoles(Set.of()).authorities(List.of()).build();
    }

    private User storedUser() {
        return User.builder().id(42L).email("user@example.test").role(Role.USER)
                .credentialVersion(3).active(true).deleted(false).status("ACTIVE").build();
    }

    @Test
    void resolvesOnlyMatchingStoredIdentityUsingImmutableId() {
        when(users.findById(42L)).thenReturn(Optional.of(storedUser()));
        var view = service.resolve(principal());
        assertEquals("42", view.principal().identity().value());
        assertEquals("CORE_APPLICATION", view.principal().identity().namespace());
        assertEquals(CanonicalSecurityContracts.IdentityStatus.ACTIVE, view.principal().identity().status());
        assertNull(view.principal().authenticatedAt());
        assertNotEquals("user@example.test", view.principal().identity().value());
        verify(users).findById(42L);
        assertFalse(service.authorityStatus().productionActivationEnabled());
    }

    @Test
    void rejectsDeletedOrMissingIdentity() {
        when(users.findById(42L)).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> service.resolve(principal()));
        User deleted = storedUser();
        deleted.setDeleted(true);
        when(users.findById(42L)).thenReturn(Optional.of(deleted));
        assertThrows(AccessDeniedException.class, () -> service.resolve(principal()));
    }

    @Test
    void rejectsStaleRoleCredentialVersionAndEmail() {
        User stored = storedUser();
        when(users.findById(42L)).thenReturn(Optional.of(stored));
        stored.setRole(Role.ADMIN);
        assertThrows(AccessDeniedException.class, () -> service.resolve(principal()));
        stored.setRole(Role.USER);
        stored.setCredentialVersion(4);
        assertThrows(AccessDeniedException.class, () -> service.resolve(principal()));
        stored.setCredentialVersion(3);
        stored.setEmail("other@example.test");
        assertThrows(AccessDeniedException.class, () -> service.resolve(principal()));
    }

    @Test
    void rejectsInactivePrincipalBeforeRepositoryLookup() {
        UserPrincipal inactive = UserPrincipal.builder().id(42L).email("user@example.test")
                .role(Role.USER).enabled(false).accountNonLocked(true).build();
        assertThrows(AccessDeniedException.class, () -> service.resolve(inactive));
        assertThrows(AccessDeniedException.class, () -> service.resolve(null));
        verifyNoInteractions(users);
    }
}
