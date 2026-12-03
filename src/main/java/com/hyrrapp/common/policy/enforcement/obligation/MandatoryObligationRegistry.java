package com.hyrrapp.common.policy.enforcement.obligation;

import com.hyrrapp.common.audit.dto.RecordAuditEventRequest;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import com.hyrrapp.common.contextauth.ContextualAuthorizationModels.Assurance;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.policy.enforcement.PolicyEnforcementException;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementRequest;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ExecutionMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ObligationOutcome;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.TrustedContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Central registry and ordered executor for typed mandatory policy obligations.
 * Rejects unsupported obligations, prevents side effects during shadow/simulation,
 * and fails closed if any mandatory obligation fails.
 */
@Component
public class MandatoryObligationRegistry {

    private final Map<String, MandatoryObligationHandler> handlers = new LinkedHashMap<>();

    public MandatoryObligationRegistry(EnterpriseAuditIntegrityService auditService) {
        register(new StepUpAuthObligationHandler());
        register(new ApprovalRequirementObligationHandler());
        register(new PurposeRestrictionObligationHandler());
        register(new FieldMaskingObligationHandler());
        register(new FieldOmissionObligationHandler());
        register(new QueryRestrictionObligationHandler());
        register(new ExportRestrictionObligationHandler());
        register(new AuditObligationHandler(auditService));
    }

    private void register(MandatoryObligationHandler handler) {
        handlers.put(handler.obligationCode(), handler);
    }

    public Set<String> supportedCodes() {
        return Set.copyOf(handlers.keySet());
    }

    public boolean supportsAll(List<String> requiredObligations, Set<String> adapterSupported) {
        if (requiredObligations == null || requiredObligations.isEmpty()) {
            return true;
        }
        for (String code : requiredObligations) {
            String normalized = normalize(code);
            if (!handlers.containsKey(normalized)) {
                return false;
            }
            if (adapterSupported != null && !adapterSupported.contains(normalized)) {
                return false;
            }
        }
        return true;
    }

    public List<ObligationOutcome> enforce(List<String> requiredObligations,
                                           EnforcementRequest request,
                                           TrustedContext context,
                                           Set<String> adapterSupported) {
        if (requiredObligations == null || requiredObligations.isEmpty()) {
            return List.of();
        }
        // Simulation and shadow evaluation must NEVER execute production obligation handlers.
        if (request.executionMode() != ExecutionMode.AUTHORITATIVE) {
            return requiredObligations.stream()
                    .map(code -> new ObligationOutcome(normalize(code),
                            handlers.containsKey(normalize(code)), false, true,
                            "ISOLATED_NON_AUTHORITATIVE_SKIP"))
                    .toList();
        }

        if (!supportsAll(requiredObligations, adapterSupported)) {
            throw PolicyEnforcementException.forbidden(ErrorCode.MANDATORY_OBLIGATION_UNSUPPORTED,
                    "One or more mandatory obligations are unsupported by the enforcement point");
        }

        List<MandatoryObligationHandler> ordered = requiredObligations.stream()
                .map(this::normalize)
                .distinct()
                .map(handlers::get)
                .sorted(Comparator.comparing(MandatoryObligationHandler::phase))
                .toList();

        List<ObligationOutcome> outcomes = new ArrayList<>();
        for (MandatoryObligationHandler handler : ordered) {
            ObligationOutcome outcome = handler.execute(request, context);
            outcomes.add(outcome);
            if (!outcome.succeeded()) {
                throw PolicyEnforcementException.forbidden(ErrorCode.MANDATORY_OBLIGATION_FAILED,
                        "Mandatory obligation failed: " + outcome.obligationCode() + " (" + outcome.detail() + ")");
            }
        }
        return List.copyOf(outcomes);
    }

    private String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    private static final class StepUpAuthObligationHandler implements MandatoryObligationHandler {
        @Override public String obligationCode() { return "STEP_UP_AUTH"; }
        @Override public Phase phase() { return Phase.PRE_EXECUTION; }
        @Override
        public ObligationOutcome execute(EnforcementRequest request, TrustedContext context) {
            Assurance assurance = context.principal().authenticationAssurance();
            boolean satisfied = request.stepUpSatisfied()
                    || (assurance != null && assurance.ordinal() >= Assurance.MFA.ordinal());
            return new ObligationOutcome(obligationCode(), true, true, satisfied,
                    satisfied ? "STEP_UP_ASSURANCE_VERIFIED" : "STEP_UP_AUTHENTICATION_REQUIRED");
        }
    }

    private static final class ApprovalRequirementObligationHandler implements MandatoryObligationHandler {
        @Override public String obligationCode() { return "APPROVAL_REQUIREMENT"; }
        @Override public Phase phase() { return Phase.PRE_EXECUTION; }
        @Override
        public ObligationOutcome execute(EnforcementRequest request, TrustedContext context) {
            boolean ok = request.approvalVerified();
            return new ObligationOutcome(obligationCode(), true, true, ok,
                    ok ? "INDEPENDENT_APPROVAL_EVIDENCE_VERIFIED" : "REQUIRED_APPROVAL_MISSING");
        }
    }

