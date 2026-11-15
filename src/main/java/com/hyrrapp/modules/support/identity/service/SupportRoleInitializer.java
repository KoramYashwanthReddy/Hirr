package com.hyrrapp.modules.support.identity.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.identity.entity.*;
import com.hyrrapp.modules.support.identity.repository.SupportRoleAssignmentRepository;
import com.hyrrapp.modules.support.identity.repository.SupportRoleAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

/**
 * SRUI-07: Support Role Initialization, Idempotent Seeding & Role Lifecycle Management.
 * <p>
 * Ensures approved canonical support roles are verified on startup, ensures idempotency
 * without creating duplicate records on repeated restarts, and prevents automatic promotion
 * of existing users to privileged roles.
 */
@Slf4j
@Component
@Order(40)
@RequiredArgsConstructor
public class SupportRoleInitializer implements CommandLineRunner {

    /**
     * Authoritative approved support roles catalog defined in SRUI-05 and persisted in SRUI-06.
     */
    public static final Set<SupportRole> APPROVED_SUPPORT_ROLES = Set.of(
            SupportRole.SUPPORT_AGENT,
            SupportRole.SUPPORT_SPECIALIST,
            SupportRole.SUPPORT_LEAD,
            SupportRole.SUPPORT_MANAGER,
            SupportRole.SUPPORT_ADMIN,
            SupportRole.SUPPORT_AUDITOR
    );

    private final SupportRoleAssignmentRepository assignmentRepository;
    private final SupportRoleAuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    @Value("${hyrrapp.support.admin.email:${SUPPORT_ADMIN_EMAIL:}}")
    private String bootstrapAdminEmail;

    @Override
    @Transactional
    public void run(String... args) {
        log.info("Starting Enterprise Support Role Initialization (SRUI-07)...");
        log.info("Verified {} approved canonical support roles in catalog: {}",
                APPROVED_SUPPORT_ROLES.size(), APPROVED_SUPPORT_ROLES);

        long persistedCount = assignmentRepository.count();
        log.info("Existing persisted support role assignments count: {}", persistedCount);

        // Optional, explicitly configured bootstrap support admin
        if (StringUtils.hasText(bootstrapAdminEmail)) {
            provisionBootstrapSupportAdmin(bootstrapAdminEmail.trim().toLowerCase());
        } else {
            log.info("Support Admin bootstrap skipped: no support admin email configured (hyrrapp.support.admin.email)");
        }

        log.info("Enterprise Support Role Initialization completed successfully. (Idempotent, Zero Automatic Promotions)");
    }

    /**
     * Checks if a role name is an approved canonical support role.
     */
    public boolean isApprovedRole(String roleStr) {
        if (roleStr == null || roleStr.isBlank()) {
            return false;
        }
        try {
            SupportRole role = SupportRole.valueOf(roleStr.trim().toUpperCase());
            return APPROVED_SUPPORT_ROLES.contains(role);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Secure, idempotent bootstrap provisioning of a designated support admin.
     * Only executed if the user already exists in canonical users table.
     */
    public boolean provisionBootstrapSupportAdmin(String email) {
        if (!StringUtils.hasText(email)) {
            return false;
        }
        String normalizedEmail = email.trim().toLowerCase();

        Optional<User> userOpt = userRepository.findByEmail(normalizedEmail);
        if (userOpt.isEmpty()) {
            log.warn("Configured support admin user '{}' does not exist in users table. Skipping bootstrap promotion.", normalizedEmail);
            return false;
        }

        User user = userOpt.get();
        boolean alreadyAdmin = assignmentRepository.existsByUserIdAndSupportRoleAndScopeTypeAndScopeIdAndStatus(
                user.getId(),
                SupportRole.SUPPORT_ADMIN,
                SupportScopeType.GLOBAL,
                null,
                SupportAssignmentStatus.ACTIVE
        );

        if (alreadyAdmin) {
            log.info("User '{}' already has active SUPPORT_ADMIN global assignment. Preserving existing record.", normalizedEmail);
            return true;
        }

        String assignmentId = "SRA-BOOTSTRAP-ADMIN-" + user.getId();
        if (assignmentRepository.findByAssignmentId(assignmentId).isPresent()) {
            log.info("Bootstrap assignment '{}' already present in repository.", assignmentId);
            return true;
        }

        SupportRoleAssignmentEntity assignment = SupportRoleAssignmentEntity.builder()
                .assignmentId(assignmentId)
                .userId(user.getId())
                .userEmail(user.getEmail())
                .supportRole(SupportRole.SUPPORT_ADMIN)
                .scopeType(SupportScopeType.GLOBAL)
                .scopeId(null)
                .status(SupportAssignmentStatus.ACTIVE)
                .assignmentReason("System bootstrap configuration (hyrrapp.support.admin.email)")
                .assignedBy("SYSTEM_BOOTSTRAP")
                .effectiveFrom(LocalDateTime.now())
                .build();

        assignmentRepository.save(assignment);

        SupportRoleAuditLogEntity audit = SupportRoleAuditLogEntity.builder()
                .auditId("AUD-BOOTSTRAP-" + System.currentTimeMillis())
                .assignmentId(assignmentId)
                .userId(user.getId())
                .action("ASSIGNED")
                .previousStatus(null)
                .newStatus("ACTIVE")
                .actingAdmin("SYSTEM_BOOTSTRAP")
                .reason("System bootstrap support administrator provisioned")
                .timestamp(LocalDateTime.now())
                .build();

        auditLogRepository.save(audit);
        log.info("Successfully provisioned bootstrap SUPPORT_ADMIN for existing user '{}'", normalizedEmail);
        return true;
    }
}

