package com.hyrrapp.common.policy.enforcement.integration;

import com.hyrrapp.common.contextauth.ContextualAuthorizationModels.Assurance;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.fieldauth.FieldAuthorizationEvaluator;
import com.hyrrapp.common.fieldauth.FieldAuthorizationModels.Disclosure;
import com.hyrrapp.common.fieldauth.FieldAuthorizationModels.FieldAuthorizationDecision;
import com.hyrrapp.common.fieldauth.FieldAuthorizationModels.FieldAuthorizationRequest;
import com.hyrrapp.common.fieldauth.FieldAuthorizationModels.FieldDefinition;
import com.hyrrapp.common.fieldauth.FieldAuthorizationModels.MaskingProfile;
import com.hyrrapp.common.fieldauth.FieldAuthorizationModels.Operation;
import com.hyrrapp.common.fieldauth.FieldAuthorizationModels.Ownership;
import com.hyrrapp.common.fieldauth.FieldAuthorizationModels.Sensitivity;
import com.hyrrapp.common.contract.iam.CanonicalSecurityContracts;
import com.hyrrapp.common.policy.enforcement.PolicyEnforcementException;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementDecision;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementRequest;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ExecutionMode;
import com.hyrrapp.common.policy.enforcement.pep.CanonicalPolicyEnforcementPoint;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.CONTRACT_VERSION;

/**
 * Search, File & Export Authorization Enforcer (Part R Sections 274-284).
 * Prevents unauthorized result/facet disclosure, enforces field-level masking/omission,
 * and revalidates current authority on export generation and download delivery.
 */
@Service
@RequiredArgsConstructor
public class SearchAndExportAuthorizationEnforcer {

    private final CanonicalPolicyEnforcementPoint pep;

    private final FieldAuthorizationEvaluator defaultFieldEvaluator = new FieldAuthorizationEvaluator(Map.of(
            "search_export.email", new FieldDefinition("search_export", "email", Sensitivity.RESTRICTED, Ownership.SUBJECT,
                    MaskingProfile.EMAIL, List.of(Operation.READ, Operation.EXPORT), true, false),
            "search_export.phone", new FieldDefinition("search_export", "phone", Sensitivity.RESTRICTED, Ownership.SUBJECT,
                    MaskingProfile.PHONE, List.of(Operation.READ, Operation.EXPORT), true, false),
            "search_export.salary", new FieldDefinition("search_export", "salary", Sensitivity.RESTRICTED, Ownership.TENANT,
                    MaskingProfile.FINANCIAL, List.of(Operation.READ, Operation.EXPORT), true, false),
            "search_export.internalNotes", new FieldDefinition("search_export", "internalNotes", Sensitivity.SECRET, Ownership.TENANT,
                    MaskingProfile.REDACT, List.of(), false, false),
            "search_export.displayName", new FieldDefinition("search_export", "displayName", Sensitivity.PUBLIC, Ownership.SUBJECT,
                    MaskingProfile.NONE, List.of(Operation.READ, Operation.EXPORT), true, true)
    ));

    public EnforcementDecision authorizeSearchQuery(UserPrincipal principal, Long tenantId, String correlationId) {
        EnforcementRequest req = buildRequest(principal, tenantId, "enterprise-search", "ep:search:query",
                "search_index", "global", "query", "search.query.execute", correlationId, true);
        return pep.enforce(req, true);
    }

    public EnforcementDecision authorizeExportDelivery(UserPrincipal principal, Long tenantId, String exportId, String correlationId) {
        if (principal == null || !principal.isEnabled() || !principal.isAccountNonLocked()) {
            throw PolicyEnforcementException.forbidden(ErrorCode.UNAUTHORIZED, "Current authority required for export delivery");
        }
        EnforcementRequest req = buildRequest(principal, tenantId, "enterprise-search", "ep:search:export",
                "search_export", exportId, "export", "search.export.generate", correlationId, true);
        return pep.enforce(req, true);
    }

    public Map<String, Object> projectAuthorizedExportFields(
            Map<String, Object> rawRow,
            boolean resourceAuthorized,
            boolean rawRevelationApproved,
            String correlationId) {
        if (!resourceAuthorized || rawRow == null) {
            return Map.of();
        }
        Map<String, FieldAuthorizationDecision> decisions = new LinkedHashMap<>();
        for (String field : rawRow.keySet()) {
            FieldAuthorizationRequest fReq = new FieldAuthorizationRequest(
                    null,
                    null,
                    "search_export",
                    "export",
                    field,
                    Operation.EXPORT,
                    true,
                    CanonicalSecurityContracts.DecisionOutcome.ALLOW,
                    rawRevelationApproved,
                    correlationId
            );
            FieldAuthorizationDecision decision = defaultFieldEvaluator.evaluate(fReq);
            if (!decision.permitted() && "UNKNOWN_FIELD".equals(decision.reasonCode())) {
                // Unknown fields default to OMIT (fail closed) rather than leaking unreviewed attributes.
                decisions.put(field, new FieldAuthorizationDecision(false, Disclosure.OMIT, "UNREGISTERED_FIELD", null, correlationId, java.time.Instant.now()));
            } else {
                decisions.put(field, decision);
            }
        }
        return defaultFieldEvaluator.project(rawRow, "search_export", decisions);
    }

    private EnforcementRequest buildRequest(
            UserPrincipal principal,
            Long tenantId,
            String domainId,
            String epId,
            String resourceType,
            String resourceId,
            String action,
            String permission,
            String correlationId,
            boolean legacyAuthorized) {
        if (principal == null || principal.getId() == null) {
            throw PolicyEnforcementException.forbidden(ErrorCode.UNAUTHORIZED, "Authenticated principal required");
        }
        return new EnforcementRequest(
                UUID.randomUUID().toString(),
                correlationId != null ? correlationId : UUID.randomUUID().toString(),
                principal.getId(),
                principal.getId(),
                null,
                null,
                Assurance.PASSWORD,
                tenantId,
                tenantId,
                null,
                domainId,
                epId,
                resourceType,
                resourceId,
                null,
                action,
                permission,
                Map.of(),
                null,
                null,
                ExecutionMode.AUTHORITATIVE,
                CONTRACT_VERSION,
                "OPERATIONAL",
                false,
                false,
                legacyAuthorized
        );
    }
}
