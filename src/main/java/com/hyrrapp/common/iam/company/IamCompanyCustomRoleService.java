package com.hyrrapp.common.iam.company;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.common.iam.matrix.IamPermissionCatalogService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static com.hyrrapp.common.iam.company.IamCompanyModels.*;

@Service
@RequiredArgsConstructor
public class IamCompanyCustomRoleService {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final IamCompanySecurityService securityService;
    private final IamAdminSecurityService adminSecurityService;
    private final IamPermissionCatalogService catalogService;
    private final IamM54CompanyCustomRoleRepository customRoleRepository;
    private final IamM54CompanyGovernanceRequestRepository requestRepository;

    @Transactional(readOnly = true)
    public List<CompanyCustomRoleItem> listCompanyRoles(Long tenantId, UserPrincipal actor) {
        securityService.requireCompanyRead(tenantId, actor);
        List<CompanyCustomRoleItem> result = new ArrayList<>();

        for (CompanyRole builtIn : CompanyRole.values()) {
            result.add(new CompanyCustomRoleItem(
                    null,
                    tenantId,
                    builtIn.name(),
                    builtIn.name(),
                    "COMPANY",
                    "Platform-defined company role",
                    List.of(),
                    null,
                    "PLATFORM_DEFINED",
                    "PLATFORM",
                    true,
                    0L
            ));
        }

        for (IamM54CompanyCustomRoleEntity custom : customRoleRepository.findByTenantIdOrderByIdAsc(tenantId)) {
            result.add(new CompanyCustomRoleItem(
                    custom.getId(),
                    custom.getTenantId(),
                    custom.getRoleCode(),
                    custom.getName(),
                    custom.getClassification(),
                    custom.getDescription(),
                    parseKeys(custom.getPermissionKeysJson()),
                    custom.getSourceRoleCode(),
                    custom.getStatus(),
                    "COMPANY_CUSTOM",
                    false,
                    custom.getVersion()
            ));
        }
        return result;
    }

    @Transactional
    public CompanyGovernanceRequestItem submitCustomRoleRequest(
            Long tenantId,
            CompanyRequestKind kind,
            CustomRoleRequestPayload payload,
            UserPrincipal actor
    ) {
        securityService.revalidateForCompanyMutation(tenantId, actor, false);
        if (kind != CompanyRequestKind.CUSTOM_ROLE_CREATE
                && kind != CompanyRequestKind.CUSTOM_ROLE_CLONE
                && kind != CompanyRequestKind.CUSTOM_ROLE_UPDATE
                && kind != CompanyRequestKind.CUSTOM_ROLE_RETIRE) {
            throw new BadRequestException("Unsupported custom role request kind: " + kind);
        }

        String code = payload.roleCode().trim().toUpperCase(Locale.ROOT);
        if (adminSecurityService.isReservedRoleCode(code)) {
            throw new AccessDeniedException("Reserved platform role code cannot be used for company custom roles: " + code);
        }
        if (kind == CompanyRequestKind.CUSTOM_ROLE_CREATE && customRoleRepository.existsByTenantIdAndRoleCode(tenantId, code)) {
            throw new BadRequestException("Company custom role already exists: " + code);
        }

        // Enforce company permission ceiling: reject protected platform permissions
        List<String> keys = payload.permissionKeys() != null ? payload.permissionKeys() : List.of();
        for (String key : keys) {
            if (catalogService.isProtectedPermissionKey(key) || key.toLowerCase(Locale.ROOT).startsWith("iam.boundary.")) {
                throw new AccessDeniedException("Company permission ceiling exceeded; protected permission rejected: " + key);
            }
        }

        IamM54CompanyGovernanceRequestEntity saved = requestRepository.save(
                IamM54CompanyGovernanceRequestEntity.builder()
                        .requestCode("IAM-M54-CR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                        .tenantId(tenantId)
                        .requestKind(kind)
                        .targetIdentifier(code)
                        .payloadJson(toJson(payload))
                        .impactSummary(kind + " for company custom role " + code + " with " + keys.size() + " permission(s)")
                        .justification(payload.justification())
                        .requestedState("REQUESTED")
                        .approvedState("PENDING")
                        .executionState("NOT_EXECUTED")
                        .effectiveState("NOT_EFFECTIVE")
                        .status(CompanyRequestStatus.PENDING_APPROVAL)
                        .requesterId(actor.getId())
                        .correlationId(payload.correlationId())
                        .build()
        );

        securityService.recordAudit(actor, tenantId, kind.name() + "_REQUESTED", "COMPANY_CUSTOM_ROLE", code, "SUCCESS", payload.justification(), payload.correlationId());
        return IamCompanyAccessService.toResponse(saved);
    }

    private List<String> parseKeys(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            return MAPPER.readValue(raw, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }
}
