package com.hyrrapp.notification.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.dto.NotificationPolicyRequest;
import com.hyrrapp.notification.dto.NotificationPolicyResponse;
import com.hyrrapp.notification.dto.NotificationPolicyVersionResponse;
import com.hyrrapp.notification.dto.PolicyDecisionResponse;
import com.hyrrapp.notification.dto.PolicyEvaluationRequest;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPolicy;
import com.hyrrapp.notification.entity.NotificationPolicyVersion;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.PolicyDecisionOutcome;
import com.hyrrapp.notification.entity.PolicyLifecycleStatus;
import com.hyrrapp.notification.entity.PolicyReasonCode;
import com.hyrrapp.notification.entity.PolicyScopeType;
import com.hyrrapp.notification.entity.RecipientCategory;
import com.hyrrapp.notification.repository.NotificationPolicyRepository;
import com.hyrrapp.notification.repository.NotificationPolicyVersionRepository;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.ConsentDecision;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Module 17: Notification Policy Service, Recipient Rules, Priority Management & Versioned Configuration.
 *
 * Provides deterministic, versioned policy evaluation integrated with Module 15 consent & tenant security.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationPolicyService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final long ACTIVE_POLICY_CACHE_TTL_NANOS = 30_000_000_000L; // 30 seconds bounded staleness

    private final NotificationPolicyRepository policyRepository;
    private final NotificationPolicyVersionRepository versionRepository;
    private final NotificationConsentPolicyEvaluator consentPolicyEvaluator;

    private volatile List<NotificationPolicy> cachedActivePolicies = null;
    private volatile long cacheExpiresAtNanos = 0L;

    @PostConstruct
    public void initializeBaselinePolicies() {
        try {
            ensureDefaultPoliciesSeeded();
        } catch (Exception ex) {
            log.warn("Deferred baseline policy seeding until first evaluation: {}", ex.getMessage());
        }
    }

    @Transactional
    public void ensureDefaultPoliciesSeeded() {
        if (policyRepository.count() > 0) {
            return;
        }
        seedBaselinePolicy(
                "GLOBAL_DEFAULT_POLICY",
                "Global Platform Default Notification Policy",
                "Fallback platform-wide notification policy when no purpose, type, or tenant rule matches",
                PolicyScopeType.GLOBAL_DEFAULT,
                null,
                null,
                null,
                100,
                NotificationPriority.NORMAL,
                NotificationPriority.LOW,
                NotificationPriority.CRITICAL,
                "IN_APP,EMAIL,WEBSOCKET",
                "ANY"
        );
        seedBaselinePolicy(
                "PURPOSE_ESSENTIAL_SECURITY_POLICY",
                "Mandatory Security, Trust & Compliance Policy",
                "Non-overridable policy for critical security, suspension, SLA breach, and verification action alerts",
                PolicyScopeType.COMMUNICATION_PURPOSE,
                null,
                CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE,
                null,
                900,
                NotificationPriority.CRITICAL,
                NotificationPriority.HIGH,
                NotificationPriority.CRITICAL,
                "IN_APP,EMAIL,WEBSOCKET",
                "ANY"
        );
        seedBaselinePolicy(
                "PURPOSE_VERIFICATION_WORKFLOW_POLICY",
                "Company Verification & Trust Governance Policy",
                "Default policy for company verification stages, evidence, and reviewer workflow transitions",
                PolicyScopeType.COMMUNICATION_PURPOSE,
                null,
                CommunicationPurpose.VERIFICATION_WORKFLOW,
                null,
                400,
                NotificationPriority.HIGH,
                NotificationPriority.NORMAL,
                NotificationPriority.CRITICAL,
                "IN_APP,EMAIL,WEBSOCKET",
                "ANY"
        );
        seedBaselinePolicy(
                "PURPOSE_SCHEDULE_REMINDER_POLICY",
                "Interview & Calendar Schedule Reminder Policy",
                "Default policy for time-sensitive interview, calendar, and SLA warning notifications",
                PolicyScopeType.COMMUNICATION_PURPOSE,
                null,
                CommunicationPurpose.SCHEDULE_AND_REMINDER,
                null,
                350,
                NotificationPriority.HIGH,
                NotificationPriority.NORMAL,
                NotificationPriority.HIGH,
                "IN_APP,EMAIL,WEBSOCKET",
                "ANY"
        );
        seedBaselinePolicy(
                "PURPOSE_RECRUITMENT_TRANSACTIONAL_POLICY",
                "Recruitment Lifecycle Transactional Policy",
                "Default policy for job application and interview status workflow notifications",
                PolicyScopeType.COMMUNICATION_PURPOSE,
                null,
                CommunicationPurpose.RECRUITMENT_TRANSACTIONAL,
                null,
                300,
                NotificationPriority.NORMAL,
                NotificationPriority.LOW,
                NotificationPriority.HIGH,
                "IN_APP,EMAIL,WEBSOCKET",
                "ANY"
        );
        invalidatePolicyCache();
    }

    private void seedBaselinePolicy(
            String key,
            String name,
            String description,
            PolicyScopeType scopeType,
            Long tenantId,
            CommunicationPurpose purpose,
            NotificationType notificationType,
            int precedence,
            NotificationPriority assignedPriority,
            NotificationPriority minPriority,
            NotificationPriority maxPriority,
            String allowedChannelsCsv,
            String eligibleCategoriesCsv
    ) {
        if (policyRepository.existsByPolicyKey(key)) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        NotificationPolicy policy = NotificationPolicy.builder()
                .policyKey(key)
                .name(name)
                .description(description)
                .scopeType(scopeType)
                .tenantId(tenantId)
                .targetPurpose(purpose)
                .targetNotificationType(notificationType)
                .precedence(precedence)
                .status(PolicyLifecycleStatus.ACTIVE)
                .activeVersionNumber(1)
                .latestVersionNumber(1)
                .actionOutcome(PolicyDecisionOutcome.ALLOW)
                .assignedPriority(assignedPriority)
                .minPriority(minPriority)
                .maxPriority(maxPriority)
                .allowedChannelsCsv(allowedChannelsCsv)
                .eligibleRecipientCategoriesCsv(eligibleCategoriesCsv)
                .createdBy("SYSTEM_BOOTSTRAP")
                .updatedBy("SYSTEM_BOOTSTRAP")
                .activatedBy("SYSTEM_BOOTSTRAP")
                .activatedAt(now)
                .createdAt(now)
                .updatedAt(now)
                .build();
        NotificationPolicy saved = policyRepository.save(policy);
        versionRepository.save(buildVersionSnapshot(
                saved, 1, PolicyLifecycleStatus.ACTIVE, "Initial platform baseline seed", null,
                "SYSTEM_BOOTSTRAP", "SYSTEM", "BOOTSTRAP", now));
    }

    public void invalidatePolicyCache() {
        this.cachedActivePolicies = null;
        this.cacheExpiresAtNanos = 0L;
    }

    /**
     * Validates a NotificationPolicyRequest before draft creation, update, preview, or activation.
     * Enforces typed allowlists and prevents arbitrary expressions or security policy bypasses.
     */
    public Map<String, Object> validatePolicyRequest(NotificationPolicyRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Policy configuration request must not be null");
        }
        if (!StringUtils.hasText(request.getPolicyKey())) {
            throw new IllegalArgumentException("Policy key is required");
        }
        String normalizedKey = request.getPolicyKey().trim().toUpperCase(Locale.ROOT);
        if (!normalizedKey.matches("^[A-Z0-9_\\-]{3,100}$")) {
            throw new IllegalArgumentException("Policy key must be 3-100 characters using only A-Z, 0-9, underscore, or hyphen");
        }
        if (!StringUtils.hasText(request.getName())) {
            throw new IllegalArgumentException("Policy name is required");
        }
        if (request.getScopeType() == null) {
            throw new IllegalArgumentException("Policy scopeType is required");
        }
        if (request.getPrecedence() == null || request.getPrecedence() < 1 || request.getPrecedence() > 1000) {
            throw new IllegalArgumentException("Policy precedence must be between 1 and 1000");
        }
        if (request.getActionOutcome() == null) {
            throw new IllegalArgumentException("Policy actionOutcome is required");
        }
        if (request.getActionOutcome() == PolicyDecisionOutcome.REJECT) {
            throw new IllegalArgumentException("Administrative policies may only specify ALLOW, SUPPRESS, or DEFER as actionOutcome");
        }
        if (request.getAssignedPriority() == null) {
            throw new IllegalArgumentException("Policy assignedPriority is required");
        }

        // Scope-specific validation
        switch (request.getScopeType()) {
            case TENANT_SCOPED -> {
                if (request.getTenantId() == null || request.getTenantId() <= 0) {
                    throw new IllegalArgumentException("TENANT_SCOPED policy requires a valid positive tenantId");
                }
            }
            case COMMUNICATION_PURPOSE -> {
                if (request.getTenantId() != null) {
                    throw new IllegalArgumentException("COMMUNICATION_PURPOSE policy must not specify a tenantId");
                }
                if (request.getTargetPurpose() == null) {
                    throw new IllegalArgumentException("COMMUNICATION_PURPOSE policy requires targetPurpose");
                }
            }
            case NOTIFICATION_TYPE -> {
                if (request.getTenantId() != null) {
                    throw new IllegalArgumentException("NOTIFICATION_TYPE policy must not specify a tenantId");
                }
                if (request.getTargetNotificationType() == null) {
                    throw new IllegalArgumentException("NOTIFICATION_TYPE policy requires targetNotificationType");
                }
            }
            case GLOBAL_DEFAULT -> {
                if (request.getTenantId() != null || request.getTargetPurpose() != null || request.getTargetNotificationType() != null) {
                    throw new IllegalArgumentException("GLOBAL_DEFAULT policy must not specify tenantId, targetPurpose, or targetNotificationType");
                }
            }
        }

        // Mandatory security protection: cannot suppress or defer essential security notifications
        boolean targetsEssentialSecurity = request.getTargetPurpose() == CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE
                || (request.getTargetNotificationType() != null
                && consentPolicyEvaluator.classifyPurpose(request.getTargetNotificationType()) == CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE);

        if (targetsEssentialSecurity && request.getActionOutcome() != PolicyDecisionOutcome.ALLOW) {
            throw new IllegalArgumentException(
                    "Policies targeting ESSENTIAL_SECURITY_AND_COMPLIANCE notifications cannot SUPPRESS or DEFER mandatory security communications");
        }

        // Priority bounds validation
        if (request.getMinPriority() != null && request.getMaxPriority() != null) {
            if (request.getMinPriority().isHigherThan(request.getMaxPriority())) {
                throw new IllegalArgumentException("minPriority cannot be higher than maxPriority");
            }
        }
        if (request.getMinPriority() != null && request.getAssignedPriority().isLowerThan(request.getMinPriority())) {
            throw new IllegalArgumentException("assignedPriority cannot be lower than minPriority");
        }
        if (request.getMaxPriority() != null && request.getAssignedPriority().isHigherThan(request.getMaxPriority())) {
            throw new IllegalArgumentException("assignedPriority cannot be higher than maxPriority");
        }

        // Channels validation (reject unsupported/planned channels like SMS or PUSH)
        List<NotificationChannel> validatedChannels = parseAndValidateChannels(request.getAllowedChannels());
        if (request.getActionOutcome() == PolicyDecisionOutcome.ALLOW && validatedChannels.isEmpty()) {
            throw new IllegalArgumentException("ALLOW policy must permit at least one operational delivery channel");
        }

        // Recipient categories validation
        List<RecipientCategory> validatedCategories = parseAndValidateRecipientCategories(request.getEligibleRecipientCategories());

        // Effective window validation
        if (request.getEffectiveFrom() != null && request.getEffectiveUntil() != null) {
            if (!request.getEffectiveFrom().isBefore(request.getEffectiveUntil())) {
                throw new IllegalArgumentException("effectiveFrom must be strictly before effectiveUntil");
            }
        }

        Map<String, Object> validationSummary = new LinkedHashMap<>();
        validationSummary.put("valid", true);
        validationSummary.put("policyKey", normalizedKey);
        validationSummary.put("scopeType", request.getScopeType());
        validationSummary.put("validatedChannels", validatedChannels.stream().map(Enum::name).toList());
        validationSummary.put("validatedRecipientCategories", validatedCategories.stream().map(Enum::name).toList());
        return validationSummary;
    }

    /**
     * Evaluates a live notification context deterministically and returns a structured PolicyDecisionResponse.
     */
    @Transactional(readOnly = true)
    public PolicyDecisionResponse evaluate(PolicyEvaluationRequest request) {
        return evaluateInternal(request, false);
    }

    /**
     * Dry-run preview of a policy evaluation (with optional transient proposedPolicy) with zero side effects.
     */
    @Transactional(readOnly = true)
    public PolicyDecisionResponse preview(PolicyEvaluationRequest request) {
        return evaluateInternal(request, true);
    }

    private PolicyDecisionResponse evaluateInternal(PolicyEvaluationRequest request, boolean dryRun) {
        LocalDateTime evalTime = (request != null && request.getEvaluationTime() != null)
                ? request.getEvaluationTime()
                : LocalDateTime.now();
        String decisionId = "pol-dec-" + UUID.randomUUID();
        List<PolicyReasonCode> reasons = new ArrayList<>();
        Map<String, String> excludedChannels = new LinkedHashMap<>();

        if (request == null || request.getUserId() == null || request.getUserId() <= 0 || request.getNotificationType() == null) {
            reasons.add(PolicyReasonCode.POLICY_INVALID);
            return PolicyDecisionResponse.builder()
                    .decisionId(decisionId)
                    .outcome(PolicyDecisionOutcome.REJECT)
                    .dispatchPermitted(false)
                    .reasonCodes(reasons)
                    .explanation("Invalid policy evaluation request: missing valid userId or notificationType")
                    .permittedChannels(List.of())
                    .excludedChannels(excludedChannels)
                    .dryRun(dryRun)
                    .evaluatedAt(evalTime)
                    .build();
        }

        NotificationType type = request.getNotificationType();
        CommunicationPurpose purpose = consentPolicyEvaluator.classifyPurpose(type);
        String correlationId = request.getCorrelationId();

        // 1. Validate event contract version
        int eventVersion = request.getEventVersion() != null ? request.getEventVersion() : 1;
        if (eventVersion < 1 || eventVersion > 1) {
            reasons.add(PolicyReasonCode.POLICY_INVALID);
            return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.REJECT, reasons,
                    "Unsupported notification event contract version: v" + eventVersion,
                    null, null, List.of(), NotificationPriority.defaultForPurpose(purpose),
                    List.of(), excludedChannels, RecipientCategory.fromRole(request.getRecipientRole()),
                    "CONTRACT_VERSION_GUARD", dryRun, evalTime, correlationId);
        }

        // 2. Enforce tenant isolation boundary
        Long boundTenantId = request.getCallerTenantId() != null
                ? request.getCallerTenantId()
                : InternalTenantContext.getCompanyId();
        if (boundTenantId != null && request.getTenantId() != null && !boundTenantId.equals(request.getTenantId())) {
            reasons.add(PolicyReasonCode.CROSS_TENANT_VIOLATION);
            return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.REJECT, reasons,
                    "Cross-tenant notification policy evaluation rejected: caller tenant " + boundTenantId
                            + " does not match target tenant " + request.getTenantId(),
                    null, null, List.of(), NotificationPriority.defaultForPurpose(purpose),
                    List.of(), excludedChannels, RecipientCategory.fromRole(request.getRecipientRole()),
                    "TENANT_ISOLATION_GUARD", dryRun, evalTime, correlationId);
        }
        Long effectiveTenantId = request.getTenantId() != null ? request.getTenantId() : boundTenantId;

        // 3. Enforce recipient account status
        RecipientCategory recipientCategory = RecipientCategory.fromRole(request.getRecipientRole());
        if (Boolean.FALSE.equals(request.getRecipientAccountActive())) {
            reasons.add(PolicyReasonCode.RECIPIENT_ACCOUNT_RESTRICTED);
            return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.REJECT, reasons,
                    "Recipient account is inactive, suspended, or deleted",
                    null, null, List.of(), NotificationPriority.defaultForPurpose(purpose),
                    List.of(), excludedChannels, recipientCategory,
                    "ACCOUNT_STATUS_GUARD", dryRun, evalTime, correlationId);
        }

        // 4. Enforce built-in authoritative role eligibility rules for restricted workflows
        if (StringUtils.hasText(request.getRecipientRole()) && !isBuiltInRoleEligibleForType(recipientCategory, type)) {
            reasons.add(PolicyReasonCode.RECIPIENT_NOT_ELIGIBLE);
            return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.REJECT, reasons,
                    "Recipient category '" + recipientCategory + "' is not eligible for workflow notification '" + type + "'",
                    null, null, List.of(), NotificationPriority.defaultForPurpose(purpose),
                    List.of(), excludedChannels, recipientCategory,
                    "ROLE_ELIGIBILITY_GUARD", dryRun, evalTime, correlationId);
        }

        // 5. Validate requested channels if explicitly provided by caller
        Set<NotificationChannel> requestedChannelSet = EnumSet.of(
                NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.WEBSOCKET);
        if (request.getRequestedChannels() != null && !request.getRequestedChannels().isEmpty()) {
            requestedChannelSet = EnumSet.noneOf(NotificationChannel.class);
            for (String rawCh : request.getRequestedChannels()) {
                if (!StringUtils.hasText(rawCh)) continue;
                try {
                    NotificationChannel ch = NotificationChannel.valueOf(rawCh.trim().toUpperCase(Locale.ROOT));
                    if (!ch.isOperational()) {
                        reasons.add(PolicyReasonCode.UNSUPPORTED_CHANNEL_REJECTED);
                        excludedChannels.put(ch.name(), "Channel is PLANNED and not operational in current runtime");
                    } else {
                        requestedChannelSet.add(ch);
                    }
                } catch (IllegalArgumentException ex) {
                    reasons.add(PolicyReasonCode.UNSUPPORTED_CHANNEL_REJECTED);
                    excludedChannels.put(rawCh.trim(), "Unknown delivery channel identifier");
                }
            }
            if (requestedChannelSet.isEmpty()) {
                return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.REJECT, reasons,
                        "All requested delivery channels are unsupported or non-operational",
                        null, null, List.of(), NotificationPriority.defaultForPurpose(purpose),
                        List.of(), excludedChannels, recipientCategory,
                        "CHANNEL_CAPABILITY_GUARD", dryRun, evalTime, correlationId);
            }
        }

        // 6. Evaluate Module 15 recipient consent and preferences (always fresh, never cached)
        ConsentDecision consentDecision = consentPolicyEvaluator.evaluate(request.getUserId(), type);
        if (!consentDecision.isAllowed()) {
            if ("CONSENT_SOURCE_UNAVAILABLE_FAIL_CLOSED".equals(consentDecision.getSuppressionReason())) {
                reasons.add(PolicyReasonCode.CONSENT_NOT_GRANTED);
            } else {
                reasons.add(PolicyReasonCode.PREFERENCE_DISABLED);
            }
            return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.SUPPRESS, reasons,
                    "Suppressed by authoritative consent/preference policy: " + consentDecision.getSuppressionReason(),
                    "MODULE_15_CONSENT_POLICY", 1, List.of(), NotificationPriority.defaultForPurpose(purpose),
                    List.of(), excludedChannels, recipientCategory,
                    consentDecision.getPolicySource(), dryRun, evalTime, correlationId);
        }

        // 7. Load and match applicable versioned NotificationPolicies
        List<NotificationPolicy> activePolicies;
        try {
            activePolicies = new ArrayList<>(loadActivePoliciesCached());
            if (dryRun && request.getProposedPolicy() != null) {
                validatePolicyRequest(request.getProposedPolicy());
                NotificationPolicy transientPolicy = toTransientEntity(request.getProposedPolicy());
                activePolicies.removeIf(p -> p.getPolicyKey().equalsIgnoreCase(transientPolicy.getPolicyKey()));
                activePolicies.add(transientPolicy);
            }
        } catch (IllegalArgumentException validationEx) {
            throw validationEx;
        } catch (Exception storeEx) {
            log.error("Notification policy store unavailable during evaluation for user {} and type {}: {}",
                    request.getUserId(), type, storeEx.getMessage());
            reasons.add(PolicyReasonCode.POLICY_EVALUATION_UNAVAILABLE);
            if (purpose == CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE) {
                reasons.add(PolicyReasonCode.MANDATORY_SECURITY_BYPASS_GUARD);
                List<NotificationChannel> fallbackChannels = filterByConsent(
                        EnumSet.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.WEBSOCKET),
                        consentDecision, excludedChannels);
                return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.ALLOW, reasons,
                        "Policy store unavailable; mandatory security fallback applied",
                        "MANDATORY_SECURITY_FALLBACK", 1, List.of(), NotificationPriority.CRITICAL,
                        fallbackChannels, excludedChannels, recipientCategory,
                        consentDecision.getPolicySource(), dryRun, evalTime, correlationId);
            }
            return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.REJECT, reasons,
                    "Policy evaluation store unavailable; failing closed for non-essential notification",
                    null, null, List.of(), NotificationPriority.defaultForPurpose(purpose),
                    List.of(), excludedChannels, recipientCategory,
                    consentDecision.getPolicySource(), dryRun, evalTime, correlationId);
        }

        List<NotificationPolicy> matchingPolicies = activePolicies.stream()
                .filter(p -> isPolicyApplicable(p, type, purpose, effectiveTenantId, evalTime))
                .sorted(policyPrecedenceComparator())
                .toList();

        List<String> candidateKeys = matchingPolicies.stream()
                .map(NotificationPolicy::getPolicyKey)
                .toList();

        if (matchingPolicies.isEmpty()) {
            reasons.add(PolicyReasonCode.NO_POLICY_MATCH);
            reasons.add(PolicyReasonCode.DEFAULT_POLICY_APPLIED);
            NotificationPriority defaultPriority = NotificationPriority.defaultForPurpose(purpose);
            if (request.getRequestedPriority() != null) {
                defaultPriority = NotificationPriority.clamp(request.getRequestedPriority(), NotificationPriority.LOW, defaultPriority);
            }
            reasons.add(PolicyReasonCode.PRIORITY_ASSIGNED);
            List<NotificationChannel> finalChannels = filterByConsent(requestedChannelSet, consentDecision, excludedChannels);
            if (finalChannels.isEmpty()) {
                reasons.add(PolicyReasonCode.CHANNEL_NOT_ALLOWED);
                return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.SUPPRESS, reasons,
                        "No permitted delivery channels remain after preference evaluation",
                        "BUILT_IN_DEFAULT", 1, candidateKeys, defaultPriority,
                        List.of(), excludedChannels, recipientCategory,
                        consentDecision.getPolicySource(), dryRun, evalTime, correlationId);
            }
            return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.ALLOW, reasons,
                    "Evaluated using built-in platform default policy",
                    "BUILT_IN_DEFAULT", 1, candidateKeys, defaultPriority,
                    finalChannels, excludedChannels, recipientCategory,
                    consentDecision.getPolicySource(), dryRun, evalTime, correlationId);
        }

        NotificationPolicy winningPolicy = matchingPolicies.get(0);
        reasons.add(PolicyReasonCode.POLICY_MATCHED);

        // Check equal-precedence conflicts at the top specificity + precedence tier
        List<NotificationPolicy> tiedTopPolicies = matchingPolicies.stream()
                .filter(p -> p.getScopeType() == winningPolicy.getScopeType()
                        && Objects.equals(p.getPrecedence(), winningPolicy.getPrecedence()))
                .toList();

        PolicyDecisionOutcome effectiveOutcome = winningPolicy.getActionOutcome();
        Set<NotificationChannel> policyAllowedChannels = parsePolicyChannels(winningPolicy.getAllowedChannelsCsv());

        if (tiedTopPolicies.size() > 1) {
            boolean hasConflict = tiedTopPolicies.stream()
                    .anyMatch(p -> p.getActionOutcome() != winningPolicy.getActionOutcome()
                            || !Objects.equals(p.getAllowedChannelsCsv(), winningPolicy.getAllowedChannelsCsv()));
            if (hasConflict) {
                reasons.add(PolicyReasonCode.POLICY_CONFLICT_RESOLVED_RESTRICTIVE);
                for (NotificationPolicy tied : tiedTopPolicies) {
                    if (tied.getActionOutcome().getRestrictivenessRank() > effectiveOutcome.getRestrictivenessRank()) {
                        effectiveOutcome = tied.getActionOutcome();
                    }
                    policyAllowedChannels.retainAll(parsePolicyChannels(tied.getAllowedChannelsCsv()));
                }
            }
        }

        // Check policy-level recipient category eligibility
        if (StringUtils.hasText(request.getRecipientRole())) {
            List<RecipientCategory> allowedCategories = parseAndValidateRecipientCategories(
                    Arrays.asList(winningPolicy.getEligibleRecipientCategoriesCsv().split(",")));
            if (!allowedCategories.contains(RecipientCategory.ANY)
                    && !allowedCategories.contains(recipientCategory)) {
                reasons.add(PolicyReasonCode.RECIPIENT_NOT_ELIGIBLE);
                return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.REJECT, reasons,
                        "Recipient category '" + recipientCategory + "' is excluded by policy '" + winningPolicy.getPolicyKey() + "'",
                        winningPolicy.getPolicyKey(), winningPolicy.getActiveVersionNumber(), candidateKeys,
                        winningPolicy.getAssignedPriority(), List.of(), excludedChannels, recipientCategory,
                        consentDecision.getPolicySource(), dryRun, evalTime, correlationId);
            }
        }

        // Enforce mandatory security non-suppression guard even if a custom policy matched
        if (purpose == CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE
                && effectiveOutcome != PolicyDecisionOutcome.ALLOW) {
            reasons.add(PolicyReasonCode.MANDATORY_SECURITY_BYPASS_GUARD);
            effectiveOutcome = PolicyDecisionOutcome.ALLOW;
        }

        // Priority resolution & clamping
        NotificationPriority basePriority = request.getRequestedPriority() != null
                ? request.getRequestedPriority()
                : winningPolicy.getAssignedPriority();
        NotificationPriority minP = winningPolicy.getMinPriority() != null
                ? winningPolicy.getMinPriority()
                : NotificationPriority.LOW;
        NotificationPriority maxP = winningPolicy.getMaxPriority() != null
                ? winningPolicy.getMaxPriority()
                : NotificationPriority.CRITICAL;
        NotificationPriority effectivePriority = NotificationPriority.clamp(basePriority, minP, maxP);
        if (request.getRequestedPriority() != null && effectivePriority != request.getRequestedPriority()) {
            reasons.add(PolicyReasonCode.PRIORITY_CLAMPED_BY_POLICY);
        } else {
            reasons.add(PolicyReasonCode.PRIORITY_ASSIGNED);
        }

        if (effectiveOutcome == PolicyDecisionOutcome.SUPPRESS) {
            reasons.add(PolicyReasonCode.EXPLICIT_POLICY_SUPPRESSION);
            return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.SUPPRESS, reasons,
                    "Notification suppressed by active policy '" + winningPolicy.getPolicyKey() + "'",
                    winningPolicy.getPolicyKey(), winningPolicy.getActiveVersionNumber(), candidateKeys,
                    effectivePriority, List.of(), excludedChannels, recipientCategory,
                    consentDecision.getPolicySource(), dryRun, evalTime, correlationId);
        }

        if (effectiveOutcome == PolicyDecisionOutcome.DEFER) {
            reasons.add(PolicyReasonCode.EXPLICIT_POLICY_DEFER);
            return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.DEFER, reasons,
                    "Notification deferred by active policy '" + winningPolicy.getPolicyKey() + "'",
                    winningPolicy.getPolicyKey(), winningPolicy.getActiveVersionNumber(), candidateKeys,
                    effectivePriority, List.of(), excludedChannels, recipientCategory,
                    consentDecision.getPolicySource(), dryRun, evalTime, correlationId);
        }

        // Resolve final permitted delivery channels (intersection of requested, policy-allowed, and consent-allowed)
        Set<NotificationChannel> intersectedChannels = EnumSet.copyOf(requestedChannelSet);
        for (NotificationChannel reqCh : requestedChannelSet) {
            if (!policyAllowedChannels.contains(reqCh)) {
                intersectedChannels.remove(reqCh);
                excludedChannels.put(reqCh.name(), "Excluded by policy " + winningPolicy.getPolicyKey());
                if (!reasons.contains(PolicyReasonCode.CHANNEL_RESTRICTED_BY_POLICY)) {
                    reasons.add(PolicyReasonCode.CHANNEL_RESTRICTED_BY_POLICY);
                }
            }
        }

        List<NotificationChannel> finalPermittedChannels = filterByConsent(intersectedChannels, consentDecision, excludedChannels);
        if (finalPermittedChannels.isEmpty()) {
            reasons.add(PolicyReasonCode.CHANNEL_NOT_ALLOWED);
            return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.SUPPRESS, reasons,
                    "No permitted delivery channels remain after intersecting policy '" + winningPolicy.getPolicyKey() + "' and recipient preferences",
                    winningPolicy.getPolicyKey(), winningPolicy.getActiveVersionNumber(), candidateKeys,
                    effectivePriority, List.of(), excludedChannels, recipientCategory,
                    consentDecision.getPolicySource(), dryRun, evalTime, correlationId);
        }

        return buildDecision(decisionId, type, purpose, PolicyDecisionOutcome.ALLOW, reasons,
                "Notification allowed by policy '" + winningPolicy.getPolicyKey() + "' (v" + winningPolicy.getActiveVersionNumber() + ")",
                winningPolicy.getPolicyKey(), winningPolicy.getActiveVersionNumber(), candidateKeys,
                effectivePriority, finalPermittedChannels, excludedChannels, recipientCategory,
                consentDecision.getPolicySource(), dryRun, evalTime, correlationId);
    }

    // =========================================================================
    // Administrative CRUD, Versioning, Activation & Rollback Operations
    // =========================================================================

    @Transactional(readOnly = true)
    public PageResponse<NotificationPolicyResponse> listPolicies(
            String search,
            PolicyLifecycleStatus status,
            PolicyScopeType scopeType,
            Long tenantId,
            int page,
            int size
    ) {
        ensureDefaultPoliciesSeeded();
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(boundedPage, boundedSize,
                Sort.by(Sort.Order.desc("precedence"), Sort.Order.asc("policyKey")));
        Page<NotificationPolicy> policies = policyRepository.searchPolicies(
                StringUtils.hasText(search) ? search.trim() : null,
                status,
                scopeType,
                tenantId,
                pageable
        );
        return PageResponse.of(policies, NotificationPolicyResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public NotificationPolicyResponse getPolicyByKey(String policyKey) {
        ensureDefaultPoliciesSeeded();
        NotificationPolicy policy = policyRepository.findByPolicyKey(normalizeKey(policyKey))
                .orElseThrow(() -> new ResourceNotFoundException("NotificationPolicy", "policyKey", policyKey));
        return NotificationPolicyResponse.fromEntity(policy);
    }

    @Transactional(readOnly = true)
    public List<NotificationPolicyVersionResponse> getPolicyHistory(String policyKey) {
        ensureDefaultPoliciesSeeded();
        String normalizedKey = normalizeKey(policyKey);
        if (!policyRepository.existsByPolicyKey(normalizedKey)) {
            throw new ResourceNotFoundException("NotificationPolicy", "policyKey", policyKey);
        }
        return versionRepository.findByPolicyKeyOrderByVersionNumberDesc(normalizedKey)
                .stream()
                .map(NotificationPolicyVersionResponse::fromEntity)
                .toList();
    }

    @Transactional
    public NotificationPolicyResponse createDraftPolicy(
            NotificationPolicyRequest request,
            String actorId,
            String actorRole,
            Long callerTenantId,
            String correlationId
    ) {
        ensureDefaultPoliciesSeeded();
        enforceAdminScopeAuthorization(request.getScopeType(), request.getTenantId(), actorRole, callerTenantId);
        validatePolicyRequest(request);

        String normalizedKey = normalizeKey(request.getPolicyKey());
        if (policyRepository.existsByPolicyKey(normalizedKey)) {
            throw new IllegalArgumentException("Notification policy with key '" + normalizedKey + "' already exists");
        }

        LocalDateTime now = LocalDateTime.now();
        String channelsCsv = joinChannelsCsv(parseAndValidateChannels(request.getAllowedChannels()));
        String categoriesCsv = joinCategoriesCsv(parseAndValidateRecipientCategories(request.getEligibleRecipientCategories()));

        NotificationPolicy policy = NotificationPolicy.builder()
                .policyKey(normalizedKey)
                .name(request.getName().trim())
                .description(request.getDescription())
                .scopeType(request.getScopeType())
                .tenantId(request.getTenantId())
                .targetPurpose(request.getTargetPurpose())
                .targetNotificationType(request.getTargetNotificationType())
                .precedence(request.getPrecedence())
                .status(PolicyLifecycleStatus.DRAFT)
                .activeVersionNumber(null)
                .latestVersionNumber(1)
                .actionOutcome(request.getActionOutcome())
                .assignedPriority(request.getAssignedPriority())
                .minPriority(request.getMinPriority())
                .maxPriority(request.getMaxPriority())
                .allowedChannelsCsv(channelsCsv)
                .eligibleRecipientCategoriesCsv(categoriesCsv)
                .effectiveFrom(request.getEffectiveFrom())
                .effectiveUntil(request.getEffectiveUntil())
                .createdBy(actorId)
                .updatedBy(actorId)
                .createdAt(now)
                .updatedAt(now)
                .build();

        NotificationPolicy saved = policyRepository.save(policy);
        versionRepository.save(buildVersionSnapshot(
                saved,
                1,
                PolicyLifecycleStatus.DRAFT,
                StringUtils.hasText(request.getChangeReason()) ? request.getChangeReason() : "Created initial draft v1",
                null,
                actorId,
                actorRole,
                correlationId,
                null
        ));

        auditPolicyMutation("CREATE_DRAFT_POLICY", saved.getPolicyKey(), null, 1,
                saved.getScopeType(), saved.getTenantId(), actorId, actorRole, correlationId, request.getChangeReason());
        return NotificationPolicyResponse.fromEntity(saved);
    }

    @Transactional
    public NotificationPolicyResponse updatePolicyDraft(
            String policyKey,
            NotificationPolicyRequest request,
            String actorId,
            String actorRole,
            Long callerTenantId,
            String correlationId
    ) {
        ensureDefaultPoliciesSeeded();
        String normalizedKey = normalizeKey(policyKey);
        NotificationPolicy existing = policyRepository.findByPolicyKey(normalizedKey)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationPolicy", "policyKey", policyKey));

        enforceAdminScopeAuthorization(existing.getScopeType(), existing.getTenantId(), actorRole, callerTenantId);
        enforceAdminScopeAuthorization(request.getScopeType(), request.getTenantId(), actorRole, callerTenantId);

        if (request.getExpectedLockVersion() != null
                && !Objects.equals(existing.getLockVersion(), request.getExpectedLockVersion())) {
            throw new IllegalStateException("Concurrent modification detected for policy '" + normalizedKey
                    + "': expected lockVersion " + request.getExpectedLockVersion()
                    + " but found " + existing.getLockVersion());
        }

        request.setPolicyKey(normalizedKey);
        validatePolicyRequest(request);

        int previousVersion = existing.getLatestVersionNumber();
        int nextVersion = previousVersion + 1;

        String channelsCsv = joinChannelsCsv(parseAndValidateChannels(request.getAllowedChannels()));
        String categoriesCsv = joinCategoriesCsv(parseAndValidateRecipientCategories(request.getEligibleRecipientCategories()));

        existing.setName(request.getName().trim());
        existing.setDescription(request.getDescription());
        existing.setScopeType(request.getScopeType());
        existing.setTenantId(request.getTenantId());
        existing.setTargetPurpose(request.getTargetPurpose());
        existing.setTargetNotificationType(request.getTargetNotificationType());
        existing.setPrecedence(request.getPrecedence());
        existing.setLatestVersionNumber(nextVersion);
        existing.setActionOutcome(request.getActionOutcome());
        existing.setAssignedPriority(request.getAssignedPriority());
        existing.setMinPriority(request.getMinPriority());
        existing.setMaxPriority(request.getMaxPriority());
        existing.setAllowedChannelsCsv(channelsCsv);
        existing.setEligibleRecipientCategoriesCsv(categoriesCsv);
        existing.setEffectiveFrom(request.getEffectiveFrom());
        existing.setEffectiveUntil(request.getEffectiveUntil());
        existing.setUpdatedBy(actorId);

        NotificationPolicy saved = policyRepository.saveAndFlush(existing);
        versionRepository.save(buildVersionSnapshot(
                saved,
                nextVersion,
                PolicyLifecycleStatus.DRAFT,
                StringUtils.hasText(request.getChangeReason()) ? request.getChangeReason() : "Updated policy draft to v" + nextVersion,
                null,
                actorId,
                actorRole,
                correlationId,
                null
        ));

        invalidatePolicyCache();
        auditPolicyMutation("UPDATE_POLICY_VERSION", saved.getPolicyKey(), previousVersion, nextVersion,
                saved.getScopeType(), saved.getTenantId(), actorId, actorRole, correlationId, request.getChangeReason());
        return NotificationPolicyResponse.fromEntity(saved);
    }

    @Transactional
    public NotificationPolicyResponse activatePolicy(
            String policyKey,
            Long expectedLockVersion,
            String reason,
            String actorId,
            String actorRole,
            Long callerTenantId,
            String correlationId
    ) {
        ensureDefaultPoliciesSeeded();
        String normalizedKey = normalizeKey(policyKey);
        NotificationPolicy policy = policyRepository.findByPolicyKey(normalizedKey)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationPolicy", "policyKey", policyKey));

        enforceAdminScopeAuthorization(policy.getScopeType(), policy.getTenantId(), actorRole, callerTenantId);

        if (expectedLockVersion != null && !Objects.equals(policy.getLockVersion(), expectedLockVersion)) {
            throw new IllegalStateException("Concurrent activation conflict for policy '" + normalizedKey
                    + "': expected lockVersion " + expectedLockVersion + " but found " + policy.getLockVersion());
        }

        // Re-validate policy configuration prior to activation
        validatePolicyRequest(toValidationRequest(policy));

        LocalDateTime now = LocalDateTime.now();
        Integer previousActiveVersion = policy.getActiveVersionNumber();
        Integer versionToActivate = policy.getLatestVersionNumber();

        List<NotificationPolicyVersion> history = versionRepository.findByPolicyIdOrderByVersionNumberDesc(policy.getId());
        for (NotificationPolicyVersion ver : history) {
            if (ver.getVersionNumber().equals(versionToActivate)) {
                ver.setStatus(PolicyLifecycleStatus.ACTIVE);
                ver.setActivatedAt(now);
                if (StringUtils.hasText(reason)) {
                    ver.setChangeReason(reason);
                }
                versionRepository.save(ver);
            } else if (ver.getStatus() == PolicyLifecycleStatus.ACTIVE) {
                ver.setStatus(PolicyLifecycleStatus.SUPERSEDED);
                versionRepository.save(ver);
            }
        }

        policy.setStatus(PolicyLifecycleStatus.ACTIVE);
        policy.setActiveVersionNumber(versionToActivate);
        policy.setActivatedBy(actorId);
        policy.setActivatedAt(now);
        policy.setUpdatedBy(actorId);

        NotificationPolicy saved = policyRepository.saveAndFlush(policy);
        invalidatePolicyCache();

        auditPolicyMutation("ACTIVATE_POLICY", saved.getPolicyKey(), previousActiveVersion, versionToActivate,
                saved.getScopeType(), saved.getTenantId(), actorId, actorRole, correlationId, reason);
        return NotificationPolicyResponse.fromEntity(saved);
    }

    @Transactional
    public NotificationPolicyResponse deactivatePolicy(
            String policyKey,
            String reason,
            String actorId,
            String actorRole,
            Long callerTenantId,
            String correlationId
    ) {
        ensureDefaultPoliciesSeeded();
        String normalizedKey = normalizeKey(policyKey);
        NotificationPolicy policy = policyRepository.findByPolicyKey(normalizedKey)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationPolicy", "policyKey", policyKey));

        enforceAdminScopeAuthorization(policy.getScopeType(), policy.getTenantId(), actorRole, callerTenantId);

        if ("PURPOSE_ESSENTIAL_SECURITY_POLICY".equals(normalizedKey) || "GLOBAL_DEFAULT_POLICY".equals(normalizedKey)) {
            throw new IllegalArgumentException("Core platform baseline policy '" + normalizedKey + "' cannot be deactivated");
        }

        Integer prevActive = policy.getActiveVersionNumber();
        policy.setStatus(PolicyLifecycleStatus.INACTIVE);
        policy.setUpdatedBy(actorId);

        NotificationPolicy saved = policyRepository.saveAndFlush(policy);
        invalidatePolicyCache();

        auditPolicyMutation("DEACTIVATE_POLICY", saved.getPolicyKey(), prevActive, prevActive,
                saved.getScopeType(), saved.getTenantId(), actorId, actorRole, correlationId, reason);
        return NotificationPolicyResponse.fromEntity(saved);
    }

    @Transactional
    public NotificationPolicyResponse rollbackPolicy(
            String policyKey,
            int targetVersionNumber,
            String reason,
            String actorId,
            String actorRole,
            Long callerTenantId,
            String correlationId
    ) {
        ensureDefaultPoliciesSeeded();
        String normalizedKey = normalizeKey(policyKey);
        NotificationPolicy policy = policyRepository.findByPolicyKey(normalizedKey)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationPolicy", "policyKey", policyKey));

        enforceAdminScopeAuthorization(policy.getScopeType(), policy.getTenantId(), actorRole, callerTenantId);

        NotificationPolicyVersion targetSnapshot = versionRepository
                .findByPolicyIdAndVersionNumber(policy.getId(), targetVersionNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "NotificationPolicyVersion", "versionNumber", targetVersionNumber));

        LocalDateTime now = LocalDateTime.now();
        Integer previousVersion = policy.getActiveVersionNumber() != null
                ? policy.getActiveVersionNumber()
                : policy.getLatestVersionNumber();
        int newVersionNumber = policy.getLatestVersionNumber() + 1;

        // Mark currently active version as ROLLED_BACK (preserving full history)
        List<NotificationPolicyVersion> history = versionRepository.findByPolicyIdOrderByVersionNumberDesc(policy.getId());
        for (NotificationPolicyVersion ver : history) {
            if (ver.getStatus() == PolicyLifecycleStatus.ACTIVE) {
                ver.setStatus(PolicyLifecycleStatus.ROLLED_BACK);
                versionRepository.save(ver);
            }
        }

        // Apply snapshot fields to master policy and activate as new traceable version
        policy.setName(targetSnapshot.getName());
        policy.setDescription(targetSnapshot.getDescription());
        policy.setScopeType(targetSnapshot.getScopeType());
        policy.setTenantId(targetSnapshot.getTenantId());
        policy.setTargetPurpose(targetSnapshot.getTargetPurpose());
        policy.setTargetNotificationType(targetSnapshot.getTargetNotificationType());
        policy.setPrecedence(targetSnapshot.getPrecedence());
        policy.setActionOutcome(targetSnapshot.getActionOutcome());
        policy.setAssignedPriority(targetSnapshot.getAssignedPriority());
        policy.setMinPriority(targetSnapshot.getMinPriority());
        policy.setMaxPriority(targetSnapshot.getMaxPriority());
        policy.setAllowedChannelsCsv(targetSnapshot.getAllowedChannelsCsv());
        policy.setEligibleRecipientCategoriesCsv(targetSnapshot.getEligibleRecipientCategoriesCsv());
        policy.setEffectiveFrom(targetSnapshot.getEffectiveFrom());
        policy.setEffectiveUntil(targetSnapshot.getEffectiveUntil());
        policy.setStatus(PolicyLifecycleStatus.ACTIVE);
        policy.setActiveVersionNumber(newVersionNumber);
        policy.setLatestVersionNumber(newVersionNumber);
        policy.setUpdatedBy(actorId);
        policy.setActivatedBy(actorId);
        policy.setActivatedAt(now);

        NotificationPolicy saved = policyRepository.saveAndFlush(policy);

        String rollbackReason = StringUtils.hasText(reason)
                ? reason
                : "Rolled back to historical version v" + targetVersionNumber;
        versionRepository.save(buildVersionSnapshot(
                saved,
                newVersionNumber,
                PolicyLifecycleStatus.ACTIVE,
                rollbackReason,
                targetVersionNumber,
                actorId,
                actorRole,
                correlationId,
                now
        ));

        invalidatePolicyCache();
        auditPolicyMutation("ROLLBACK_POLICY_VERSION", saved.getPolicyKey(), previousVersion, newVersionNumber,
                saved.getScopeType(), saved.getTenantId(), actorId, actorRole, correlationId,
                "restoredFromVersion=" + targetVersionNumber + "; " + rollbackReason);
        return NotificationPolicyResponse.fromEntity(saved);
    }

    // =========================================================================
    // Helper & Precedence Methods
    // =========================================================================

    private List<NotificationPolicy> loadActivePoliciesCached() {
        long nowNanos = System.nanoTime();
        List<NotificationPolicy> local = this.cachedActivePolicies;
        if (local != null && nowNanos < this.cacheExpiresAtNanos) {
            return local;
        }
        List<NotificationPolicy> loaded = policyRepository.findByStatusOrderByPrecedenceDescPolicyKeyAsc(PolicyLifecycleStatus.ACTIVE);
        if (loaded.isEmpty()) {
            ensureDefaultPoliciesSeeded();
            loaded = policyRepository.findByStatusOrderByPrecedenceDescPolicyKeyAsc(PolicyLifecycleStatus.ACTIVE);
        }
        this.cachedActivePolicies = List.copyOf(loaded);
        this.cacheExpiresAtNanos = nowNanos + ACTIVE_POLICY_CACHE_TTL_NANOS;
        return this.cachedActivePolicies;
    }

    private boolean isPolicyApplicable(
            NotificationPolicy policy,
            NotificationType type,
            CommunicationPurpose purpose,
            Long tenantId,
            LocalDateTime evalTime
    ) {
        if (policy.getStatus() != PolicyLifecycleStatus.ACTIVE) {
            return false;
        }
        if (policy.getEffectiveFrom() != null && evalTime.isBefore(policy.getEffectiveFrom())) {
            return false;
        }
        if (policy.getEffectiveUntil() != null && !evalTime.isBefore(policy.getEffectiveUntil())) {
            return false;
        }
        return switch (policy.getScopeType()) {
            case TENANT_SCOPED -> {
                if (tenantId == null || !Objects.equals(policy.getTenantId(), tenantId)) {
                    yield false;
                }
                boolean typeMatch = policy.getTargetNotificationType() == null || policy.getTargetNotificationType() == type;
                boolean purposeMatch = policy.getTargetPurpose() == null || policy.getTargetPurpose() == purpose;
                yield typeMatch && purposeMatch;
            }
            case NOTIFICATION_TYPE -> policy.getTargetNotificationType() == type;
            case COMMUNICATION_PURPOSE -> policy.getTargetPurpose() == purpose;
            case GLOBAL_DEFAULT -> true;
        };
    }

    private Comparator<NotificationPolicy> policyPrecedenceComparator() {
        return Comparator
                .comparingInt((NotificationPolicy p) -> p.getScopeType().getSpecificityRank()).reversed()
                .thenComparing(Comparator.comparingInt((NotificationPolicy p) -> p.getPrecedence() != null ? p.getPrecedence() : 0).reversed())
                .thenComparing(Comparator.comparingInt((NotificationPolicy p) -> p.getActionOutcome().getRestrictivenessRank()).reversed())
                .thenComparing(NotificationPolicy::getPolicyKey);
    }

    private boolean isBuiltInRoleEligibleForType(RecipientCategory category, NotificationType type) {
        if (category == RecipientCategory.SUPER_ADMIN || category == RecipientCategory.ANY) {
            return true;
        }
        return switch (type) {
            case VERIFICATION_REVIEWER_ACTION_REQUIRED,
                 VERIFICATION_CASE_ASSIGNED,
                 VERIFICATION_REVIEWER_REASSIGNED ->
                    category == RecipientCategory.VERIFICATION_REVIEWER
                            || category == RecipientCategory.COMPANY_ADMIN;
            case COMPANY_SUSPENDED,
                 COMPANY_APPROVED,
                 COMPANY_VERIFICATION_REJECTED ->
                    category == RecipientCategory.COMPANY_ADMIN
                            || category == RecipientCategory.RECRUITER
                            || category == RecipientCategory.VERIFICATION_REVIEWER;
            default -> true;
        };
    }

    private List<NotificationChannel> filterByConsent(
            Set<NotificationChannel> candidates,
            ConsentDecision consentDecision,
            Map<String, String> excludedChannels
    ) {
        List<NotificationChannel> permitted = new ArrayList<>();
        for (NotificationChannel ch : candidates) {
            if (ch == NotificationChannel.IN_APP || ch == NotificationChannel.WEBSOCKET) {
                if (consentDecision.isInAppAllowed()) {
                    permitted.add(ch);
                } else {
                    excludedChannels.put(ch.name(), "Disabled by recipient in-app preference");
                }
            } else if (ch == NotificationChannel.EMAIL) {
                if (consentDecision.isEmailAllowed()) {
                    permitted.add(ch);
                } else {
                    excludedChannels.put(ch.name(), "Disabled by recipient email preference");
                }
            } else if (ch.isOperational()) {
                permitted.add(ch);
            }
        }
        return permitted;
    }

    private void enforceAdminScopeAuthorization(
            PolicyScopeType scopeType,
            Long policyTenantId,
            String actorRole,
            Long callerTenantId
    ) {
        String normalizedRole = actorRole != null ? actorRole.toUpperCase(Locale.ROOT) : "";
        boolean isGlobalSuperAdmin = normalizedRole.contains("SUPERADMIN")
                || normalizedRole.contains("SUPER_ADMIN")
                || normalizedRole.contains("INTERNAL_SERVICE")
                || (normalizedRole.contains("ADMIN") && !normalizedRole.contains("COMPANY_ADMIN"));

        if (isGlobalSuperAdmin) {
            return;
        }

        if (normalizedRole.contains("COMPANY_ADMIN")) {
            if (scopeType != PolicyScopeType.TENANT_SCOPED) {
                throw new AccessDeniedException("COMPANY_ADMIN may only manage TENANT_SCOPED notification policies");
            }
            if (callerTenantId == null || !Objects.equals(callerTenantId, policyTenantId)) {
                throw new AccessDeniedException("Cross-tenant policy modification is forbidden for COMPANY_ADMIN");
            }
            return;
        }

        throw new AccessDeniedException("Insufficient privileges to manage notification policies");
    }

    private List<NotificationChannel> parseAndValidateChannels(List<String> rawChannels) {
        if (rawChannels == null || rawChannels.isEmpty()) {
            return List.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL, NotificationChannel.WEBSOCKET);
        }
        Set<NotificationChannel> set = new LinkedHashSet<>();
        for (String raw : rawChannels) {
            if (!StringUtils.hasText(raw)) continue;
            NotificationChannel ch;
            try {
                ch = NotificationChannel.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("UNSUPPORTED_CHANNEL_REJECTED: Unknown channel '" + raw + "'");
            }
            if (!ch.isOperational()) {
                throw new IllegalArgumentException(
                        "UNSUPPORTED_CHANNEL_REJECTED: Channel '" + ch.name() + "' is PLANNED and cannot be authorized by active policy");
            }
            set.add(ch);
        }
        return new ArrayList<>(set);
    }

    private Set<NotificationChannel> parsePolicyChannels(String csv) {
        Set<NotificationChannel> set = EnumSet.noneOf(NotificationChannel.class);
        if (!StringUtils.hasText(csv)) {
            return set;
        }
        for (String token : csv.split(",")) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) continue;
            try {
                NotificationChannel ch = NotificationChannel.valueOf(trimmed.toUpperCase(Locale.ROOT));
                if (ch.isOperational()) {
                    set.add(ch);
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        return set;
    }

    private List<RecipientCategory> parseAndValidateRecipientCategories(List<String> rawCategories) {
        if (rawCategories == null || rawCategories.isEmpty()) {
            return List.of(RecipientCategory.ANY);
        }
        Set<RecipientCategory> set = new LinkedHashSet<>();
        for (String raw : rawCategories) {
            if (!StringUtils.hasText(raw)) continue;
            try {
                set.add(RecipientCategory.valueOf(raw.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Invalid recipient category '" + raw + "'");
            }
        }
        return set.isEmpty() ? List.of(RecipientCategory.ANY) : new ArrayList<>(set);
    }

    private String joinChannelsCsv(List<NotificationChannel> channels) {
        return channels.stream().map(Enum::name).collect(Collectors.joining(","));
    }

    private String joinCategoriesCsv(List<RecipientCategory> categories) {
        return categories.stream().map(Enum::name).collect(Collectors.joining(","));
    }

    private String normalizeKey(String key) {
        if (!StringUtils.hasText(key)) {
            throw new IllegalArgumentException("Policy key must not be blank");
        }
        return key.trim().toUpperCase(Locale.ROOT);
    }

    private NotificationPolicy toTransientEntity(NotificationPolicyRequest req) {
        return NotificationPolicy.builder()
                .policyKey(normalizeKey(req.getPolicyKey()))
                .name(req.getName())
                .description(req.getDescription())
                .scopeType(req.getScopeType())
                .tenantId(req.getTenantId())
                .targetPurpose(req.getTargetPurpose())
                .targetNotificationType(req.getTargetNotificationType())
                .precedence(req.getPrecedence())
                .status(PolicyLifecycleStatus.ACTIVE)
                .activeVersionNumber(0)
                .latestVersionNumber(0)
                .actionOutcome(req.getActionOutcome())
                .assignedPriority(req.getAssignedPriority())
                .minPriority(req.getMinPriority())
                .maxPriority(req.getMaxPriority())
                .allowedChannelsCsv(joinChannelsCsv(parseAndValidateChannels(req.getAllowedChannels())))
                .eligibleRecipientCategoriesCsv(joinCategoriesCsv(parseAndValidateRecipientCategories(req.getEligibleRecipientCategories())))
                .effectiveFrom(req.getEffectiveFrom())
                .effectiveUntil(req.getEffectiveUntil())
                .build();
    }

    private NotificationPolicyRequest toValidationRequest(NotificationPolicy policy) {
        return NotificationPolicyRequest.builder()
                .policyKey(policy.getPolicyKey())
                .name(policy.getName())
                .description(policy.getDescription())
                .scopeType(policy.getScopeType())
                .tenantId(policy.getTenantId())
                .targetPurpose(policy.getTargetPurpose())
                .targetNotificationType(policy.getTargetNotificationType())
                .precedence(policy.getPrecedence())
                .actionOutcome(policy.getActionOutcome())
                .assignedPriority(policy.getAssignedPriority())
                .minPriority(policy.getMinPriority())
                .maxPriority(policy.getMaxPriority())
                .allowedChannels(Arrays.asList(policy.getAllowedChannelsCsv().split(",")))
                .eligibleRecipientCategories(Arrays.asList(policy.getEligibleRecipientCategoriesCsv().split(",")))
                .effectiveFrom(policy.getEffectiveFrom())
                .effectiveUntil(policy.getEffectiveUntil())
                .build();
    }

    private NotificationPolicyVersion buildVersionSnapshot(
            NotificationPolicy policy,
            int versionNumber,
            PolicyLifecycleStatus status,
            String changeReason,
            Integer restoredFromVersion,
            String actorId,
            String actorRole,
            String correlationId,
            LocalDateTime activatedAt
    ) {
        return NotificationPolicyVersion.builder()
                .policyId(policy.getId())
                .policyKey(policy.getPolicyKey())
                .versionNumber(versionNumber)
                .status(status)
                .name(policy.getName())
                .description(policy.getDescription())
                .scopeType(policy.getScopeType())
                .tenantId(policy.getTenantId())
                .targetPurpose(policy.getTargetPurpose())
                .targetNotificationType(policy.getTargetNotificationType())
                .precedence(policy.getPrecedence())
                .actionOutcome(policy.getActionOutcome())
                .assignedPriority(policy.getAssignedPriority())
                .minPriority(policy.getMinPriority())
                .maxPriority(policy.getMaxPriority())
                .allowedChannelsCsv(policy.getAllowedChannelsCsv())
                .eligibleRecipientCategoriesCsv(policy.getEligibleRecipientCategoriesCsv())
                .effectiveFrom(policy.getEffectiveFrom())
                .effectiveUntil(policy.getEffectiveUntil())
                .changeReason(changeReason)
                .restoredFromVersion(restoredFromVersion)
                .actorId(actorId)
                .actorRole(actorRole)
                .correlationId(correlationId)
                .createdAt(LocalDateTime.now())
                .activatedAt(activatedAt)
                .build();
    }

    private PolicyDecisionResponse buildDecision(
            String decisionId,
            NotificationType type,
            CommunicationPurpose purpose,
            PolicyDecisionOutcome outcome,
            List<PolicyReasonCode> reasons,
            String explanation,
            String matchedPolicyKey,
            Integer matchedPolicyVersion,
            List<String> candidatePolicyKeys,
            NotificationPriority effectivePriority,
            List<NotificationChannel> permittedChannels,
            Map<String, String> excludedChannels,
            RecipientCategory recipientCategory,
            String consentPolicySource,
            boolean dryRun,
            LocalDateTime evaluatedAt,
            String correlationId
    ) {
        return PolicyDecisionResponse.builder()
                .decisionId(decisionId)
                .notificationType(type)
                .communicationPurpose(purpose)
                .outcome(outcome)
                .dispatchPermitted(outcome.isDispatchPermitted())
                .reasonCodes(reasons)
                .explanation(explanation)
                .matchedPolicyKey(matchedPolicyKey)
                .matchedPolicyVersion(matchedPolicyVersion)
                .candidatePolicyKeys(candidatePolicyKeys)
                .effectivePriority(effectivePriority)
                .permittedChannels(permittedChannels)
                .excludedChannels(excludedChannels)
                .resolvedRecipientCategory(recipientCategory)
                .consentPolicySource(consentPolicySource)
                .dryRun(dryRun)
                .evaluatedAt(evaluatedAt)
                .correlationId(correlationId)
                .build();
    }

    private void auditPolicyMutation(
            String action,
            String policyKey,
            Integer previousVersion,
            Integer newVersion,
            PolicyScopeType scopeType,
            Long tenantId,
            String actorId,
            String actorRole,
            String correlationId,
            String reason
    ) {
        log.info("NOTIFICATION_POLICY_AUDIT action={} policyKey={} previousVersion={} newVersion={} scope={} tenantId={} actorId={} actorRole={} correlationId={} reason={}",
                action,
                policyKey,
                previousVersion != null ? previousVersion : "NONE",
                newVersion != null ? newVersion : "NONE",
                scopeType,
                tenantId != null ? tenantId : "GLOBAL",
                actorId != null ? actorId : "UNKNOWN",
                actorRole != null ? actorRole : "UNKNOWN",
                correlationId != null ? correlationId : "NONE",
                consentPolicyEvaluator.sanitizeSensitiveContent(reason != null ? reason : "N/A"));
    }
}

