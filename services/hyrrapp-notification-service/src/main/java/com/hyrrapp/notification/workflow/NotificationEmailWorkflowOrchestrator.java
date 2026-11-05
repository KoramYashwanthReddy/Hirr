package com.hyrrapp.notification.workflow;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.NotificationResponse;
import com.hyrrapp.notification.dto.PolicyDecisionResponse;
import com.hyrrapp.notification.dto.PolicyEvaluationRequest;
import com.hyrrapp.notification.email.EmailRenderRequest;
import com.hyrrapp.notification.email.EmailRenderResult;
import com.hyrrapp.notification.email.EmailTemplateRenderingEngine;
import com.hyrrapp.notification.entity.EmailStudioTemplateVersion;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.PolicyDecisionOutcome;
import com.hyrrapp.notification.entity.RecipientCategory;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.EmailNotificationService;
import com.hyrrapp.notification.service.EmailTemplateStudioService;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.ConsentDecision;
import com.hyrrapp.notification.service.NotificationPolicyService;
import com.hyrrapp.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Module 20: Central Email Workflow Orchestrator connecting Authentication, Identity,
 * Account Recovery, Recruitment, and Administrative events to:
 * - Module 12/14 Notification Persistence & Contracts
 * - Module 13 Idempotency & Stale-Aggregate Ordering Protection
 * - Module 15 Consent, Privacy Sanitization & Tenant Isolation
 * - Module 17 Notification Policy Evaluation
 * - Module 19 Active PUBLISHED Template Version Resolution
 * - Module 18 Accessible, Localized, Escaped Email Rendering Engine
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationEmailWorkflowOrchestrator {

    public static final String TRUSTED_PLATFORM_ORIGIN = "https://app.hirrapp.com";

    private static final Set<String> CONFIDENTIAL_VARIABLE_KEYS = Set.of(
            "internalnotes",
            "internalevaluation",
            "recruiternotes",
            "recruiterprivatecomment",
            "privateassessment",
            "interviewernotes",
            "interviewersecretnotes",
            "internalcancellationreason",
            "confidentialreason",
            "rawtoken",
            "verificationtoken",
            "resettoken",
            "password",
            "newpassword",
            "oldpassword",
            "passwordhash",
            "secretkey",
            "clientsecret",
            "internalmoderationnote"
    );

    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;
    private final NotificationDeliveryRecordRepository deliveryRecordRepository;
    private final NotificationPolicyService policyService;
    private final NotificationConsentPolicyEvaluator consentEvaluator;
    private final EmailTemplateStudioService templateStudioService;
    private final EmailTemplateRenderingEngine renderingEngine;
    private final EmailNotificationService emailNotificationService;
    private final NotificationEmailProperties emailProperties;

    /**
     * Tracks highest processed aggregate version per (aggregateScope -> version)
     * to prevent stale/out-of-order interview reschedules or application updates
     * from sending outdated information.
     */
    private final Map<String, Long> aggregateVersionHighWaterMark = new ConcurrentHashMap<>();

    @Transactional
    public EmailWorkflowExecutionResult executeWorkflow(EmailWorkflowTriggerRequest request) {
        if (request == null || !StringUtils.hasText(request.getWorkflowOrEventType())) {
            throw new BadRequestException("workflowOrEventType is required to execute an email workflow");
        }

        EmailWorkflowType workflowType = EmailWorkflowType.fromEventOrWorkflowKey(request.getWorkflowOrEventType())
                .orElseThrow(() -> new BadRequestException(
                        "Unsupported email workflow or event type: " + request.getWorkflowOrEventType()));

        if (request.getRecipientUserId() == null || request.getRecipientUserId() <= 0) {
            throw new BadRequestException("recipientUserId must be a positive identifier");
        }

        // 1. Confidential field stripping (never expose internal recruiter/interviewer notes or secrets)
        List<String> strippedFields = new ArrayList<>();
        Map<String, String> safeVariables = sanitizeVariables(request.getVariables(), strippedFields);

        // 2. Tenant boundary validation for multi-tenant recruitment/admin workflows
        validateTenantIsolation(workflowType, request, safeVariables);

        // 3. No-op transition suppression (e.g., APPLICATION_STATUS_CHANGED where previousState == newState)
        if (isNoOpStateTransition(workflowType, request)) {
            log.info("Suppressing no-op state transition for workflow {} (state remained '{}')",
                    workflowType.name(), request.getNewState());
            return EmailWorkflowExecutionResult.builder()
                    .workflowKey(workflowType.name())
                    .category(workflowType.getCategory())
                    .sourceEventType(request.getWorkflowOrEventType())
                    .notificationType(workflowType.getNotificationType().name())
                    .communicationPurpose(workflowType.getCommunicationPurpose().name())
                    .intentCreated(false)
                    .deduplicated(false)
                    .rendered(false)
                    .strippedConfidentialFields(strippedFields)
                    .workflowDeliveryStatus("SUPPRESSED_NO_OP_TRANSITION")
                    .suppressionOrFailureReason("Previous state and new state are identical: " + request.getNewState())
                    .executedAt(Instant.now())
                    .build();
        }

        // 4. Stale aggregate / superseded schedule protection
        if (isStaleAggregateEvent(workflowType, request)) {
            log.info("Suppressing stale/outdated aggregate event for workflow {} aggregate {} version {}",
                    workflowType.name(), request.getAggregateId(), request.getAggregateVersion());
            return EmailWorkflowExecutionResult.builder()
                    .workflowKey(workflowType.name())
                    .category(workflowType.getCategory())
                    .sourceEventType(request.getWorkflowOrEventType())
                    .notificationType(workflowType.getNotificationType().name())
                    .communicationPurpose(workflowType.getCommunicationPurpose().name())
                    .intentCreated(false)
                    .deduplicated(false)
                    .rendered(false)
                    .strippedConfidentialFields(strippedFields)
                    .workflowDeliveryStatus("SUPPRESSED_STALE_EVENT")
                    .suppressionOrFailureReason("Outdated aggregate version " + request.getAggregateVersion()
                            + " superseded by newer version for aggregate " + request.getAggregateId())
                    .executedAt(Instant.now())
                    .build();
        }

        // 5. Idempotency check
        String effectiveIdempotencyKey = resolveIdempotencyKey(workflowType, request);
        Optional<Notification> existingNotifOpt = notificationRepository.findByIdempotencyKey(effectiveIdempotencyKey);
        if (existingNotifOpt.isPresent()) {
            Notification existing = existingNotifOpt.get();
            log.info("Workflow {} deduplicated via idempotencyKey {}", workflowType.name(), effectiveIdempotencyKey);
            return EmailWorkflowExecutionResult.builder()
                    .workflowKey(workflowType.name())
                    .category(workflowType.getCategory())
                    .sourceEventType(request.getWorkflowOrEventType())
                    .notificationType(existing.getType().name())
                    .communicationPurpose(workflowType.getCommunicationPurpose().name())
                    .notificationId(existing.getId())
                    .intentCreated(false)
                    .deduplicated(true)
                    .policyKey(existing.getPolicyKey())
                    .policyVersion(existing.getPolicyVersion())
                    .templateKey(workflowType.getCanonicalTemplateKey())
                    .resolvedLocale(normalizeLocale(request.getLocale()))
                    .rendered(false)
                    .strippedConfidentialFields(strippedFields)
                    .workflowDeliveryStatus("DEDUPLICATED_ALREADY_PROCESSED")
                    .executedAt(Instant.now())
                    .build();
        }

        // 6. Resolve active PUBLISHED template from Module 19 (ignoring unvalidated DRAFTs)
        String requestedLocale = normalizeLocale(request.getLocale());
        Optional<EmailStudioTemplateVersion> publishedVersionOpt =
                templateStudioService.resolveActivePublishedVersion(workflowType.getCanonicalTemplateKey(), requestedLocale);

        Integer publishedVersionNum = publishedVersionOpt.map(EmailStudioTemplateVersion::getVersionNumber).orElse(1);
        String templateResolutionSource = publishedVersionOpt.isPresent()
                ? "MODULE_19_PUBLISHED_VERSION"
                : "MODULE_18_BASELINE";
        String resolvedLocale = publishedVersionOpt.map(EmailStudioTemplateVersion::getLocale).orElse(requestedLocale);

        // 7. Construct safe title, persisted message (redacting any raw query token), and trusted CTA link
        WorkflowCopy copy = buildWorkflowCopy(workflowType, request, safeVariables, publishedVersionOpt.orElse(null));

        // 8. Evaluate Module 17 Notification Policy & Module 15 Consent
        PolicyDecisionResponse policyDecision = policyService.evaluate(PolicyEvaluationRequest.builder()
                .tenantId(request.getTenantId())
                .callerTenantId(request.getTenantId())
                .userId(request.getRecipientUserId())
                .recipientRole(request.getRecipientRole())
                .notificationType(workflowType.getNotificationType())
                .requestedPriority(workflowType.getDefaultPriority())
                .requestedChannels(List.of("IN_APP", "EMAIL"))
                .correlationId(request.getCorrelationId())
                .build());

        ConsentDecision consentDecision = consentEvaluator.evaluate(
                request.getRecipientUserId(), workflowType.getNotificationType());

        // 9. Create Notification Intent via NotificationService (persists in-app record & audit trail)
        CreateNotificationCommand createCmd = CreateNotificationCommand.builder()
                .tenantId(request.getTenantId())
                .userId(request.getRecipientUserId())
                .userEmail(request.getRecipientEmail())
                .recipientEmail(request.getRecipientEmail())
                .type(workflowType.getNotificationType())
                .channel(NotificationChannel.EMAIL)
                .requestedPriority(policyDecision.getEffectivePriority() != null
                        ? policyDecision.getEffectivePriority()
                        : workflowType.getDefaultPriority())
                .recipientRole(request.getRecipientRole())
                .title(copy.persistedTitle)
                .message(copy.persistedMessage)
                .relatedResourceType(workflowType.getDefaultResourceType())
                .relatedResourceId(request.getRelatedResourceId())
                .idempotencyKey(effectiveIdempotencyKey)
                .sourceEventId(request.getEventId())
                .correlationId(request.getCorrelationId())
                .build();

        NotificationResponse createdResponse = notificationService.createNotification(createCmd);
        Notification persistedNotification = (createdResponse != null && createdResponse.getId() != null)
                ? notificationRepository.findById(createdResponse.getId()).orElse(null)
                : null;

        boolean emailAllowedByPolicy = policyDecision.getOutcome() == PolicyDecisionOutcome.ALLOW
                && policyDecision.getPermittedChannels() != null
                && policyDecision.getPermittedChannels().contains(NotificationChannel.EMAIL);
        boolean emailAllowedByConsent = consentDecision.isAllowed() && consentDecision.isEmailAllowed();

        if (!emailAllowedByPolicy || !emailAllowedByConsent
                || (persistedNotification != null
                    && persistedNotification.getLifecycleStatus() == NotificationLifecycleStatus.CANCELLED)) {
            String reason = !emailAllowedByConsent
                    ? consentDecision.getSuppressionReason()
                    : policyDecision.getExplanation();
            return EmailWorkflowExecutionResult.builder()
                    .workflowKey(workflowType.name())
                    .category(workflowType.getCategory())
                    .sourceEventType(request.getWorkflowOrEventType())
                    .notificationType(workflowType.getNotificationType().name())
                    .communicationPurpose(workflowType.getCommunicationPurpose().name())
                    .notificationId(createdResponse != null ? createdResponse.getId() : null)
                    .intentCreated(true)
                    .deduplicated(false)
                    .policyOutcome(policyDecision.getOutcome().name())
                    .policyKey(policyDecision.getMatchedPolicyKey())
                    .policyVersion(policyDecision.getMatchedPolicyVersion())
                    .consentAllowed(emailAllowedByConsent)
                    .templateKey(workflowType.getCanonicalTemplateKey())
                    .publishedTemplateVersion(publishedVersionNum)
                    .templateResolutionSource(templateResolutionSource)
                    .resolvedLocale(resolvedLocale)
                    .rendered(false)
                    .strippedConfidentialFields(strippedFields)
                    .constructedActionUrl(copy.safeActionUrlForAudit)
                    .workflowDeliveryStatus("SUPPRESSED_BY_POLICY_OR_CONSENT")
                    .suppressionOrFailureReason(reason)
                    .executedAt(Instant.now())
                    .build();
        }

        // 10. Render Email via Module 18 EmailTemplateRenderingEngine using Module 19 active PUBLISHED version
        EmailRenderRequest renderRequest = EmailRenderRequest.builder()
                .templateId(workflowType.getCanonicalTemplateKey())
                .templateVersion(EmailTemplateRenderingEngine.DEFAULT_VERSION)
                .locale(resolvedLocale)
                .communicationPurpose(workflowType.getCommunicationPurpose())
                .recipientName(StringUtils.hasText(request.getRecipientName()) ? request.getRecipientName() : "HirrApp Member")
                .subject(copy.emailSubject)
                .preheader(copy.emailPreheader)
                .title(copy.emailHeading)
                .message(copy.emailBodyMessage)
                .statusBadgeLabel(copy.statusBadgeLabel)
                .statusBadgeTone(copy.statusBadgeTone)
                .primaryCtaLabel(copy.primaryCtaLabel)
                .primaryCtaUrl(copy.transientEmailCtaUrl)
                .securityCallout(copy.securityCallout)
                .referenceCode(effectiveIdempotencyKey)
                .metadataItems(copy.metadataItems)
                .variables(new LinkedHashMap<String, Object>(safeVariables))
                .build();

        EmailRenderResult renderResult = renderingEngine.render(renderRequest);

        // 11. Find or update the delivery record created during notification dispatch
        NotificationDeliveryRecord deliveryRecord = null;
        if (StringUtils.hasText(request.getRecipientEmail()) && persistedNotification != null) {
            String emailIdempKey = "email-" + effectiveIdempotencyKey;
            deliveryRecord = deliveryRecordRepository.findByIdempotencyKey(emailIdempKey)
                    .orElseGet(() -> emailNotificationService.dispatchEmail(
                            request.getRecipientUserId(), request.getRecipientEmail(), persistedNotification));
            if (deliveryRecord != null) {
                deliveryRecord.setSubject(renderResult.getSubject());
                deliveryRecord = deliveryRecordRepository.save(deliveryRecord);
            }
        }

        String truthfulStatus = resolveTruthfulDeliveryStatus(deliveryRecord);

        return EmailWorkflowExecutionResult.builder()
                .workflowKey(workflowType.name())
                .category(workflowType.getCategory())
                .sourceEventType(request.getWorkflowOrEventType())
                .notificationType(workflowType.getNotificationType().name())
                .communicationPurpose(workflowType.getCommunicationPurpose().name())
                .notificationId(createdResponse != null ? createdResponse.getId() : null)
                .deliveryRecordId(deliveryRecord != null ? deliveryRecord.getId() : null)
                .intentCreated(true)
                .deduplicated(false)
                .policyOutcome(policyDecision.getOutcome().name())
                .policyKey(policyDecision.getMatchedPolicyKey())
                .policyVersion(policyDecision.getMatchedPolicyVersion())
                .consentAllowed(true)
                .templateKey(renderResult.getTemplateId())
                .publishedTemplateVersion(publishedVersionNum)
                .templateResolutionSource(templateResolutionSource)
                .resolvedLocale(renderResult.getResolvedLocale())
                .rendered(true)
                .renderedSubject(renderResult.getSubject())
                .contentSha256(renderResult.getContentSha256())
                .workflowDeliveryStatus(truthfulStatus)
                .providerMessageId(deliveryRecord != null ? deliveryRecord.getProviderMessageId() : null)
                .strippedConfidentialFields(strippedFields)
                .constructedActionUrl(copy.safeActionUrlForAudit)
                .executedAt(Instant.now())
                .build();
    }

    /**
     * Constructs a trusted platform HTTPS action URL. Explicitly ignores any untrusted
     * Host or X-Forwarded-Host header supplied by external callers.
     */
    public String buildTrustedActionUrl(String relativePath, String untrustedHostHeader) {
        if (StringUtils.hasText(untrustedHostHeader)) {
            log.warn("Ignored untrusted Host header '{}' during security link construction; enforcing {}",
                    untrustedHostHeader, TRUSTED_PLATFORM_ORIGIN);
        }
        if (!StringUtils.hasText(relativePath)) {
            return TRUSTED_PLATFORM_ORIGIN + "/app/notifications";
        }
        String trimmed = relativePath.trim();
        if (!trimmed.startsWith("/")) {
            trimmed = "/" + trimmed;
        }
        return TRUSTED_PLATFORM_ORIGIN + trimmed;
    }

    public List<Map<String, Object>> getCanonicalWorkflowCatalog() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (EmailWorkflowType wf : EmailWorkflowType.values()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("workflowKey", wf.name());
            item.put("category", wf.getCategory());
            item.put("notificationType", wf.getNotificationType().name());
            item.put("communicationPurpose", wf.getCommunicationPurpose().name());
            item.put("canonicalTemplateKey", wf.getCanonicalTemplateKey());
            item.put("defaultPriority", wf.getDefaultPriority().name());
            item.put("essentialSecurityNonOptOut", wf.isEssentialSecurityNonOptOut());
            item.put("supportedEventTypes", wf.getSupportedEventTypes());
            item.put("description", wf.getDescription());
            list.add(item);
        }
        return list;
    }

    private Map<String, String> sanitizeVariables(Map<String, String> rawVars, List<String> strippedFieldsOut) {
        Map<String, String> sanitized = new LinkedHashMap<>();
        if (rawVars == null || rawVars.isEmpty()) {
            return sanitized;
        }
        for (Map.Entry<String, String> entry : rawVars.entrySet()) {
            String key = entry.getKey();
            if (key == null) {
                continue;
            }
            String normalizedKey = key.trim().toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
            if (CONFIDENTIAL_VARIABLE_KEYS.contains(normalizedKey)) {
                strippedFieldsOut.add(key);
                continue;
            }
            String val = entry.getValue();
            if (val != null) {
                sanitized.put(key.trim(), consentEvaluator.sanitizeSensitiveContent(val));
            }
        }
        return sanitized;
    }

    private void validateTenantIsolation(
            EmailWorkflowType workflowType,
            EmailWorkflowTriggerRequest request,
            Map<String, String> variables) {
        String recipientTenantStr = variables.get("recipientTenantId");
        if (StringUtils.hasText(recipientTenantStr) && request.getTenantId() != null) {
            try {
                Long recipientTenantId = Long.parseLong(recipientTenantStr.trim());
                if (!request.getTenantId().equals(recipientTenantId)) {
                    throw new AccessDeniedException(
                            "Cross-tenant workflow execution denied for workflow " + workflowType.name()
                                    + ": event tenantId=" + request.getTenantId()
                                    + " does not match recipientTenantId=" + recipientTenantId);
                }
            } catch (NumberFormatException ignored) {
                // Non-numeric tenant hint ignored
            }
        }
    }

    private boolean isNoOpStateTransition(EmailWorkflowTriggerRequest request) {
        return StringUtils.hasText(request.getPreviousState())
                && StringUtils.hasText(request.getNewState())
                && request.getPreviousState().trim().equalsIgnoreCase(request.getNewState().trim());
    }

    private boolean isNoOpStateTransition(EmailWorkflowType workflowType, EmailWorkflowTriggerRequest request) {
        if (workflowType == EmailWorkflowType.WF_REC_APPLICATION_STATUS_CHANGED) {
            return isNoOpStateTransition(request);
        }
        return false;
    }

    private boolean isStaleAggregateEvent(EmailWorkflowType workflowType, EmailWorkflowTriggerRequest request) {
        if (!StringUtils.hasText(request.getAggregateId()) || request.getAggregateVersion() == null) {
            return false;
        }
        String key = workflowType.getCategory() + ":" + request.getAggregateId().trim();
        Long incomingVersion = request.getAggregateVersion();
        Long currentHighWater = aggregateVersionHighWaterMark.get(key);
        if (currentHighWater != null && incomingVersion < currentHighWater) {
            return true;
        }
        aggregateVersionHighWaterMark.merge(key, incomingVersion, Math::max);
        return false;
    }

    private String resolveIdempotencyKey(EmailWorkflowType workflowType, EmailWorkflowTriggerRequest request) {
        if (StringUtils.hasText(request.getIdempotencyKey())) {
            return request.getIdempotencyKey().trim();
        }
        if (StringUtils.hasText(request.getEventId())) {
            return "wf-" + workflowType.name().toLowerCase(Locale.ROOT)
                    + "-" + request.getEventId().trim()
                    + "-u" + request.getRecipientUserId();
        }
        return "wf-" + workflowType.name().toLowerCase(Locale.ROOT)
                + "-u" + request.getRecipientUserId()
                + "-" + UUID.randomUUID();
    }

    private RecipientCategory resolveRecipientCategory(String role) {
        if (!StringUtils.hasText(role)) {
            return RecipientCategory.ANY;
        }
        String norm = role.trim().toUpperCase(Locale.ROOT);
        if (norm.contains("CANDIDATE")) return RecipientCategory.CANDIDATE;
        if (norm.contains("RECRUITER") || norm.contains("HIRING")) return RecipientCategory.RECRUITER;
        if (norm.contains("COMPANY_ADMIN") || norm.contains("EMPLOYER")) return RecipientCategory.COMPANY_ADMIN;
        if (norm.contains("REVIEWER") || norm.contains("VERIFIER")) return RecipientCategory.VERIFICATION_REVIEWER;
        if (norm.contains("SUPER_ADMIN") || norm.contains("ADMIN")) return RecipientCategory.SUPER_ADMIN;
        return RecipientCategory.ANY;
    }

    private String resolveTruthfulDeliveryStatus(NotificationDeliveryRecord record) {
        if (record == null) {
            return emailProperties.isEnabled() ? "QUEUED_NO_RECIPIENT_EMAIL" : "SIMULATED_DELIVERY_DISABLED";
        }
        if (!emailProperties.isEnabled()
                || (record.getProviderMessageId() != null && record.getProviderMessageId().startsWith("simulated-"))) {
            return "SIMULATED_DELIVERY_DISABLED";
        }
        if (record.getStatus() == NotificationDeliveryRecord.DeliveryStatus.DELIVERED) {
            return "DELIVERED";
        }
        return record.getStatus().name();
    }

    private String normalizeLocale(String locale) {
        if (!StringUtils.hasText(locale)) {
            return "en";
        }
        return locale.trim().replace('_', '-').toLowerCase(Locale.ROOT);
    }

    private static class WorkflowCopy {
        String emailSubject;
        String emailPreheader;
        String emailHeading;
        String emailBodyMessage;
        String persistedTitle;
        String persistedMessage;
        String statusBadgeLabel;
        String statusBadgeTone;
        String primaryCtaLabel;
        String transientEmailCtaUrl;
        String safeActionUrlForAudit;
        String securityCallout;
        Map<String, String> metadataItems = new LinkedHashMap<>();
    }

    private WorkflowCopy buildWorkflowCopy(
            EmailWorkflowType workflowType,
            EmailWorkflowTriggerRequest request,
            Map<String, String> vars,
            EmailStudioTemplateVersion publishedTemplate) {

        WorkflowCopy copy = new WorkflowCopy();
        String jobTitle = vars.getOrDefault("jobTitle", "Open Position");
        String companyName = vars.getOrDefault("companyName", "HirrApp Organization");
        String appStatus = StringUtils.hasText(request.getNewState())
                ? request.getNewState()
                : vars.getOrDefault("applicationStatus", "UNDER_REVIEW");
        String scheduledTime = StringUtils.hasText(request.getScheduledTimeIso())
                ? request.getScheduledTimeIso()
                : vars.getOrDefault("scheduledTime", "Scheduled Slot");
        String timezone = StringUtils.hasText(request.getTimezone())
                ? request.getTimezone()
                : vars.getOrDefault("timezone", "UTC");
        String interviewFormat = vars.getOrDefault("interviewFormat", "Video Interview");
        String expiresMinutes = vars.getOrDefault("expiresInMinutes", "15");

        switch (workflowType) {
            case WF_AUTH_REGISTRATION_CONFIRMED -> {
                copy.emailSubject = "Welcome to HirrApp: Your Account Registration Is Confirmed";
                copy.emailPreheader = "Your HirrApp account has been created. Complete your profile or verify your email.";
                copy.emailHeading = "Welcome to HirrApp";
                copy.emailBodyMessage = "Your HirrApp account registration is confirmed. You can now sign in to manage your career profile and recruitment workflows.";
                copy.statusBadgeLabel = "ACCOUNT CREATED";
                copy.statusBadgeTone = "SUCCESS";
                copy.primaryCtaLabel = "Open HirrApp Dashboard";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/app/dashboard", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.securityCallout = "If you did not create a HirrApp account, please contact HirrApp Security immediately.";
                copy.metadataItems.put("Account Status", "Registered");
            }
            case WF_AUTH_EMAIL_VERIFICATION_REQUESTED -> {
                String actionPath = vars.getOrDefault("trustedVerificationPath", "/auth/verify-email");
                copy.emailSubject = "HirrApp Security: Verify Your Email Address";
                copy.emailPreheader = "Use this single-use verification link within " + expiresMinutes + " minutes to verify your email.";
                copy.emailHeading = "Verify Your Email Address";
                copy.emailBodyMessage = "Please verify the email address associated with your HirrApp account. This verification link is single-use and expires in " + expiresMinutes + " minutes.";
                copy.statusBadgeLabel = "VERIFICATION REQUIRED";
                copy.statusBadgeTone = "WARNING";
                copy.primaryCtaLabel = "Verify Email Address";
                copy.transientEmailCtaUrl = buildTrustedActionUrl(actionPath, request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = TRUSTED_PLATFORM_ORIGIN + "/auth/verify-email?token=[REDACTED]";
                copy.securityCallout = "Never share this verification link with anyone. If you did not request email verification, you can safely ignore this message.";
                copy.metadataItems.put("Validity Window", expiresMinutes + " minutes (Single-Use)");
            }
            case WF_AUTH_EMAIL_VERIFIED -> {
                copy.emailSubject = "HirrApp Security: Your Email Address Has Been Verified";
                copy.emailPreheader = "Your HirrApp account email verification is complete.";
                copy.emailHeading = "Email Verification Complete";
                copy.emailBodyMessage = "Your email address has been verified for your HirrApp account.";
                copy.statusBadgeLabel = "EMAIL VERIFIED";
                copy.statusBadgeTone = "SUCCESS";
                copy.primaryCtaLabel = "Open Account Settings";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/app/settings/security", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.securityCallout = "This is an essential security confirmation for your HirrApp account.";
            }
            case WF_AUTH_PASSWORD_RESET_REQUESTED -> {
                String actionPath = vars.getOrDefault("trustedResetPath", "/auth/reset-password");
                copy.emailSubject = "HirrApp Security: Password Reset Request";
                copy.emailPreheader = "Single-use password reset link valid for " + expiresMinutes + " minutes.";
                copy.emailHeading = "Password Reset Requested";
                copy.emailBodyMessage = "We received a request to reset the password for your HirrApp account. Use the button below to set a new password. This link is single-use and expires in " + expiresMinutes + " minutes.";
                copy.statusBadgeLabel = "PASSWORD RESET";
                copy.statusBadgeTone = "WARNING";
                copy.primaryCtaLabel = "Reset Password";
                copy.transientEmailCtaUrl = buildTrustedActionUrl(actionPath, request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = TRUSTED_PLATFORM_ORIGIN + "/auth/reset-password?token=[REDACTED]";
                copy.securityCallout = "If you did not request a password reset, no changes have been made to your account. Do not forward this email.";
                copy.metadataItems.put("Link Expiration", expiresMinutes + " minutes (Single-Use)");
            }
            case WF_AUTH_PASSWORD_RESET_COMPLETED -> {
                copy.emailSubject = "HirrApp Security Alert: Your Password Was Changed";
                copy.emailPreheader = "Your HirrApp account password was reset and active sessions were revoked.";
                copy.emailHeading = "Password Reset Completed";
                copy.emailBodyMessage = "The password for your HirrApp account was successfully reset. All prior password-reset tokens and active refresh sessions have been revoked.";
                copy.statusBadgeLabel = "PASSWORD UPDATED";
                copy.statusBadgeTone = "SUCCESS";
                copy.primaryCtaLabel = "Review Account Security";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/app/settings/security", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.securityCallout = "If you did not perform this password reset, lock your account and contact HirrApp Security immediately.";
                copy.metadataItems.put("Action", "Password Reset & Session Revocation");
            }
            case WF_AUTH_SECURITY_ACCOUNT_CHANGED -> {
                String changeSummary = vars.getOrDefault("changeType", "Security Credential Update");
                copy.emailSubject = "HirrApp Security Alert: Account Security Settings Updated";
                copy.emailPreheader = "A security-sensitive setting on your HirrApp account was modified.";
                copy.emailHeading = "Account Security Change Detected";
                copy.emailBodyMessage = "A security-relevant change (" + changeSummary + ") was recorded on your HirrApp account.";
                copy.statusBadgeLabel = "SECURITY ALERT";
                copy.statusBadgeTone = "WARNING";
                copy.primaryCtaLabel = "Review Security Activity";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/app/settings/security", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.securityCallout = "If you do not recognize this activity, reset your password immediately.";
                copy.metadataItems.put("Change Type", changeSummary);
            }
            case WF_REC_APPLICATION_SUBMITTED -> {
                copy.emailSubject = "HirrApp: Application Submitted for " + jobTitle + " at " + companyName;
                copy.emailPreheader = "Your application for " + jobTitle + " has been received by " + companyName + ".";
                copy.emailHeading = "Application Received";
                copy.emailBodyMessage = "Your application for " + jobTitle + " at " + companyName + " has been submitted and recorded.";
                copy.statusBadgeLabel = "SUBMITTED";
                copy.statusBadgeTone = "INFO";
                copy.primaryCtaLabel = "View Application";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/candidate/applications", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.metadataItems.put("Role", jobTitle);
                copy.metadataItems.put("Organization", companyName);
                copy.metadataItems.put("Status", "SUBMITTED");
            }
            case WF_REC_APPLICATION_STATUS_CHANGED -> {
                copy.emailSubject = "HirrApp: Application Status Updated to " + appStatus + " (" + jobTitle + ")";
                copy.emailPreheader = "Your application for " + jobTitle + " at " + companyName + " is now " + appStatus + ".";
                copy.emailHeading = "Application Status Update";
                copy.emailBodyMessage = "The hiring team at " + companyName + " has updated the status of your application for " + jobTitle + " to " + appStatus + ".";
                copy.statusBadgeLabel = appStatus;
                copy.statusBadgeTone = "REJECTED".equalsIgnoreCase(appStatus) ? "DANGER" : "INFO";
                copy.primaryCtaLabel = "Track Application Status";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/candidate/applications", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.metadataItems.put("Role", jobTitle);
                copy.metadataItems.put("Organization", companyName);
                copy.metadataItems.put("Updated Stage", appStatus);
            }
            case WF_REC_INTERVIEW_SCHEDULED -> {
                copy.emailSubject = "HirrApp: Interview Scheduled for " + jobTitle + " (" + scheduledTime + " " + timezone + ")";
                copy.emailPreheader = "Your " + interviewFormat + " for " + jobTitle + " is scheduled at " + scheduledTime + " (" + timezone + ").";
                copy.emailHeading = "Interview Scheduled";
                copy.emailBodyMessage = "Your " + interviewFormat + " for " + jobTitle + " at " + companyName + " has been scheduled for " + scheduledTime + " (" + timezone + ").";
                copy.statusBadgeLabel = "INTERVIEW SCHEDULED";
                copy.statusBadgeTone = "SUCCESS";
                copy.primaryCtaLabel = "Open Interview Details";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/candidate/interviews", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.metadataItems.put("Role", jobTitle);
                copy.metadataItems.put("Organization", companyName);
                copy.metadataItems.put("Format", interviewFormat);
                copy.metadataItems.put("Scheduled Time", scheduledTime + " (" + timezone + ")");
            }
            case WF_REC_INTERVIEW_RESCHEDULED -> {
                copy.emailSubject = "HirrApp: Interview Rescheduled for " + jobTitle + " (" + scheduledTime + " " + timezone + ")";
                copy.emailPreheader = "Updated schedule: " + scheduledTime + " (" + timezone + ") for " + jobTitle + ".";
                copy.emailHeading = "Interview Rescheduled";
                copy.emailBodyMessage = "Your interview for " + jobTitle + " at " + companyName + " has been rescheduled to " + scheduledTime + " (" + timezone + "). Please disregard earlier time slots.";
                copy.statusBadgeLabel = "RESCHEDULED";
                copy.statusBadgeTone = "WARNING";
                copy.primaryCtaLabel = "Review Updated Schedule";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/candidate/interviews", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.metadataItems.put("Role", jobTitle);
                copy.metadataItems.put("Organization", companyName);
                copy.metadataItems.put("Updated Time", scheduledTime + " (" + timezone + ")");
            }
            case WF_REC_INTERVIEW_CANCELLED -> {
                copy.emailSubject = "HirrApp: Interview Cancelled for " + jobTitle + " at " + companyName;
                copy.emailPreheader = "Your scheduled interview for " + jobTitle + " has been cancelled.";
                copy.emailHeading = "Interview Cancelled";
                copy.emailBodyMessage = "The previously scheduled interview for " + jobTitle + " at " + companyName + " (" + scheduledTime + " " + timezone + ") has been cancelled.";
                copy.statusBadgeLabel = "CANCELLED";
                copy.statusBadgeTone = "DANGER";
                copy.primaryCtaLabel = "View Candidate Portal";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/candidate/interviews", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.metadataItems.put("Role", jobTitle);
                copy.metadataItems.put("Organization", companyName);
                copy.metadataItems.put("Status", "CANCELLED");
            }
            case WF_REC_INTERVIEW_REMINDER -> {
                copy.emailSubject = "HirrApp Reminder: Upcoming Interview for " + jobTitle + " (" + scheduledTime + " " + timezone + ")";
                copy.emailPreheader = "Reminder for your upcoming interview session at " + scheduledTime + " (" + timezone + ").";
                copy.emailHeading = "Upcoming Interview Reminder";
                copy.emailBodyMessage = "This is a reminder for your upcoming " + interviewFormat + " for " + jobTitle + " at " + companyName + " scheduled at " + scheduledTime + " (" + timezone + ").";
                copy.statusBadgeLabel = "UPCOMING REMINDER";
                copy.statusBadgeTone = "WARNING";
                copy.primaryCtaLabel = "Join / View Interview";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/candidate/interviews", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.metadataItems.put("Role", jobTitle);
                copy.metadataItems.put("Scheduled Time", scheduledTime + " (" + timezone + ")");
            }
            case WF_ADMIN_ACCOUNT_SUSPENDED -> {
                String publicReason = vars.getOrDefault("publicSuspensionSummary", "Compliance or policy review required");
                copy.emailSubject = "HirrApp Administrative Notice: Workspace or Account Suspended";
                copy.emailPreheader = "Important administrative notice regarding your HirrApp workspace status.";
                copy.emailHeading = "Account / Workspace Suspended";
                copy.emailBodyMessage = "Your HirrApp workspace or account (" + companyName + ") has been suspended by platform administration. Summary: " + publicReason + ".";
                copy.statusBadgeLabel = "SUSPENDED";
                copy.statusBadgeTone = "DANGER";
                copy.primaryCtaLabel = "Review Compliance Status";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/app/settings/security", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.securityCallout = "This is a mandatory administrative and compliance notification.";
                copy.metadataItems.put("Organization", companyName);
                copy.metadataItems.put("Status", "SUSPENDED");
            }
            case WF_ADMIN_ACCOUNT_REACTIVATED -> {
                copy.emailSubject = "HirrApp Administrative Notice: Workspace Approved & Active (" + companyName + ")";
                copy.emailPreheader = "Your HirrApp organization workspace is now approved and active.";
                copy.emailHeading = "Workspace Approved & Active";
                copy.emailBodyMessage = "Your organization workspace (" + companyName + ") has been approved and activated on HirrApp.";
                copy.statusBadgeLabel = "APPROVED & ACTIVE";
                copy.statusBadgeTone = "SUCCESS";
                copy.primaryCtaLabel = "Open Workspace";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/app/company/verification", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.metadataItems.put("Organization", companyName);
                copy.metadataItems.put("Status", "ACTIVE");
            }
            case WF_ADMIN_COMPANY_INVITATION -> {
                String invitedRole = vars.getOrDefault("invitedRole", "Recruiter");
                String inviterName = vars.getOrDefault("inviterName", "Workspace Administrator");
                copy.emailSubject = "HirrApp: Invitation to Join " + companyName + " as " + invitedRole;
                copy.emailPreheader = inviterName + " invited you to collaborate with " + companyName + " on HirrApp.";
                copy.emailHeading = "Workspace Collaboration Invitation";
                copy.emailBodyMessage = inviterName + " has invited you to join the " + companyName + " workspace on HirrApp with the role " + invitedRole + ".";
                copy.statusBadgeLabel = "TEAM INVITATION";
                copy.statusBadgeTone = "INFO";
                copy.primaryCtaLabel = "Review & Accept Invitation";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/app/invitations", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.metadataItems.put("Organization", companyName);
                copy.metadataItems.put("Assigned Role", invitedRole);
                copy.metadataItems.put("Invited By", inviterName);
            }
            case WF_ADMIN_VERIFICATION_STAGE_UPDATE -> {
                String stageName = vars.getOrDefault("verificationStage", "Trust & Compliance Review");
                String stageOutcome = StringUtils.hasText(request.getNewState())
                        ? request.getNewState()
                        : vars.getOrDefault("stageOutcome", "UPDATED");
                copy.emailSubject = "HirrApp Verification: " + stageName + " (" + stageOutcome + ")";
                copy.emailPreheader = "Your company verification stage '" + stageName + "' is now " + stageOutcome + ".";
                copy.emailHeading = "Company Verification Stage Update";
                copy.emailBodyMessage = "Your organization (" + companyName + ") verification stage '" + stageName + "' has been updated to " + stageOutcome + ".";
                copy.statusBadgeLabel = stageOutcome;
                copy.statusBadgeTone = "APPROVED".equalsIgnoreCase(stageOutcome) ? "SUCCESS" : "WARNING";
                copy.primaryCtaLabel = "Open Verification Center";
                copy.transientEmailCtaUrl = buildTrustedActionUrl("/app/company/verification", request.getUntrustedHostHeader());
                copy.safeActionUrlForAudit = copy.transientEmailCtaUrl;
                copy.metadataItems.put("Organization", companyName);
                copy.metadataItems.put("Stage", stageName);
                copy.metadataItems.put("Decision", stageOutcome);
            }
        }

        // If a custom Module 19 PUBLISHED version above v1 was published by Super Admin, honor its customized subject/title/body templates
        if (publishedTemplate != null && publishedTemplate.getVersionNumber() != null && publishedTemplate.getVersionNumber() > 1) {
            if (StringUtils.hasText(publishedTemplate.getSubjectTemplate())) {
                copy.emailSubject = interpolatePublishedTemplate(publishedTemplate.getSubjectTemplate(), vars, copy.emailSubject);
            }
            if (StringUtils.hasText(publishedTemplate.getTitleTemplate())) {
                copy.emailHeading = interpolatePublishedTemplate(publishedTemplate.getTitleTemplate(), vars, copy.emailHeading);
            }
            if (StringUtils.hasText(publishedTemplate.getBodyMessageTemplate())) {
                copy.emailBodyMessage = interpolatePublishedTemplate(publishedTemplate.getBodyMessageTemplate(), vars, copy.emailBodyMessage);
            }
            if (StringUtils.hasText(publishedTemplate.getStatusBadgeLabel())) {
                copy.statusBadgeLabel = publishedTemplate.getStatusBadgeLabel();
            }
            if (StringUtils.hasText(publishedTemplate.getStatusBadgeTone())) {
                copy.statusBadgeTone = publishedTemplate.getStatusBadgeTone();
            }
        }

        copy.persistedTitle = copy.emailHeading;
        copy.persistedMessage = copy.emailBodyMessage;
        return copy;
    }

    private String interpolatePublishedTemplate(String templateText, Map<String, String> vars, String fallback) {
        if (!StringUtils.hasText(templateText)) {
            return fallback;
        }
        String result = templateText;
        for (Map.Entry<String, String> entry : vars.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                result = result.replace("{{" + entry.getKey() + "}}", entry.getValue());
            }
        }
        // Strip any remaining unresolved placeholder tokens to prevent rendering failure
        result = result.replaceAll("\\{\\{[^}]+}}", "").trim();
        return result.isEmpty() ? fallback : result;
    }
}
