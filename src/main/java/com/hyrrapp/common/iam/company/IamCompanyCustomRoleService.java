package com.hyrrapp.common.iam.company;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.iam.admin.IamAdminSecurityService;
import com.hyrrapp.common.iam.matrix.IamPermissionCatalogService;
import com.hyrrapp.common.iam.matrix.IamMatrixModels.PermissionCatalogItem;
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

        if (payload == null || payload.roleCode() == null) {
            throw new BadRequestException("Company custom role code is required");
        }
        String code = payload.roleCode().trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z][A-Z0-9_]{2,79}")) {
            throw new BadRequestException("Invalid company custom role code");
        }
        if (code.startsWith("ROLE_") || adminSecurityService.isReservedRoleCode(code)) {
            throw new AccessDeniedException("Reserved platform role code cannot be used for company custom roles: " + code);
        }
        boolean newRole = kind == CompanyRequestKind.CUSTOM_ROLE_CREATE || kind == CompanyRequestKind.CUSTOM_ROLE_CLONE;
        if (newRole && customRoleRepository.existsByTenantIdAndRoleCode(tenantId, code)) {
            throw new BadRequestException("Company custom role already exists: " + code);
        }
        if (!newRole) {
            IamM54CompanyCustomRoleEntity target = customRoleRepository.findByTenantIdAndRoleCode(tenantId, code)
                    .orElseThrow(() -> new BadRequestException("Company custom role does not exist: " + code));
            if ("RETIRED".equals(target.getStatus())) {
                throw new BadRequestException("Retired company custom role cannot be modified");
            }
        }

        String sourceCode = payload.sourceRoleCode() == null ? null
                : payload.sourceRoleCode().trim().toUpperCase(Locale.ROOT);
        if (kind == CompanyRequestKind.CUSTOM_ROLE_CLONE) {
            if (sourceCode == null || !sourceCode.matches("[A-Z][A-Z0-9_]{2,79}") || sourceCode.equals(code)) {
                throw new BadRequestException("A distinct company custom source role is required for clone");
            }
            IamM54CompanyCustomRoleEntity source = customRoleRepository.findByTenantIdAndRoleCode(tenantId, sourceCode)
                    .orElseThrow(() -> new BadRequestException("Company custom source role does not exist: " + sourceCode));
            if (!"PUBLISHED".equals(source.getStatus())) {
                throw new BadRequestException("Only a published company custom role can be cloned");
            }
        } else if (sourceCode != null && !sourceCode.isBlank()) {
            throw new BadRequestException("Source role is only valid for clone requests");
        }

        if (!"COMPANY".equalsIgnoreCase(payload.classification())) {
            throw new BadRequestException("Only company-scoped custom role requests are supported");
        }

        // The registry is discovery data, so only explicitly delegable catalog entries
        // may be requested. Unknown or unavailable catalog state fails closed.
        List<String> keys = payload.permissionKeys() != null ? payload.permissionKeys() : List.of();
        if (keys.size() > 100) throw new BadRequestException("Too many custom role permissions");
        List<PermissionCatalogItem> available = catalogService.buildCatalogItems();
        if (available == null) {
            throw new AccessDeniedException("Company permission catalog is unavailable");
        }
        Map<String, PermissionCatalogItem> catalog = new HashMap<>();
        for (PermissionCatalogItem item : available) {
            catalog.put(item.permissionKey().toLowerCase(Locale.ROOT), item);
        }
        Set<String> seen = new HashSet<>();
        List<String> canonicalKeys = new ArrayList<>();
        for (String key : keys) {
            if (key == null || key.isBlank() || !seen.add(key.toLowerCase(Locale.ROOT))) {
                throw new BadRequestException("Custom role permissions must be nonblank and unique");
            }
            if (key.toLowerCase(Locale.ROOT).startsWith("iam.boundary.")) {
                throw new AccessDeniedException("Company permission ceiling exceeded; protected permission rejected: " + key);
            }
            PermissionCatalogItem item = catalog.get(key.toLowerCase(Locale.ROOT));
            if (item == null || item.protectedPermission() || item.nonDelegable() || item.conditional()
                    || !Set.of("REGISTERED", "ACTIVE").contains(item.lifecycleStatus())) {
                throw new AccessDeniedException("Permission is not an active delegable company permission: " + key);
            }
            canonicalKeys.add(item.permissionKey());
        }
        CustomRoleRequestPayload canonicalPayload = new CustomRoleRequestPayload(
                code, payload.name(), "COMPANY", payload.description(), List.copyOf(canonicalKeys),
                sourceCode, payload.justification(), payload.correlationId());

        IamM54CompanyGovernanceRequestEntity saved = requestRepository.save(
                IamM54CompanyGovernanceRequestEntity.builder()
                        .requestCode("IAM-M54-CR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                        .tenantId(tenantId)
                        .requestKind(kind)
                        .targetIdentifier(code)
                        .payloadJson(toJson(canonicalPayload))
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
