package com.hyrrapp.modules.customersuccess.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.identity.entity.SupportRole;
import com.hyrrapp.modules.support.identity.entity.SupportScopeType;
import com.hyrrapp.modules.support.identity.repository.SupportRoleAssignmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class CustomerSuccessOwnerResolver {

    private final UserRepository userRepository;
    private final SupportRoleAssignmentRepository assignmentRepository;

    public Owner resolve(Long userId, Long companyId) {
        if (userId == null || companyId == null) {
            throw new IllegalArgumentException("Owner and company are required");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Customer-success owner does not exist"));
        if (!user.isActive() || user.isDeleted() || !user.isEnabled()
                || "LOCKED".equalsIgnoreCase(user.getStatus())
                || "SUSPENDED".equalsIgnoreCase(user.getStatus())
                || (user.getAccountExpiryDate() != null && user.getAccountExpiryDate().isBefore(LocalDate.now()))) {
            throw new AccessDeniedException("Customer-success owner is not active");
        }

        LocalDateTime now = LocalDateTime.now();
        boolean assigned = user.getRole() == Role.CUSTOMER_SUCCESS_MANAGER
                || assignmentRepository.findActiveAssignmentsForUser(userId).stream()
                .anyMatch(a -> a.getSupportRole() == SupportRole.CUSTOMER_SUCCESS_MANAGER
                        && (a.getEffectiveFrom() == null || !a.getEffectiveFrom().isAfter(now))
                        && (a.getExpiresAt() == null || a.getExpiresAt().isAfter(now))
                        && (a.getScopeType() == SupportScopeType.GLOBAL
                        || (a.getScopeType() == SupportScopeType.COMPANY
                        && String.valueOf(companyId).equals(a.getScopeId()))));
        if (!assigned) {
            throw new AccessDeniedException("User has no active customer-success assignment for this company");
        }
        String name = user.getName();
        if (name == null || name.isBlank()) name = user.getEmail();
        return new Owner(user.getId(), name, user.getEmail());
    }

    public record Owner(Long id, String name, String email) {}
}
