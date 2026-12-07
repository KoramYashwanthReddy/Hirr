package com.hyrrapp.modules.customersuccess;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.customersuccess.service.CustomerSuccessOwnerResolver;
import com.hyrrapp.modules.support.identity.entity.SupportRole;
import com.hyrrapp.modules.support.identity.entity.SupportRoleAssignmentEntity;
import com.hyrrapp.modules.support.identity.entity.SupportScopeType;
import com.hyrrapp.modules.support.identity.repository.SupportRoleAssignmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerSuccessOwnerResolverTest {
    @Mock UserRepository users;
    @Mock SupportRoleAssignmentRepository assignments;
    @InjectMocks CustomerSuccessOwnerResolver resolver;

    @Test
    void acceptsActiveCompanyScopedManagerAndUsesCanonicalIdentity() {
        when(users.findById(7L)).thenReturn(Optional.of(user(7L, Role.USER, true)));
        when(assignments.findActiveAssignmentsForUser(7L)).thenReturn(List.of(assignment("42", null)));

        var owner = resolver.resolve(7L, 42L);

        assertEquals("Real Manager", owner.name());
        assertEquals("real@example.test", owner.email());
    }

    @Test
    void rejectsOtherCompanyAndExpiredAssignments() {
        when(users.findById(7L)).thenReturn(Optional.of(user(7L, Role.USER, true)));
        when(assignments.findActiveAssignmentsForUser(7L)).thenReturn(List.of(assignment("41", null)));
        assertThrows(AccessDeniedException.class, () -> resolver.resolve(7L, 42L));

        when(assignments.findActiveAssignmentsForUser(7L)).thenReturn(List.of(assignment("42", LocalDateTime.now().minusDays(1))));
        assertThrows(AccessDeniedException.class, () -> resolver.resolve(7L, 42L));

        var futureAssignment = assignment("42", null);
        futureAssignment.setEffectiveFrom(LocalDateTime.now().plusDays(1));
        when(assignments.findActiveAssignmentsForUser(7L)).thenReturn(List.of(futureAssignment));
        assertThrows(AccessDeniedException.class, () -> resolver.resolve(7L, 42L));
    }

    @Test
    void rejectsInactiveCanonicalUserEvenWithGlobalRole() {
        when(users.findById(7L)).thenReturn(Optional.of(user(7L, Role.CUSTOMER_SUCCESS_MANAGER, false)));
        assertThrows(AccessDeniedException.class, () -> resolver.resolve(7L, 42L));
        verifyNoInteractions(assignments);
    }

    private User user(Long id, Role role, boolean active) {
        return User.builder().id(id).firstName("Real").lastName("Manager")
                .email("real@example.test").role(role).active(active).build();
    }

    private SupportRoleAssignmentEntity assignment(String scopeId, LocalDateTime expiry) {
        return SupportRoleAssignmentEntity.builder().userId(7L)
                .supportRole(SupportRole.CUSTOMER_SUCCESS_MANAGER)
                .scopeType(SupportScopeType.COMPANY).scopeId(scopeId)
                .effectiveFrom(LocalDateTime.now().minusDays(2))
                .expiresAt(expiry).build();
    }
}
