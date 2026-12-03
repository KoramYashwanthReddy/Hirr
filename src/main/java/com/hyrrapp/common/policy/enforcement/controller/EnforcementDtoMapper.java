package com.hyrrapp.common.policy.enforcement.controller;

import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.policy.enforcement.PolicyEnforcementException;
import com.hyrrapp.common.policy.enforcement.adapter.DomainAdapterRegistryService;
import com.hyrrapp.common.policy.enforcement.dto.EnforcementDtos.*;
import com.hyrrapp.common.policy.enforcement.entity.*;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * Shared DTO mapper and tenant-scope diagnostic guard for Module 40 administrative controllers.
 */
@Component
@RequiredArgsConstructor
public class EnforcementDtoMapper {

    private static final Set<Role> PLATFORM_DIAGNOSTIC_ROLES = Set.of(
            Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN,
            Role.ADMIN, Role.AUDIT_ADMIN, Role.COMPLIANCE_ADMIN
    );

    private final DomainAdapterRegistryService adapterRegistry;
    private final TenantAuthorizationService tenantAuthorization;

    public void authorizeDiagnosticScope(Long requestedTenantId, UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw PolicyEnforcementException.forbidden(ErrorCode.UNAUTHORIZED, "Authenticated principal required");
        }
        if (principal.getRole() != null && PLATFORM_DIAGNOSTIC_ROLES.contains(principal.getRole())) {
            return;
        }
        if (requestedTenantId == null) {
            throw PolicyEnforcementException.forbidden(ErrorCode.ACCESS_DENIED,
                    "Platform-wide enforcement diagnostics require platform security/audit authority");
        }
        tenantAuthorization.requireTenantRole(requestedTenantId, principal,
                CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
    }

    public boolean isPlatformAdmin(UserPrincipal principal) {
        return principal != null && principal.getRole() != null
                && PLATFORM_DIAGNOSTIC_ROLES.contains(principal.getRole());
    }

    public DomainAdapterDto toDto(DomainAdapterEntity e) {
        return new DomainAdapterDto(
                e.getId(), e.getDomainId(), e.getOwningModule(), e.getOwningService(), e.getAdapterVersion(),
                adapterRegistry.fromJsonSet(e.getSupportedResourcesJson()),
                adapterRegistry.fromJsonSet(e.getSupportedActionsJson()),
                adapterRegistry.fromJsonSet(e.getSupportedPermissionsJson()),
                adapterRegistry.fromJsonSet(e.getRequiredContextJson()),
                adapterRegistry.fromJsonSet(e.getSupportedObligationsJson()),
                adapterRegistry.fromJsonSet(e.getSupportedModesJson()),
                e.getCompatibilityStatus(),
                List.copyOf(adapterRegistry.fromJsonSet(e.getCompatibilityFindingsJson())),
                e.getLifecycleState(), e.getVerificationStatus(), e.getSecurityRevision(),
                e.getRegisteredBy(), e.getUpdatedAt());
    }

    public EnforcementPointDto toDto(EnforcementPointEntity e) {
        return new EnforcementPointDto(
                e.getId(), e.getDomainId(), e.getAdapterId(), e.getLayer(), e.getLocation(),
                e.getResourceType(), e.getActionName(), e.getCanonicalPermission(),
                List.copyOf(adapterRegistry.fromJsonSet(e.getRequiredObligationsJson())),
                e.isObligationCompatible(), e.isEnforcedVerified(), e.isMissingEnforcement(),
                e.getVerificationEvidence());
    }

    public EnforcementModeConfigDto toDto(EnforcementModeConfigEntity e) {
        return new EnforcementModeConfigDto(
                e.getId(), e.getScopeKey(), e.getDomainId(), e.getServiceName(), e.getOperationName(),
                e.getResourceType(), e.getCompanyId(), e.getCurrentMode(), e.getAdapterId(),
                e.getAdapterVersion(), e.getReleaseId(), e.isPilotEligible(), e.getPilotCohort(),
                e.isEmergencyRestricted(), e.getSecurityRevision(), e.getUpdatedBy(),
                e.getUpdatedAt(), e.getVersion());
    }

    public PolicyConsumerDto toDto(PolicyConsumerEntity e) {
        return new PolicyConsumerDto(
                e.getId(), e.getServiceName(), e.getDomainId(), e.getEvaluatorVersion(),
                e.getAdapterId(), e.getAdapterVersion(), e.getExpectedReleaseId(),
                e.getAcknowledgedReleaseId(), e.getAcknowledgedSequence(), e.getAcknowledgedDigest(),
                e.getPolicyRevision(), e.getSecurityRevision(), e.getStatus(),
                e.getLastAcknowledgedAt(), e.getLastReconciledAt());
    }

    public ShadowEvaluationDto toDto(ShadowEvaluationEntity e) {
        return new ShadowEvaluationDto(
                e.getId(), e.getCorrelationId(), e.getCompanyId(), e.getDomainId(),
                e.getAdapterId(), e.getEnforcementPointId(), e.getResourceType(),
                e.getActionName(), e.getLegacyOutcome(), e.getCanonicalOutcome(),
                e.getCompleteness(), e.getPolicyReleaseId(), e.getPolicyRevision(),
                e.getEvaluatorVersion(), e.getAdapterVersion(), e.isSampled(),
                e.isIsolationVerified(), e.getEvaluatedAt());
    }

    public DecisionComparisonDto toDto(DecisionComparisonEntity e) {
        return new DecisionComparisonDto(
                e.getId(), e.getShadowEvaluationId(), e.getCompanyId(), e.getDomainId(),
                e.getAdapterId(), e.getEnforcementPointId(), e.getLegacyOutcome(),
                e.getCanonicalOutcome(), e.getClassification(), e.getComparabilityStatus(),
                e.isObligationDiscrepancy(), e.isFieldDiscrepancy(), e.isTenantDiscrepancy(),
                e.isResourceDiscrepancy(), e.isAuthDiscrepancy(), e.isExplicitDenyDiscrepancy(),
                e.isGrantBoundaryDiscrepancy(), e.getPolicyReleaseId(), e.getSecurityRevision(),
                e.getEvidenceDigest(), e.getReproducedSimulationId(), e.getComparedAt());
    }

    public DiscrepancyDto toDto(EnforcementDiscrepancyEntity e) {
        return new DiscrepancyDto(
                e.getId(), e.getDedupKey(), e.getCompanyId(), e.getDomainId(),
                e.getAdapterId(), e.getEnforcementPointId(), e.getClassification(),
                e.getSeverity(), e.getLifecycleState(), e.getBaselineOutcome(),
                e.getCanonicalOutcome(), e.getChangedRestrictionsJson(), e.getPolicyReleaseId(),
                e.getSecurityRevision(), e.getOwnerId(), e.getRemediationEvidence(),
                e.getIntentionalApprovalActor(), e.getIntentionalJustification(),
                e.getOccurrenceCount(), e.getDetectedAt(), e.getUpdatedAt());
    }
}
