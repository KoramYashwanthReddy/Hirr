package com.hyrrapp.common.policy.enforcement.model;

import com.hyrrapp.common.contextauth.ContextualAuthorizationModels.Assurance;
import com.hyrrapp.common.policy.PolicyEvaluationEngine.Completeness;
import com.hyrrapp.common.policy.PolicyEvaluationModels.Outcome;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Canonical, versioned contracts for Module 40 distributed policy enforcement,
 * domain adapters, policy distribution, enforcement modes, shadow evaluation,
 * decision-parity comparison, and discrepancy management.
 */
public final class CanonicalEnforcementModels {
    public static final String CONTRACT_VERSION = "1.0";

    private CanonicalEnforcementModels() { }

    public enum ExecutionMode {
        AUTHORITATIVE,
        SHADOW,
        SIMULATION,
        DIAGNOSTIC_PARITY
    }

    public enum EnforcementMode {
        LEGACY_ONLY,
        LEGACY_WITH_SHADOW,
        DUAL_RESTRICTIVE,
        CANONICAL_PILOT,
        CANONICAL_ENFORCED,
        RESTRICTED,
        DISABLED
    }

    public enum AdapterLifecycleState {
        DISCOVERED,
        REGISTERED,
        VALIDATING,
        SHADOW_READY,
        PARITY_VERIFIED,
        PILOT_ELIGIBLE,
        ACTIVE,
        SUSPENDED,
        INCOMPATIBLE,
        RETIRED
    }

    public enum CompatibilityStatus {
        COMPATIBLE,
        INCOMPATIBLE,
        PENDING_VERIFICATION
    }

    public enum ConsumerStatus {
        PENDING,
        ACKNOWLEDGED,
        STALE,
        INCOMPATIBLE,
        FAILED,
        SUSPENDED
    }

    public enum ComparisonClassification {
        EXACT_MATCH,
        OUTCOME_MATCH_RESTRICTION_DIFF,
        ACCESS_EXPANSION,
        ACCESS_REDUCTION,
        INCOMPLETE_COMPARISON,
        UNSUPPORTED_SEMANTICS
    }

    public enum DiscrepancySeverity {
        CRITICAL,
        HIGH,
        MEDIUM,
        LOW,
        INFO
    }

    public enum DiscrepancyLifecycleState {
        DETECTED,
        TRIAGED,
        UNDER_INVESTIGATION,
        REMEDIATION_REQUIRED,
        REMEDIATED,
        VERIFICATION_PENDING,
        VERIFIED,
        APPROVED_INTENTIONAL_DIFFERENCE,
        REOPENED
    }

    public enum ReadinessDecision {
        GO,
        CONDITIONAL_GO,
        NO_GO
    }

    public enum RevisionType {
        IDENTITY,
        SESSION,
        ROLE,
        PERMISSION,
        ASSIGNMENT,
        TENANT,
        RESOURCE,
        RELATIONSHIP,
        ATTRIBUTE,
        POLICY,
        ADAPTER
    }

    public record SecurityRevisions(
            long identityRevision,
            long sessionRevision,
            long roleRevision,
            long permissionRevision,
            long assignmentRevision,
            long tenantRevision,
            long resourceRevision,
            long relationshipRevision,
            long attributeRevision,
            long policyRevision,
            long adapterRevision
    ) {
        public long maxComposite() {
            return identityRevision + sessionRevision + roleRevision + permissionRevision
                    + assignmentRevision + tenantRevision + resourceRevision + relationshipRevision
                    + attributeRevision + policyRevision + adapterRevision;
        }
    }

    public record PrincipalContext(
            Long authenticatedPrincipalId,
            Long actingPrincipalId,
            String machineIdentity,
            String sessionReference,
            Assurance authenticationAssurance,
            boolean accountEligible,
            boolean sessionValid,
            Set<String> globalRoles
    ) {
        public PrincipalContext {
            globalRoles = globalRoles == null ? Set.of() : Set.copyOf(globalRoles);
        }
    }