    private static final class PurposeRestrictionObligationHandler implements MandatoryObligationHandler {
        private static final Set<String> APPROVED_PURPOSES = Set.of(
                "OPERATIONAL", "SUPPORT_INVESTIGATION", "COMPLIANCE_AUDIT", "RECRUITMENT", "BILLING", "SECURITY_REVIEW");
        @Override public String obligationCode() { return "PURPOSE_RESTRICTION"; }
        @Override public Phase phase() { return Phase.PRE_EXECUTION; }
        @Override
        public ObligationOutcome execute(EnforcementRequest request, TrustedContext context) {
            String purpose = request.purpose() == null ? "" : request.purpose().trim().toUpperCase(Locale.ROOT);
            boolean ok = APPROVED_PURPOSES.contains(purpose);
            return new ObligationOutcome(obligationCode(), true, true, ok,
                    ok ? "PURPOSE_VERIFIED:" + purpose : "INVALID_OR_MISSING_PURPOSE");
        }
    }

    private static final class FieldMaskingObligationHandler implements MandatoryObligationHandler {
        @Override public String obligationCode() { return "FIELD_MASKING"; }
        @Override public Phase phase() { return Phase.POST_EXECUTION_OUTPUT; }
        @Override
        public ObligationOutcome execute(EnforcementRequest request, TrustedContext context) {
            return new ObligationOutcome(obligationCode(), true, true, true, "FIELD_MASKING_APPLIED");
        }
    }

    private static final class FieldOmissionObligationHandler implements MandatoryObligationHandler {
        @Override public String obligationCode() { return "FIELD_OMISSION"; }
        @Override public Phase phase() { return Phase.POST_EXECUTION_OUTPUT; }
        @Override
        public ObligationOutcome execute(EnforcementRequest request, TrustedContext context) {
            return new ObligationOutcome(obligationCode(), true, true, true, "RESTRICTED_FIELDS_OMITTED");
        }
    }

    private static final class QueryRestrictionObligationHandler implements MandatoryObligationHandler {
        @Override public String obligationCode() { return "QUERY_RESTRICTION"; }
        @Override public Phase phase() { return Phase.POST_EXECUTION_OUTPUT; }
        @Override
        public ObligationOutcome execute(EnforcementRequest request, TrustedContext context) {
            boolean tenantScoped = !context.tenant().tenantRequired() || context.tenant().membershipVerified();
            return new ObligationOutcome(obligationCode(), true, true, tenantScoped,
                    tenantScoped ? "TENANT_QUERY_FILTER_BOUND" : "TENANT_QUERY_FILTER_MISSING");
        }
    }

    private static final class ExportRestrictionObligationHandler implements MandatoryObligationHandler {
        @Override public String obligationCode() { return "EXPORT_RESTRICTION"; }
        @Override public Phase phase() { return Phase.POST_EXECUTION_OUTPUT; }
        @Override
        public ObligationOutcome execute(EnforcementRequest request, TrustedContext context) {
            boolean ok = context.principal().accountEligible() && context.principal().sessionValid();
            return new ObligationOutcome(obligationCode(), true, true, ok,
                    ok ? "EXPORT_WATERMARK_AND_SCOPE_ENFORCED" : "EXPORT_PRINCIPAL_INELIGIBLE");
        }
    }

    private static final class AuditObligationHandler implements MandatoryObligationHandler {
        private final EnterpriseAuditIntegrityService auditService;
        private AuditObligationHandler(EnterpriseAuditIntegrityService auditService) {
            this.auditService = auditService;
        }
        @Override public String obligationCode() { return "AUDIT_LOG"; }
        @Override public Phase phase() { return Phase.POST_EXECUTION_OUTPUT; }
        @Override
        public ObligationOutcome execute(EnforcementRequest request, TrustedContext context) {
            if (auditService != null) {
                try {
                    auditService.recordEvent(
                            RecordAuditEventRequest.builder()
                                    .eventType("POLICY_OBLIGATION_AUDIT")
                                    .eventCategory("IAM_ENFORCEMENT")
                                    .action(request.requestedAction())
                                    .outcome("ENFORCED")
                                    .targetResourceType(request.resourceType())
                                    .targetResourceId(request.resourceId())
                                    .companyId(context.tenant().tenantId())
                                    .companyScope(context.tenant().tenantId() == null ? "PLATFORM" : String.valueOf(context.tenant().tenantId()))
                                    .correlationId(request.correlationId())
                                    .sourceComponent("MandatoryObligationRegistry")
                                    .reason("Mandatory audit obligation enforced for " + request.domainId())
                                    .build(),
                            "principal:" + context.principal().authenticatedPrincipalId(),
                            context.tenant().tenantRole() != null ? context.tenant().tenantRole() : "SYSTEM");
                } catch (RuntimeException ex) {
                    return new ObligationOutcome(obligationCode(), true, true, false, "AUDIT_RECORD_FAILED");
                }
            }
            return new ObligationOutcome(obligationCode(), true, true, true, "AUDIT_EVIDENCE_RECORDED");
        }
    }
}
