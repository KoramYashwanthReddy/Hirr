package com.hyrrapp.common.iam.admin;

import com.hyrrapp.common.audit.dto.RecordAuditEventRequest;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class IamAdminSecurityService {

    public static final Set<Role> READ_ROLES = Set.of(
            Role.SUPER_ADMIN,
            Role.SYSTEM_ADMIN,
            Role.SECURITY_ADMIN,
            Role.AUDIT_ADMIN,
            Role.COMPLIANCE_ADMIN,
            Role.ADMIN
    );

    public static final Set<Role> READ_ONLY_ROLES = Set.of(
            Role.AUDIT_ADMIN,
            Role.COMPLIANCE_ADMIN
    );

    public static final Set<Role> MUTATION_ROLES = Set.of(
            Role.SUPER_ADMIN,
            Role.SYSTEM_ADMIN,
            Role.SECURITY_ADMIN
    );

    public static final Set<String> RESERVED_ROLE_CODES = Set.of(
            "SUPER_ADMIN",
            "SYSTEM_ADMIN",
            "SECURITY_ADMIN",
            "AUDIT_ADMIN",
            "COMPLIANCE_ADMIN",
            "ADMIN"
    );

    private final UserRepository userRepository;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final IamAdminActivityHistoryRepository activityHistoryRepository;
    private final EnterpriseAuditIntegrityService enterpriseAuditIntegrityService;
    private final JdbcTemplate jdbcTemplate;

    public void requireReadAccess(Long tenantId, UserPrincipal actor) {
        requireTrustedPrincipal(actor);
        if (tenantId == null) {
            if (actor.getRole() == null || !READ_ROLES.contains(actor.getRole())) {
                throw new AccessDeniedException("Platform IAM administration access is restricted");
            }
            return;
        }
        Long contextTenantId = TenantContextHolder.getTenantId();
        if (contextTenantId != null && !contextTenantId.equals(tenantId)) {
            throw new AccessDeniedException("Verified tenant context mismatch");
        }
        if (actor.getRole() != null && READ_ROLES.contains(actor.getRole())) {
            return;
        }
        tenantAuthorizationService.validateTenantAccess(tenantId, actor);
    }

    public User revalidateForMutation(Long tenantId, UserPrincipal actor) {
        requireTrustedPrincipal(actor);
        if (actor.getRole() == null || READ_ONLY_ROLES.contains(actor.getRole()) || !MUTATION_ROLES.contains(actor.getRole())) {
            throw new AccessDeniedException("Administrative role does not permit IAM governance mutations");
        }
        User persisted = userRepository.findById(actor.getId())
                .orElseThrow(() -> new AccessDeniedException("Authoritative actor account not found"));
        if (!persisted.isActive() || persisted.isDeleted()) {
            throw new AccessDeniedException("Actor account is inactive or deleted");
        }
        if (persisted.getAccountExpiryDate() != null && persisted.getAccountExpiryDate().isBefore(LocalDate.now())) {
            throw new AccessDeniedException("Actor account is expired");
        }
        if (persisted.getRole() != actor.getRole() || !MUTATION_ROLES.contains(persisted.getRole())) {
            throw new AccessDeniedException("Actor role revalidation failed");
        }
        if (tenantId != null) {
            Long contextTenantId = TenantContextHolder.getTenantId();
            if (contextTenantId != null && !contextTenantId.equals(tenantId)) {
                throw new AccessDeniedException("Verified tenant context mismatch");
            }
            tenantAuthorizationService.validateTenantAccess(tenantId, actor);
        }
        return persisted;
    }

    public void requireTrustedPrincipal(UserPrincipal actor) {
        if (actor == null || actor.getId() == null || !actor.isEnabled() || !actor.isAccountNonLocked()
                || !actor.isAccountNonExpired() || !actor.isCredentialsNonExpired()) {
            throw new AccessDeniedException("Eligible trusted authentication is required");
        }
    }

    public boolean isReadOnly(UserPrincipal actor) {
        return actor != null && actor.getRole() != null && READ_ONLY_ROLES.contains(actor.getRole());
    }

    public boolean isReservedRoleCode(String roleCode) {
        return roleCode != null && RESERVED_ROLE_CODES.contains(roleCode.trim().toUpperCase());
    }

    public boolean hasActiveGovernanceEnrollment(Long userId) {
        if (userId == null) {
            return false;
        }
        try {
            Integer count = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*) FROM iam_governance_enrollments
                    WHERE principal_id = ?
                      AND status = 'ACTIVE'
                      AND valid_from <= CURRENT_TIMESTAMP
                      AND (valid_until IS NULL OR valid_until > CURRENT_TIMESTAMP)
                    """,
                    Integer.class,
                    userId
            );
            return count != null && count > 0;
        } catch (Exception ex) {
            return false;
        }
    }

    public IamAdminModels.RoleCapabilitySummary capabilities(UserPrincipal actor) {
        requireTrustedPrincipal(actor);
        boolean canView = actor.getRole() != null && READ_ROLES.contains(actor.getRole());
        boolean readOnly = isReadOnly(actor);
        boolean canMutate = !readOnly && actor.getRole() != null && MUTATION_ROLES.contains(actor.getRole());
        return new IamAdminModels.RoleCapabilitySummary(
                actor.getRole() != null ? actor.getRole().name() : "UNKNOWN",
                canView,
                canView,
                canMutate,
                canMutate,
                false, // Publish/activation remains fail-closed until IAM-R1..IAM-R6 are closed
                readOnly,
                true,
                List.of(
                        "IAM-R1..IAM-R6 canonical registry activation gates remain NO-GO",
                        "RoleRegistryAuthorityService.activate fails closed until independent canonical-person verifier is integrated",
                        "Protected/reserved system role mutations are blocked by policy",
                        "Delegation (Policy V1.0.0) and Redis remain disabled"
                ),
                Map.of(
                        "requested", "Tracked on iam_admin_role_change_requests (REQUESTED)",
                        "approved", "Requires independent approver != requester (APPROVED)",
                        "published", "Blocked fail-closed until IAM-R1..IAM-R6 gates close (NOT_PUBLISHED)",
                        "effective", "Never activated by dashboard or request UI alone (NOT_EFFECTIVE)"
                )
        );
    }

    public void recordActivity(
            UserPrincipal actor,
            Long tenantId,
            String actionType,
            String targetType,
            String targetId,
            String outcome,
            String reason,
            String correlationId,
            String metadataJson
    ) {
        String eventCode = "IAM-M51-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String roleName = actor.getRole() != null ? actor.getRole().name() : "UNKNOWN";
        activityHistoryRepository.save(IamAdminActivityHistoryEntity.builder()
                .eventCode(eventCode)
                .tenantId(tenantId)
                .actorId(actor.getId())
                .actorRole(roleName)
                .actionType(actionType)
                .targetType(targetType)
                .targetId(targetId)
                .outcome(outcome)
                .reason(reason)
                .correlationId(correlationId)
                .metadataJson(metadataJson == null || metadataJson.isBlank() ? "{}" : metadataJson)
                .occurredAt(Instant.now())
                .build());

        try {
            enterpriseAuditIntegrityService.recordEvent(
                    RecordAuditEventRequest.builder()
                            .eventType("IAM_ADMIN_" + actionType)
                            .eventCategory("SECURITY")
                            .actorType("USER")
                            .actorId(actor.getId().toString())
                            .companyId(tenantId)
                            .targetResourceType(targetType)
                            .targetResourceId(targetId)
                            .action(actionType)
                            .outcome(outcome)
                            .reason(reason)
                            .correlationId(correlationId)
                            .sourceComponent("IAM_ADMIN_CONSOLE_M51")
                            .metadata(Map.of("eventCode", eventCode))
                            .eventTimestamp(Instant.now())
                            .build(),
                    actor.getUsername(),
                    roleName
            );
        } catch (Exception ignored) {
            // Primary Module 51 append-only audit record is already persisted above.
        }
    }

    public String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "***";
        }
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***" + (at >= 0 ? email.substring(at) : "");
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    public String maskActorId(Long actorId) {
        if (actorId == null) {
            return "USR-***";
        }
        String raw = actorId.toString();
        if (raw.length() <= 2) {
            return "USR-**" + raw;
        }
        return "USR-***" + raw.substring(raw.length() - 2);
    }
}