    public record TenantContext(
            Long tenantId,
            Long companyId,
            String organizationScopeId,
            String tenantRole,
            boolean membershipVerified,
            boolean companyEligible,
            boolean tenantRequired
    ) { }

    public record ResourceContext(
            String resourceType,
            String resourceId,
            Long owningTenantId,
            Long ownerPrincipalId,
            long resourceRevision,
            String lifecycleState,
            Set<String> relationships,
            Map<String, String> attributes,
            Set<String> restrictedFields
    ) {
        public ResourceContext {
            relationships = relationships == null ? Set.of() : Set.copyOf(relationships);
            attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
            restrictedFields = restrictedFields == null ? Set.of() : Set.copyOf(restrictedFields);
        }
    }

    public record TrustedContext(
            PrincipalContext principal,
            TenantContext tenant,
            ResourceContext resource,
            Set<String> effectiveRoles,
            Set<String> effectivePermissions,
            Set<String> explicitDenies,
            boolean grantBoundaryVerified,
            boolean entitlementActive,
            boolean entitlementSeparateFromAuthorization,
            SecurityRevisions revisions,
            boolean complete,
            List<String> contextIssues,
            Instant resolvedAt
    ) {
        public TrustedContext {
            effectiveRoles = effectiveRoles == null ? Set.of() : Set.copyOf(effectiveRoles);
            effectivePermissions = effectivePermissions == null ? Set.of() : Set.copyOf(effectivePermissions);
            explicitDenies = explicitDenies == null ? Set.of() : Set.copyOf(explicitDenies);
            contextIssues = contextIssues == null ? List.of() : List.copyOf(contextIssues);
        }
    }

    public record EnforcementRequest(
            String requestId,
            String correlationId,
            Long authenticatedPrincipalId,
            Long actingPrincipalId,
            String machineIdentity,
            String sessionReference,
            Assurance authenticationAssurance,
            Long tenantId,
            Long companyId,
            String organizationScopeId,
            String domainId,
            String enforcementPointId,
            String resourceType,
            String resourceId,
            Long expectedResourceRevision,
            String requestedAction,
            String canonicalPermission,
            Map<String, String> trustedAttributes,
            Long expectedPolicyRevision,
            SecurityRevisions expectedSecurityRevisions,
            ExecutionMode executionMode,
            String contractVersion,
            String purpose,
            boolean stepUpSatisfied,
            boolean approvalVerified,
            boolean legacyAuthorizedHint
    ) {
        public EnforcementRequest {
            trustedAttributes = trustedAttributes == null ? Map.of() : Map.copyOf(trustedAttributes);
        }
    }

    public record ObligationOutcome(
            String obligationCode,
            boolean supported,
            boolean executed,
            boolean succeeded,
            String detail
    ) { }

    public record EnforcementDecision(
            String decisionId,
            Outcome outcome,
            Completeness completeness,
            String policyReleaseId,
            long policyRevision,
            String evaluatorVersion,
            String adapterId,
            String adapterVersion,
            SecurityRevisions securityRevisions,
            long resourceRevision,
            List<String> applicableRestrictions,
            List<String> mandatoryObligations,
            List<ObligationOutcome> obligationOutcomes,
            Instant validFrom,
            Instant validUntil,
            String reasonCode,
            String evidenceReference,
            String correlationId,
            ExecutionMode executionMode,
            EnforcementMode enforcementMode,
            String contractVersion
    ) {
        public EnforcementDecision {
            applicableRestrictions = applicableRestrictions == null ? List.of() : List.copyOf(applicableRestrictions);
            mandatoryObligations = mandatoryObligations == null ? List.of() : List.copyOf(mandatoryObligations);
            obligationOutcomes = obligationOutcomes == null ? List.of() : List.copyOf(obligationOutcomes);
        }

        public boolean isAuthoritativeAllow() {
            return outcome == Outcome.ALLOW
                    && completeness == Completeness.COMPLETE
                    && executionMode == ExecutionMode.AUTHORITATIVE;
        }
    }
}
