package com.hyrrapp.common.iam.company;

import com.hyrrapp.common.audit.dto.RecordAuditEventRequest;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class IamCompanySecurityService {

    public static final Set<CompanyRole> COMPANY_ADMIN_ROLES = Set.of(
            CompanyRole.COMPANY_OWNER,
            CompanyRole.COMPANY_ADMIN
    );

    private final TenantAuthorizationService tenantAuthorizationService;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final IamAdminSecurityService adminSecurityService;
    private final IamM54AuditHistoryRepository auditHistoryRepository;
    private final EnterpriseAuditIntegrityService enterpriseAuditIntegrityService;

    public void requireCompanyRead(Long tenantId, UserPrincipal actor) {
        adminSecurityService.requireTrustedPrincipal(actor);
        if (tenantId == null || tenantId <= 0) {
            throw new BadRequestException("Valid company tenantId is required");
        }
        Long contextTenant = TenantContextHolder.getTenantId();
        if (contextTenant != null && !contextTenant.equals(tenantId)) {
            throw new AccessDeniedException("Cross-company tenant context mismatch");
        }
        if (actor.getRole() != null && IamAdminSecurityService.READ_ROLES.contains(actor.getRole())) {
            return;
        }
        tenantAuthorizationService.validateTenantAccess(tenantId, actor);
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(tenantId, actor.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("Active company membership is required"));
        if (member.getRole() == null || !COMPANY_ADMIN_ROLES.contains(member.getRole())) {
            throw new AccessDeniedException("Company administration authority is required");
        }
    }

    public User revalidateForCompanyMutation(Long tenantId, UserPrincipal actor, boolean ownerOnly) {
        requireCompanyRead(tenantId, actor);
        if (adminSecurityService.isReadOnly(actor)) {
            throw new AccessDeniedException("Read-only governance roles cannot mutate company state");
        }
        User persisted = userRepository.findById(actor.getId())
                .orElseThrow(() -> new AccessDeniedException("Authoritative actor account not found"));
        if (!persisted.isActive() || persisted.isDeleted()) {
            throw new AccessDeniedException("Actor account is inactive or deleted");
        }
        if (persisted.getAccountExpiryDate() != null && persisted.getAccountExpiryDate().isBefore(LocalDate.now())) {
            throw new AccessDeniedException("Actor account is expired");
        }
        boolean isPlatformMutator = persisted.getRole() != null && IamAdminSecurityService.MUTATION_ROLES.contains(persisted.getRole());
        if (!isPlatformMutator) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(tenantId, actor.getId())
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .orElseThrow(() -> new AccessDeniedException("Active company membership is required"));
            if (ownerOnly && member.getRole() != CompanyRole.COMPANY_OWNER) {
                throw new AccessDeniedException("Company owner authority is required for ownership transfer");
            }
            if (!COMPANY_ADMIN_ROLES.contains(member.getRole())) {
                throw new AccessDeniedException("Company administration authority is required");
            }
        }
        return persisted;
    }

    public boolean isReadOnly(UserPrincipal actor) {
        return adminSecurityService.isReadOnly(actor);
    }

    public String maskEmail(String email) {
        return adminSecurityService.maskEmail(email);
    }

    public String maskActorId(Long id) {
        return adminSecurityService.maskActorId(id);
    }

    public void recordAudit(
            UserPrincipal actor,
            Long tenantId,
            String actionType,
            String targetType,
            String targetId,
            String outcome,
            String reason,
            String correlationId
    ) {
        String eventCode = "IAM-M54-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String roleName = actor.getRole() != null ? actor.getRole().name() : "UNKNOWN";
        auditHistoryRepository.save(IamM54AuditHistoryEntity.builder()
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
                .metadataJson("{\"eventCode\":\"" + eventCode + "\"}")
                .occurredAt(Instant.now())
                .build());
        try {
            enterpriseAuditIntegrityService.recordEvent(
                    RecordAuditEventRequest.builder()
                            .eventType("IAM_COMPANY_" + actionType)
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
                            .sourceComponent("IAM_COMPANY_M54")
                            .metadata(Map.of("eventCode", eventCode))
                            .eventTimestamp(Instant.now())
                            .build(),
                    actor.getUsername(),
                    roleName
            );
        } catch (Exception ignored) {
            // Append-only M54 audit record already persisted
        }
    }
}
