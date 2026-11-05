package com.hyrrapp.notification.email;

import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Module 18: Deterministic, Accessible, Localized & Secure Email Template Rendering Engine.
 * Produces email-client-safe HTML5 table layouts and structured plain-text alternatives
 * with strict variable validation, context-aware HTML/attribute escaping, URL allowlisting,
 * and CR/LF header-injection protection.
 */
@Component
public class EmailTemplateRenderingEngine {

    public static final String TPL_SECURITY_ALERT = "tpl-security-alert-v1";
    public static final String TPL_VERIFICATION_WORKFLOW = "tpl-verification-workflow-v1";
    public static final String TPL_APPLICATION_UPDATE = "tpl-application-update-v1";
    public static final String TPL_INTERVIEW_SCHEDULE = "tpl-interview-schedule-v1";
    public static final String TPL_CALENDAR_REMINDER = "tpl-calendar-reminder-v1";
    public static final String TPL_COMPANY_INVITATION = "tpl-company-invitation-v1";
    public static final String TPL_GENERAL_NOTICE = "tpl-general-notice-v1";

    public static final String DEFAULT_VERSION = "v1";
    public static final String DEFAULT_LOCALE = "en";
    public static final String DEFAULT_BASE_ORIGIN = "https://app.hirrapp.com";
    public static final int MAX_SUBJECT_LENGTH = 180;

    private static final Set<String> SUPPORTED_LOCALES = Set.of("en", "es", "fr", "de", "hi", "ar");
    private static final Set<String> RTL_LOCALES = Set.of("ar", "he", "fa", "ur");
    private static final Set<String> ALLOWED_URL_HOSTS = Set.of(
            "hirrapp.com",
            "www.hirrapp.com",
            "app.hirrapp.com",
            "Verify.hirrapp.com".toLowerCase(Locale.ROOT),
            "localhost",
            "127.0.0.1"
    );

    private static final Pattern UNRESOLVED_PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{[^}]+}}");
    private static final Pattern HEADER_INJECTION_PATTERN = Pattern.compile("[\\r\\n\\u0000-\\u001F\\u007F]");

    private final NotificationConsentPolicyEvaluator consentPolicyEvaluator;
    private final Map<String, TemplateContractSpec> templateRegistry;
    private final Map<String, LocalizedBundle> localeBundles;

    public EmailTemplateRenderingEngine(NotificationConsentPolicyEvaluator consentPolicyEvaluator) {
        this.consentPolicyEvaluator = consentPolicyEvaluator;
        this.templateRegistry = buildTemplateRegistry();
        this.localeBundles = buildLocaleBundles();
    }

    @Getter
    @Builder
    @AllArgsConstructor
    public static class TemplateContractSpec {
        private final String templateId;
        private final String version;
        private final String family;
        private final CommunicationPurpose defaultPurpose;
        private final List<String> requiredVariables;
        private final List<String> optionalVariables;
        private final String defaultStatusTone;
        private final String description;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    private static class LocalizedBundle {
        private final String localeCode;
        private final String greetingPrefix;
        private final String defaultRecipient;
        private final String detailsHeading;
        private final String actionFallbackPrefix;
        private final String referenceLabel;
        private final String timestampLabel;
        private final String essentialSecurityFooterNotice;
        private final String transactionalFooterNotice;
        private final String managePreferencesLabel;
        private final String unsubscribeLabel;
        private final String securityCalloutTitle;
        private final String statusActivePrefix;
    }

    /**
     * Resolves a Notification entity into a structured EmailRenderRequest and renders both HTML and plain text.
     */
    public EmailRenderResult renderForNotification(Notification notification, String requestedLocale) {
        if (notification == null) {
            throw new EmailRenderingException(EmailRenderErrorCode.MISSING_REQUIRED_VARIABLE,
                    TPL_GENERAL_NOTICE, "notification", "Notification entity is required for rendering");
        }
        NotificationType type = notification.getType() != null ? notification.getType() : NotificationType.GENERAL;
        String templateId = resolveTemplateIdForType(type);
        CommunicationPurpose purpose = consentPolicyEvaluator.classifyPurpose(type);

        Map<String, String> metadata = new LinkedHashMap<>();
        if (notification.getRelatedResourceType() != null) {
            metadata.put("Context", notification.getRelatedResourceType().name());
        }
        if (notification.getRelatedResourceId() != null) {
            metadata.put("Reference ID", String.valueOf(notification.getRelatedResourceId()));
        }
        if (notification.getPriority() != null) {
            metadata.put("Priority", notification.getPriority().name());
        }

        String title = StringUtils.hasText(notification.getTitle())
                ? notification.getTitle().trim()
                : defaultTitleForType(type);
        String message = StringUtils.hasText(notification.getMessage())
                ? notification.getMessage().trim()
                : title;

        String actionUrl = notification.getId() != null
                ? "/app/notifications/" + notification.getId()
                : "/app/notifications";

        EmailRenderRequest request = EmailRenderRequest.builder()
                .templateId(templateId)
                .templateVersion(DEFAULT_VERSION)
                .locale(requestedLocale)
                .notificationType(type)
                .communicationPurpose(purpose)
                .subject(title)
                .title(title)
                .preheader(truncateClean(message, 110))
                .message(message)
                .statusBadgeLabel(type.name().replace('_', ' '))
                .statusBadgeTone(resolveToneForType(type))
                .metadataItems(metadata)
                .primaryCtaLabel("View in HirrApp")
                .primaryCtaUrl(actionUrl)
                .referenceCode(notification.getId() != null ? "NTF-" + notification.getId() : null)
                .build();

        return render(request);
    }

    /**
     * Core deterministic rendering pipeline.
     * Validates template, version, locale, required variables, URLs, and subject header safety,
     * then produces accessible HTML5 table markup and structured plain text.
     */
    public EmailRenderResult render(EmailRenderRequest request) {
        if (request == null) {
            throw new EmailRenderingException(EmailRenderErrorCode.MISSING_REQUIRED_VARIABLE,
                    "request is required");
        }

        String templateId = StringUtils.hasText(request.getTemplateId())
                ? request.getTemplateId().trim()
                : resolveTemplateIdForType(request.getNotificationType());

        TemplateContractSpec spec = templateRegistry.get(templateId);
        if (spec == null) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.UNKNOWN_TEMPLATE,
                    templateId,
                    "templateId",
                    "Unknown email template identifier: " + templateId
            );
        }

        String version = StringUtils.hasText(request.getTemplateVersion())
                ? request.getTemplateVersion().trim()
                : DEFAULT_VERSION;
        if (!spec.getVersion().equalsIgnoreCase(version)) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.UNSUPPORTED_VERSION,
                    templateId,
                    "templateVersion",
                    "Unsupported template version '" + version + "' for template '" + templateId + "' (expected " + spec.getVersion() + ")"
            );
        }

        // Locale resolution with deterministic fallback: exact -> base language -> en
        String requestedLocaleRaw = StringUtils.hasText(request.getLocale()) ? request.getLocale().trim() : DEFAULT_LOCALE;
        LocaleResolution localeResolution = resolveLocale(requestedLocaleRaw);
        LocalizedBundle bundle = localeBundles.get(localeResolution.resolvedLocale());
        String dir = RTL_LOCALES.contains(localeResolution.resolvedLocale()) ? "rtl" : "ltr";
        String textAlign = "rtl".equals(dir) ? "right" : "left";

        // Validate required variables & reject unresolved {{...}} placeholders
        validateRequiredVariables(spec, request);

        String rawSubject = StringUtils.hasText(request.getSubject()) ? request.getSubject() : request.getTitle();
        String safeSubject = sanitizeAndValidateSubject(templateId, rawSubject);

        String cleanTitle = sanitizeTextValue(templateId, "title", request.getTitle());
        String cleanMessage = sanitizeTextValue(templateId, "message", request.getMessage());
        String cleanPreheader = StringUtils.hasText(request.getPreheader())
                ? sanitizeTextValue(templateId, "preheader", request.getPreheader())
                : truncateClean(cleanMessage, 110);
        String cleanRecipient = StringUtils.hasText(request.getRecipientName())
                ? sanitizeTextValue(templateId, "recipientName", request.getRecipientName())
                : bundle.getDefaultRecipient();

        CommunicationPurpose purpose = request.getCommunicationPurpose() != null
                ? request.getCommunicationPurpose()
                : (request.getNotificationType() != null
                    ? consentPolicyEvaluator.classifyPurpose(request.getNotificationType())
                    : spec.getDefaultPurpose());

        boolean includesUnsubscribe = purpose != CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE;

        // Validate optional URLs before rendering
        String validatedPrimaryUrl = null;
        String cleanPrimaryLabel = null;
        if (StringUtils.hasText(request.getPrimaryCtaUrl())) {
            validatedPrimaryUrl = validateAndSanitizeUrl(templateId, "primaryCtaUrl", request.getPrimaryCtaUrl());
            cleanPrimaryLabel = StringUtils.hasText(request.getPrimaryCtaLabel())
                    ? sanitizeTextValue(templateId, "primaryCtaLabel", request.getPrimaryCtaLabel())
                    : "Open in HirrApp";
        }

        String validatedSecondaryUrl = null;
        String cleanSecondaryLabel = null;
        if (StringUtils.hasText(request.getSecondaryLinkUrl())) {
            validatedSecondaryUrl = validateAndSanitizeUrl(templateId, "secondaryLinkUrl", request.getSecondaryLinkUrl());
            cleanSecondaryLabel = StringUtils.hasText(request.getSecondaryLinkLabel())
                    ? sanitizeTextValue(templateId, "secondaryLinkLabel", request.getSecondaryLinkLabel())
                    : validatedSecondaryUrl;
        }

        // Merge metadata items and template variables into a clean ordered map
        Map<String, String> mergedMetadata = buildCleanMetadata(templateId, request, localeResolution.resolvedLocale());

        List<String> componentsUsed = new ArrayList<>();
        componentsUsed.add("shell-container");
        componentsUsed.add("brand-header");
        componentsUsed.add("heading-block");
        componentsUsed.add("body-copy");

        String statusBadgeHtml = "";
        String statusBadgeText = "";
        if (StringUtils.hasText(request.getStatusBadgeLabel())) {
            String cleanBadge = sanitizeTextValue(templateId, "statusBadgeLabel", request.getStatusBadgeLabel());
            String tone = StringUtils.hasText(request.getStatusBadgeTone())
                    ? request.getStatusBadgeTone().trim().toUpperCase(Locale.ROOT)
                    : spec.getDefaultStatusTone();
            statusBadgeHtml = renderStatusBadgeHtml(cleanBadge, tone);
            statusBadgeText = "[" + resolveStatusSymbol(tone) + " " + cleanBadge + "]";
            componentsUsed.add("status-badge");
        }

        String metadataHtml = "";
        if (!mergedMetadata.isEmpty()) {
            metadataHtml = renderMetadataPanelHtml(bundle.getDetailsHeading(), mergedMetadata, textAlign);
            componentsUsed.add("metadata-panel");
        }

        String securityCalloutHtml = "";
        String cleanSecurityCallout = null;
        if (StringUtils.hasText(request.getSecurityCallout())
                || purpose == CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE) {
            cleanSecurityCallout = StringUtils.hasText(request.getSecurityCallout())
                    ? sanitizeTextValue(templateId, "securityCallout", request.getSecurityCallout())
                    : bundle.getEssentialSecurityFooterNotice();
            securityCalloutHtml = renderSecurityCalloutHtml(bundle.getSecurityCalloutTitle(), cleanSecurityCallout, textAlign);
            componentsUsed.add("security-callout");
        }

        String ctaHtml = "";
        if (validatedPrimaryUrl != null) {
            ctaHtml = renderPrimaryButtonHtml(cleanPrimaryLabel, validatedPrimaryUrl, bundle.getActionFallbackPrefix(), textAlign);
            componentsUsed.add("primary-cta-button");
        }

        String secondaryLinkHtml = "";
        if (validatedSecondaryUrl != null) {
            secondaryLinkHtml = renderSecondaryLinkHtml(cleanSecondaryLabel, validatedSecondaryUrl, textAlign);
            componentsUsed.add("secondary-link");
        }

        String cleanReferenceCode = StringUtils.hasText(request.getReferenceCode())
                ? sanitizeTextValue(templateId, "referenceCode", request.getReferenceCode())
                : null;

        componentsUsed.add("divider");
        componentsUsed.add("purpose-aware-footer");

        String htmlBody = assembleFullHtmlDocument(
                localeResolution.resolvedLocale(),
                dir,
                textAlign,
                cleanSubjectForTitle(safeSubject),
                cleanPreheader,
                bundle.getGreetingPrefix() + " " + cleanRecipient + ",",
                cleanTitle,
                statusBadgeHtml,
                cleanMessage,
                metadataHtml,
                ctaHtml,
                secondaryLinkHtml,
                securityCalloutHtml,
                bundle,
                includesUnsubscribe,
                cleanReferenceCode
        );

        String plainTextBody = assemblePlainTextDocument(
                bundle,
                cleanRecipient,
                cleanTitle,
                statusBadgeText,
                cleanMessage,
                mergedMetadata,
                cleanPrimaryLabel,
                validatedPrimaryUrl,
                cleanSecondaryLabel,
                validatedSecondaryUrl,
                cleanSecurityCallout,
                includesUnsubscribe,
                cleanReferenceCode
        );

        String sha256 = computeSha256(safeSubject + "\n" + htmlBody + "\n" + plainTextBody);

        return EmailRenderResult.builder()
                .templateId(templateId)
                .templateVersion(spec.getVersion())
                .templateFamily(spec.getFamily())
                .requestedLocale(requestedLocaleRaw)
                .resolvedLocale(localeResolution.resolvedLocale())
                .localeFallbackApplied(localeResolution.fallbackApplied())
                .textDirection(dir)
                .communicationPurpose(purpose)
                .includesUnsubscribeFooter(includesUnsubscribe)
                .subject(safeSubject)
                .preheader(cleanPreheader)
                .htmlBody(htmlBody)
                .plainTextBody(plainTextBody)
                .contentSha256(sha256)
                .componentsUsed(Collections.unmodifiableList(componentsUsed))
                .build();
    }

    public String resolveTemplateIdForType(NotificationType type) {
        if (type == null) {
            return TPL_GENERAL_NOTICE;
        }
        return switch (type) {
            case COMPANY_SUSPENDED,
                 VERIFICATION_ACTION_REQUIRED,
                 VERIFICATION_SLA_BREACHED,
                 EMAIL_VERIFICATION_COMPLETED,
                 AUTH_REGISTRATION_CONFIRMED,
                 AUTH_EMAIL_VERIFICATION_REQUESTED,
                 AUTH_PASSWORD_RESET_REQUESTED,
                 AUTH_PASSWORD_RESET_COMPLETED,
                 AUTH_SECURITY_ACCOUNT_CHANGED,
                 ADMIN_ACCOUNT_SUSPENDED,
                 ADMIN_ACCOUNT_REACTIVATED -> TPL_SECURITY_ALERT;
            case APPLICATION_CREATED,
                 APPLICATION_STATUS_CHANGED -> TPL_APPLICATION_UPDATE;
            case INTERVIEW_CREATED,
                 INTERVIEW_RESCHEDULED,
                 INTERVIEW_CANCELLED,
                 INTERVIEW_COMPLETED,
                 INTERVIEW_NO_SHOW -> TPL_INTERVIEW_SCHEDULE;
            case INTERVIEW_REMINDER,
                 CALENDAR_EVENT_CREATED,
                 CALENDAR_EVENT_UPDATED,
                 CALENDAR_EVENT_RESCHEDULED,
                 CALENDAR_EVENT_CANCELLED,
                 CALENDAR_EVENT_REMINDER,
                 CALENDAR_PARTICIPANT_INVITED,
                 CALENDAR_INVITATION_ACCEPTED,
                 CALENDAR_INVITATION_DECLINED,
                 CALENDAR_ATTENDANCE_RECORDED,
                 VERIFICATION_SLA_WARNING,
                 VERIFICATION_ESCALATED -> TPL_CALENDAR_REMINDER;
            case COMPANY_INVITATION,
                 ROLE_ACTIVATED,
                 INVITATION_ACCEPTED,
                 INVITATION_REVOKED,
                 INVITATION_EXPIRED -> TPL_COMPANY_INVITATION;
            case VERIFICATION_CASE_CREATED,
                 VERIFICATION_STARTED,
                 VERIFICATION_STAGE_AVAILABLE,
                 VERIFICATION_STAGE_SUBMITTED,
                 VERIFICATION_STAGE_APPROVED,
                 VERIFICATION_STAGE_REJECTED,
                 VERIFICATION_STATUS_CHANGED,
                 VERIFICATION_COMPLETED,
                 VERIFICATION_EVIDENCE_UPLOADED,
                 CORRECTION_REQUEST_CREATED,
                 CORRECTION_REQUEST_UPDATED,
                 CORRECTION_RESPONSE_SUBMITTED,
                 VERIFICATION_RESUBMITTED,
                 ADDITIONAL_CORRECTION_REQUIRED,
                 VERIFICATION_CASE_ASSIGNED,
                 VERIFICATION_REVIEWER_REASSIGNED,
                 VERIFICATION_REVIEWER_ACTION_REQUIRED,
                 VERIFICATION_MESSAGE_RECEIVED,
                 CLARIFICATION_REQUESTED,
                 COMPANY_APPROVED,
                 COMPANY_VERIFICATION_REJECTED,
                 COMPANY_STATUS_CHANGED,
                 COMPANY_REGISTRATION_RECEIVED,
                 VERIFICATION_REVERIFICATION_REQUIRED -> TPL_VERIFICATION_WORKFLOW;
            default -> TPL_GENERAL_NOTICE;
        };
    }

    public Map<String, TemplateContractSpec> getTemplateRegistry() {
        return Collections.unmodifiableMap(templateRegistry);
    }

    public Set<String> getSupportedLocales() {
        return SUPPORTED_LOCALES;
    }

    /**
     * Context-aware HTML text node escaping.
     */
    public String escapeHtmlText(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(input.length() + 16);
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Context-aware HTML attribute escaping (escapes quotes, angle brackets, ampersands, backticks, equals).
     */
    public String escapeHtmlAttribute(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(input.length() + 16);
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                case '`' -> sb.append("&#96;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Validates and normalizes CTA and link URLs.
     * Rejects javascript:, data:, vbscript:, file:, control chars, and unapproved external domains.
     */
    public String validateAndSanitizeUrl(String templateId, String fieldName, String rawUrl) {
        if (!StringUtils.hasText(rawUrl)) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.UNSAFE_URL_REJECTED,
                    templateId,
                    fieldName,
                    "URL cannot be blank"
            );
        }
        String trimmed = rawUrl.trim();
        if (HEADER_INJECTION_PATTERN.matcher(trimmed).find()) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.UNSAFE_URL_REJECTED,
                    templateId,
                    fieldName,
                    "Control characters or CR/LF detected in URL field '" + fieldName + "'"
            );
        }

        // Relative application paths (/app/..., /candidate/..., etc.) are resolved to DEFAULT_BASE_ORIGIN
        if (trimmed.startsWith("/")) {
            if (trimmed.startsWith("//")) {
                throw new EmailRenderingException(
                        EmailRenderErrorCode.UNSAFE_URL_REJECTED,
                        templateId,
                        fieldName,
                        "Protocol-relative URLs ('//...') are prohibited in email links"
                );
            }
            return DEFAULT_BASE_ORIGIN + trimmed;
        }

        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException ex) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.UNSAFE_URL_REJECTED,
                    templateId,
                    fieldName,
                    "Malformed URI in field '" + fieldName + "'"
            );
        }

        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        if (!"https".equals(scheme) && !"http".equals(scheme)) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.UNSAFE_URL_REJECTED,
                    templateId,
                    fieldName,
                    "Disallowed URL scheme '" + scheme + "' in field '" + fieldName + "' (only https/http allowed)"
            );
        }

        String host = uri.getHost() != null ? uri.getHost().toLowerCase(Locale.ROOT) : "";
        if (host.isEmpty() || (!ALLOWED_URL_HOSTS.contains(host) && !host.endsWith(".hirrapp.com"))) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.UNSAFE_URL_REJECTED,
                    templateId,
                    fieldName,
                    "Untrusted external redirect host '" + host + "' in field '" + fieldName + "'"
            );
        }

        return uri.toASCIIString();
    }

    /**
     * Validates subject line against CR/LF header injection, redacts leaked tokens, and enforces max length.
     */
    public String sanitizeAndValidateSubject(String templateId, String rawSubject) {
        if (!StringUtils.hasText(rawSubject)) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.MISSING_REQUIRED_VARIABLE,
                    templateId,
                    "subject",
                    "Email subject/title is required"
            );
        }
        if (HEADER_INJECTION_PATTERN.matcher(rawSubject).find()) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.HEADER_INJECTION_DETECTED,
                    templateId,
                    "subject",
                    "CR/LF or control character detected in email subject line"
            );
        }
        if (UNRESOLVED_PLACEHOLDER_PATTERN.matcher(rawSubject).find()) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.INVALID_VARIABLE_VALUE,
                    templateId,
                    "subject",
                    "Unresolved template placeholder detected in email subject"
            );
        }
        String redacted = consentPolicyEvaluator.sanitizeSensitiveContent(rawSubject.trim());
        if (redacted.length() > MAX_SUBJECT_LENGTH) {
            return redacted.substring(0, MAX_SUBJECT_LENGTH - 3) + "...";
        }
        return redacted;
    }

    private void validateRequiredVariables(TemplateContractSpec spec, EmailRenderRequest request) {
        if (!StringUtils.hasText(request.getTitle())) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.MISSING_REQUIRED_VARIABLE,
                    spec.getTemplateId(),
                    "title",
                    "Required variable 'title' is missing for template '" + spec.getTemplateId() + "'"
            );
        }
        if (!StringUtils.hasText(request.getMessage())) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.MISSING_REQUIRED_VARIABLE,
                    spec.getTemplateId(),
                    "message",
                    "Required variable 'message' is missing for template '" + spec.getTemplateId() + "'"
            );
        }

        if (request.getVariables() != null) {
            for (Map.Entry<String, Object> entry : request.getVariables().entrySet()) {
                String key = entry.getKey();
                if (key != null && (key.toLowerCase(Locale.ROOT).endsWith("html")
                        || key.toLowerCase(Locale.ROOT).contains("rawcontent"))) {
                    throw new EmailRenderingException(
                            EmailRenderErrorCode.UNTRUSTED_MARKUP_REJECTED,
                            spec.getTemplateId(),
                            key,
                            "Raw HTML injection variable '" + key + "' is prohibited by the Module 18 Email Design System"
                    );
                }
            }
        }

        for (String reqVar : spec.getRequiredVariables()) {
            if ("title".equals(reqVar) || "message".equals(reqVar)) {
                continue;
            }
            Object val = request.getVariables() != null ? request.getVariables().get(reqVar) : null;
            String metaVal = request.getMetadataItems() != null ? request.getMetadataItems().get(reqVar) : null;
            if ((val == null || String.valueOf(val).isBlank()) && !StringUtils.hasText(metaVal)) {
                throw new EmailRenderingException(
                        EmailRenderErrorCode.MISSING_REQUIRED_VARIABLE,
                        spec.getTemplateId(),
                        reqVar,
                        "Required variable '" + reqVar + "' is missing for template '" + spec.getTemplateId() + "'"
                );
            }
        }
    }

    private String sanitizeTextValue(String templateId, String fieldName, String rawValue) {
        if (rawValue == null) {
            return "";
        }
        String trimmed = rawValue.trim();
        if (UNRESOLVED_PLACEHOLDER_PATTERN.matcher(trimmed).find()) {
            throw new EmailRenderingException(
                    EmailRenderErrorCode.INVALID_VARIABLE_VALUE,
                    templateId,
                    fieldName,
                    "Unresolved placeholder token '{{...}}' found in field '" + fieldName + "'"
            );
        }
        return consentPolicyEvaluator.sanitizeSensitiveContent(trimmed);
    }

    private Map<String, String> buildCleanMetadata(
            String templateId,
            EmailRenderRequest request,
            String resolvedLocale) {
        Map<String, String> clean = new LinkedHashMap<>();
        if (request.getMetadataItems() != null) {
            for (Map.Entry<String, String> entry : request.getMetadataItems().entrySet()) {
                if (StringUtils.hasText(entry.getKey()) && StringUtils.hasText(entry.getValue())) {
                    String k = sanitizeTextValue(templateId, entry.getKey(), entry.getKey());
                    String v = sanitizeTextValue(templateId, entry.getKey(), entry.getValue());
                    clean.put(k, v);
                }
            }
        }
        if (request.getVariables() != null) {
            for (Map.Entry<String, Object> entry : request.getVariables().entrySet()) {
                if (StringUtils.hasText(entry.getKey()) && entry.getValue() != null) {
                    String valStr = String.valueOf(entry.getValue()).trim();
                    if (!valStr.isEmpty()) {
                        String k = humanizeVariableKey(sanitizeTextValue(templateId, entry.getKey(), entry.getKey()));
                        String v = sanitizeTextValue(templateId, entry.getKey(), valStr);
                        clean.putIfAbsent(k, v);
                    }
                }
            }
        }
        if (request.getEventTimestamp() != null) {
            ZoneId zoneId = resolveZoneId(request.getTimeZone());
            Locale locale = Locale.forLanguageTag(resolvedLocale);
            DateTimeFormatter formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
                    .withLocale(locale)
                    .withZone(zoneId);
            String formattedTime = formatter.format(request.getEventTimestamp()) + " (" + zoneId.getId() + ")";
            LocalizedBundle bundle = localeBundles.get(resolvedLocale);
            clean.put(bundle.getTimestampLabel(), formattedTime);
        }
        return clean;
    }

    private ZoneId resolveZoneId(String requestedZone) {
        if (StringUtils.hasText(requestedZone)) {
            try {
                return ZoneId.of(requestedZone.trim());
            } catch (Exception ignored) {
                return ZoneId.of("UTC");
            }
        }
        return ZoneId.of("UTC");
    }

    private record LocaleResolution(String resolvedLocale, boolean fallbackApplied) {
    }

    private LocaleResolution resolveLocale(String rawLocale) {
        if (!StringUtils.hasText(rawLocale)) {
            return new LocaleResolution(DEFAULT_LOCALE, false);
        }
        String normalized = rawLocale.trim().replace('_', '-').toLowerCase(Locale.ROOT);
        if (SUPPORTED_LOCALES.contains(normalized)) {
            return new LocaleResolution(normalized, false);
        }
        int dashIdx = normalized.indexOf('-');
        if (dashIdx > 0) {
            String baseLang = normalized.substring(0, dashIdx);
            if (SUPPORTED_LOCALES.contains(baseLang)) {
                return new LocaleResolution(baseLang, !normalized.equals(baseLang));
            }
        }
        return new LocaleResolution(DEFAULT_LOCALE, true);
    }

    private String renderStatusBadgeHtml(String cleanLabel, String tone) {
        String bg = switch (tone) {
            case "SUCCESS" -> EmailDesignTokens.COLOR_SUCCESS_BG;
            case "WARNING" -> EmailDesignTokens.COLOR_WARNING_BG;
            case "DANGER" -> EmailDesignTokens.COLOR_DANGER_BG;
            default -> EmailDesignTokens.COLOR_INFO_BG;
        };
        String fg = switch (tone) {
            case "SUCCESS" -> EmailDesignTokens.COLOR_SUCCESS_TEXT;
            case "WARNING" -> EmailDesignTokens.COLOR_WARNING_TEXT;
            case "DANGER" -> EmailDesignTokens.COLOR_DANGER_TEXT;
            default -> EmailDesignTokens.COLOR_INFO_TEXT;
        };
        String border = switch (tone) {
            case "SUCCESS" -> EmailDesignTokens.COLOR_SUCCESS_BORDER;
            case "WARNING" -> EmailDesignTokens.COLOR_WARNING_BORDER;
            case "DANGER" -> EmailDesignTokens.COLOR_DANGER_BORDER;
            default -> EmailDesignTokens.COLOR_INFO_BORDER;
        };
        String symbol = resolveStatusSymbol(tone);
        return "<div style=\"margin-bottom:" + EmailDesignTokens.SPACE_MD + ";\">"
                + "<span style=\"display:inline-block; padding:4px 10px; font-size:12px; font-weight:600; "
                + "line-height:16px; color:" + fg + "; background-color:" + bg + "; "
                + "border:1px solid " + border + "; border-radius:" + EmailDesignTokens.BADGE_BORDER_RADIUS + ";\">"
                + escapeHtmlText(symbol + " " + cleanLabel)
                + "</span></div>";
    }

    private String resolveStatusSymbol(String tone) {
        return switch (tone) {
            case "SUCCESS" -> "[OK]";
            case "WARNING" -> "[ALERT]";
            case "DANGER" -> "[CRITICAL]";
            default -> "[INFO]";
        };
    }

    private String renderMetadataPanelHtml(String heading, Map<String, String> metadata, String textAlign) {
        StringBuilder sb = new StringBuilder();
        sb.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" ")
          .append("style=\"margin:20px 0; background-color:").append(EmailDesignTokens.COLOR_PANEL_BG)
          .append("; border:1px solid ").append(EmailDesignTokens.COLOR_BORDER_SUBTLE)
          .append("; border-radius:6px;\">")
          .append("<tr><td style=\"padding:16px;\">")
          .append("<p style=\"margin:0 0 10px 0; font-size:12px; font-weight:700; text-transform:uppercase; ")
          .append("letter-spacing:0.04em; color:").append(EmailDesignTokens.COLOR_MUTED_TEXT)
          .append("; text-align:").append(textAlign).append(";\">")
          .append(escapeHtmlText(heading))
          .append("</p>")
          .append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\">");

        for (Map.Entry<String, String> entry : metadata.entrySet()) {
            sb.append("<tr>")
              .append("<td style=\"padding:4px 8px 4px 0; font-size:").append(EmailDesignTokens.FONT_SIZE_META)
              .append("; line-height:").append(EmailDesignTokens.LINE_HEIGHT_META)
              .append("; color:").append(EmailDesignTokens.COLOR_MUTED_TEXT)
              .append("; font-weight:600; width:38%; vertical-align:top; text-align:").append(textAlign).append(";\">")
              .append(escapeHtmlText(entry.getKey()))
              .append("</td>")
              .append("<td style=\"padding:4px 0; font-size:").append(EmailDesignTokens.FONT_SIZE_META)
              .append("; line-height:").append(EmailDesignTokens.LINE_HEIGHT_META)
              .append("; color:").append(EmailDesignTokens.COLOR_HEADER_TEXT)
              .append("; font-weight:500; vertical-align:top; text-align:").append(textAlign).append(";\">")
              .append(escapeHtmlText(entry.getValue()))
              .append("</td>")
              .append("</tr>");
        }

        sb.append("</table></td></tr></table>");
        return sb.toString();
    }

    private String renderPrimaryButtonHtml(String label, String safeUrl, String fallbackPrefix, String textAlign) {
        String escapedUrlAttr = escapeHtmlAttribute(safeUrl);
        String escapedUrlText = escapeHtmlText(safeUrl);
        String escapedLabel = escapeHtmlText(label);

        return "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin:24px 0 16px 0;\">"
                + "<tr><td align=\"" + textAlign + "\" bgcolor=\"" + EmailDesignTokens.COLOR_PRIMARY_CTA_BG + "\" "
                + "style=\"border-radius:" + EmailDesignTokens.BUTTON_BORDER_RADIUS + "; background-color:" + EmailDesignTokens.COLOR_PRIMARY_CTA_BG + ";\">"
                + "<a href=\"" + escapedUrlAttr + "\" target=\"_blank\" rel=\"noopener noreferrer\" "
                + "style=\"display:inline-block; padding:12px 24px; font-family:" + EmailDesignTokens.FONT_FAMILY_SANS + "; "
                + "font-size:15px; font-weight:600; line-height:20px; color:" + EmailDesignTokens.COLOR_PRIMARY_CTA_TEXT + "; "
                + "text-decoration:none; border-radius:" + EmailDesignTokens.BUTTON_BORDER_RADIUS + ";\">"
                + escapedLabel
                + "</a></td></tr></table>"
                + "<p style=\"margin:0 0 16px 0; font-size:12px; line-height:18px; color:" + EmailDesignTokens.COLOR_MUTED_TEXT + "; text-align:" + textAlign + ";\">"
                + escapeHtmlText(fallbackPrefix) + " "
                + "<a href=\"" + escapedUrlAttr + "\" style=\"color:" + EmailDesignTokens.COLOR_LINK_TEXT + "; text-decoration:underline; word-break:break-all;\">"
                + escapedUrlText + "</a></p>";
    }

    private String renderSecondaryLinkHtml(String label, String safeUrl, String textAlign) {
        return "<p style=\"margin:12px 0; font-size:14px; line-height:20px; text-align:" + textAlign + ";\">"
                + "<a href=\"" + escapeHtmlAttribute(safeUrl) + "\" target=\"_blank\" rel=\"noopener noreferrer\" "
                + "style=\"color:" + EmailDesignTokens.COLOR_LINK_TEXT + "; font-weight:600; text-decoration:underline;\">"
                + escapeHtmlText(label)
                + "</a></p>";
    }

    private String renderSecurityCalloutHtml(String title, String message, String textAlign) {
        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" "
                + "style=\"margin:20px 0; background-color:" + EmailDesignTokens.COLOR_WARNING_BG + "; "
                + "border:1px solid " + EmailDesignTokens.COLOR_WARNING_BORDER + "; border-radius:6px;\">"
                + "<tr><td style=\"padding:14px 16px; text-align:" + textAlign + ";\">"
                + "<p style=\"margin:0 0 4px 0; font-size:13px; font-weight:700; color:" + EmailDesignTokens.COLOR_WARNING_TEXT + ";\">"
                + escapeHtmlText("[SECURITY] " + title)
                + "</p>"
                + "<p style=\"margin:0; font-size:13px; line-height:19px; color:" + EmailDesignTokens.COLOR_WARNING_TEXT + ";\">"
                + escapeHtmlText(message)
                + "</p></td></tr></table>";
    }

    private String assembleFullHtmlDocument(
            String lang,
            String dir,
            String textAlign,
            String documentTitle,
            String preheader,
            String greetingLine,
            String heading,
            String statusBadgeHtml,
            String mainMessage,
            String metadataHtml,
            String ctaHtml,
            String secondaryLinkHtml,
            String securityCalloutHtml,
            LocalizedBundle bundle,
            boolean includesUnsubscribe,
            String referenceCode) {

        StringBuilder html = new StringBuilder(2048);
        html.append("<!DOCTYPE html>")
            .append("<html lang=\"").append(escapeHtmlAttribute(lang)).append("\" dir=\"").append(escapeHtmlAttribute(dir)).append("\">")
            .append("<head>")
            .append("<meta http-equiv=\"Content-Type\" content=\"text/html; charset=UTF-8\">")
            .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">")
            .append("<meta name=\"x-apple-disable-message-reformatting\">")
            .append("<meta name=\"color-scheme\" content=\"light\">")
            .append("<meta name=\"supported-color-schemes\" content=\"light\">")
            .append("<title>").append(escapeHtmlText(documentTitle)).append("</title>")
            .append("</head>")
            .append("<body style=\"margin:0; padding:0; width:100%; background-color:").append(EmailDesignTokens.COLOR_CANVAS_BG)
            .append("; font-family:").append(EmailDesignTokens.FONT_FAMILY_SANS)
            .append("; color:").append(EmailDesignTokens.COLOR_BODY_TEXT)
            .append("; -webkit-font-smoothing:antialiased;\">");

        // Hidden Preheader Block
        html.append("<div style=\"display:none; max-height:0; max-width:0; opacity:0; overflow:hidden; mso-hide:all; font-size:1px; line-height:1px; color:")
            .append(EmailDesignTokens.COLOR_CANVAS_BG).append(";\">")
            .append(escapeHtmlText(preheader))
            .append("&#847; &zwnj; &nbsp; ")
            .append("</div>");

        // Outer Full-Width Wrapper Table
        html.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" ")
            .append("bgcolor=\"").append(EmailDesignTokens.COLOR_CANVAS_BG).append("\" ")
            .append("style=\"background-color:").append(EmailDesignTokens.COLOR_CANVAS_BG).append("; padding:24px 12px;\">")
            .append("<tr><td align=\"center\">");

        // 600px Max-Width Content Card Table
        html.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" ")
            .append("style=\"max-width:").append(EmailDesignTokens.MAX_CONTAINER_WIDTH_PX).append("px; width:100%; ")
            .append("background-color:").append(EmailDesignTokens.COLOR_SURFACE_BG).append("; ")
            .append("border:1px solid ").append(EmailDesignTokens.COLOR_BORDER_SUBTLE).append("; ")
            .append("border-radius:").append(EmailDesignTokens.CONTAINER_BORDER_RADIUS).append(";\">");

        // Brand Header Row (Accessible text mark that works when images are blocked)
        html.append("<tr><td style=\"padding:20px 28px; border-bottom:1px solid ").append(EmailDesignTokens.COLOR_BORDER_SUBTLE)
            .append("; text-align:").append(textAlign).append(";\">")
            .append("<span style=\"font-size:16px; font-weight:800; letter-spacing:-0.02em; color:")
            .append(EmailDesignTokens.COLOR_HEADER_TEXT).append(";\">HirrApp</span>")
            .append("</td></tr>");

        // Main Body Row
        html.append("<tr><td style=\"padding:28px; text-align:").append(textAlign).append(";\">")
            .append(statusBadgeHtml)
            .append("<h1 style=\"margin:0 0 16px 0; font-size:").append(EmailDesignTokens.FONT_SIZE_TITLE)
            .append("; line-height:").append(EmailDesignTokens.LINE_HEIGHT_TITLE)
            .append("; font-weight:700; color:").append(EmailDesignTokens.COLOR_HEADER_TEXT).append(";\">")
            .append(escapeHtmlText(heading))
            .append("</h1>")
            .append("<p style=\"margin:0 0 12px 0; font-size:").append(EmailDesignTokens.FONT_SIZE_BODY)
            .append("; line-height:").append(EmailDesignTokens.LINE_HEIGHT_BODY)
            .append("; color:").append(EmailDesignTokens.COLOR_BODY_TEXT).append(";\">")
            .append(escapeHtmlText(greetingLine))
            .append("</p>")
            .append("<p style=\"margin:0 0 16px 0; font-size:").append(EmailDesignTokens.FONT_SIZE_BODY)
            .append("; line-height:").append(EmailDesignTokens.LINE_HEIGHT_BODY)
            .append("; color:").append(EmailDesignTokens.COLOR_BODY_TEXT).append(";\">")
            .append(escapeHtmlText(mainMessage))
            .append("</p>")
            .append(metadataHtml)
            .append(ctaHtml)
            .append(secondaryLinkHtml)
            .append(securityCalloutHtml);

        // Divider + Purpose-Aware Footer
        html.append("<hr style=\"border:none; border-top:1px solid ").append(EmailDesignTokens.COLOR_BORDER_SUBTLE)
            .append("; margin:24px 0 16px 0;\">");

        String footerNotice = includesUnsubscribe
                ? bundle.getTransactionalFooterNotice()
                : bundle.getEssentialSecurityFooterNotice();
        html.append("<p style=\"margin:0 0 8px 0; font-size:").append(EmailDesignTokens.FONT_SIZE_FOOTER)
            .append("; line-height:").append(EmailDesignTokens.LINE_HEIGHT_FOOTER)
            .append("; color:").append(EmailDesignTokens.COLOR_MUTED_TEXT).append(";\">")
            .append(escapeHtmlText(footerNotice))
            .append("</p>");

        if (includesUnsubscribe) {
            String prefsUrl = DEFAULT_BASE_ORIGIN + "/app/settings/notifications";
            html.append("<p style=\"margin:0 0 8px 0; font-size:").append(EmailDesignTokens.FONT_SIZE_FOOTER)
                .append("; line-height:").append(EmailDesignTokens.LINE_HEIGHT_FOOTER)
                .append("; color:").append(EmailDesignTokens.COLOR_MUTED_TEXT).append(";\">")
                .append("<a href=\"").append(escapeHtmlAttribute(prefsUrl)).append("\" style=\"color:")
                .append(EmailDesignTokens.COLOR_LINK_TEXT).append("; text-decoration:underline;\">")
                .append(escapeHtmlText(bundle.getManagePreferencesLabel()))
                .append("</a>")
                .append(" &middot; ")
                .append("<a href=\"").append(escapeHtmlAttribute(prefsUrl + "?unsubscribe=true")).append("\" style=\"color:")
                .append(EmailDesignTokens.COLOR_LINK_TEXT).append("; text-decoration:underline;\">")
                .append(escapeHtmlText(bundle.getUnsubscribeLabel()))
                .append("</a></p>");
        }

        if (StringUtils.hasText(referenceCode)) {
            html.append("<p style=\"margin:8px 0 0 0; font-family:").append(EmailDesignTokens.FONT_FAMILY_MONO)
                .append("; font-size:11px; color:").append(EmailDesignTokens.COLOR_MUTED_TEXT).append(";\">")
                .append(escapeHtmlText(bundle.getReferenceLabel() + ": " + referenceCode))
                .append("</p>");
        }

        html.append("</td></tr></table>");
        html.append("</td></tr></table>");
        html.append("</body></html>");
        return html.toString();
    }

    private String assemblePlainTextDocument(
            LocalizedBundle bundle,
            String recipient,
            String heading,
            String statusBadgeText,
            String mainMessage,
            Map<String, String> metadata,
            String primaryCtaLabel,
            String primaryCtaUrl,
            String secondaryLinkLabel,
            String secondaryLinkUrl,
            String securityCallout,
            boolean includesUnsubscribe,
            String referenceCode) {

        StringBuilder text = new StringBuilder(1024);
        text.append("HIRRAPP\n");
        text.append("============================================================\n");
        if (StringUtils.hasText(statusBadgeText)) {
            text.append(statusBadgeText).append("\n");
        }
        text.append(heading).append("\n");
        text.append("------------------------------------------------------------\n\n");
        text.append(bundle.getGreetingPrefix()).append(" ").append(recipient).append(",\n\n");
        text.append(mainMessage).append("\n\n");

        if (!metadata.isEmpty()) {
            text.append(bundle.getDetailsHeading().toUpperCase(Locale.ROOT)).append(":\n");
            for (Map.Entry<String, String> entry : metadata.entrySet()) {
                text.append("  * ").append(entry.getKey()).append(": ").append(entry.getValue()).append("\n");
            }
            text.append("\n");
        }

        if (StringUtils.hasText(primaryCtaUrl)) {
            text.append(primaryCtaLabel).append(": ").append(primaryCtaUrl).append("\n\n");
        }

        if (StringUtils.hasText(secondaryLinkUrl)) {
            text.append(secondaryLinkLabel).append(": ").append(secondaryLinkUrl).append("\n\n");
        }

        if (StringUtils.hasText(securityCallout)) {
            text.append("[SECURITY] ").append(bundle.getSecurityCalloutTitle()).append(":\n");
            text.append(securityCallout).append("\n\n");
        }

        text.append("------------------------------------------------------------\n");
        if (includesUnsubscribe) {
            text.append(bundle.getTransactionalFooterNotice()).append("\n");
            text.append(bundle.getManagePreferencesLabel()).append(": ")
                .append(DEFAULT_BASE_ORIGIN).append("/app/settings/notifications\n");
        } else {
            text.append(bundle.getEssentialSecurityFooterNotice()).append("\n");
        }
        if (StringUtils.hasText(referenceCode)) {
            text.append(bundle.getReferenceLabel()).append(": ").append(referenceCode).append("\n");
        }
        return text.toString();
    }

    private Map<String, TemplateContractSpec> buildTemplateRegistry() {
        Map<String, TemplateContractSpec> map = new LinkedHashMap<>();

        map.put(TPL_SECURITY_ALERT, TemplateContractSpec.builder()
                .templateId(TPL_SECURITY_ALERT)
                .version(DEFAULT_VERSION)
                .family("AUTHENTICATION_AND_SECURITY")
                .defaultPurpose(CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE)
                .requiredVariables(List.of("title", "message"))
                .optionalVariables(List.of("recipientName", "securityCallout", "primaryCtaUrl", "referenceCode", "eventTimestamp"))
                .defaultStatusTone("DANGER")
                .description("Essential account security, verification action required, SLA breach, and suspension notifications")
                .build());

        map.put(TPL_VERIFICATION_WORKFLOW, TemplateContractSpec.builder()
                .templateId(TPL_VERIFICATION_WORKFLOW)
                .version(DEFAULT_VERSION)
                .family("COMPANY_VERIFICATION")
                .defaultPurpose(CommunicationPurpose.VERIFICATION_WORKFLOW)
                .requiredVariables(List.of("title", "message"))
                .optionalVariables(List.of("recipientName", "companyName", "stageName", "caseStatus", "primaryCtaUrl", "referenceCode"))
                .defaultStatusTone("INFO")
                .description("Company verification workflow stages, reviewer assignments, correction requests, and approval updates")
                .build());

        map.put(TPL_APPLICATION_UPDATE, TemplateContractSpec.builder()
                .templateId(TPL_APPLICATION_UPDATE)
                .version(DEFAULT_VERSION)
                .family("RECRUITMENT_APPLICATION")
                .defaultPurpose(CommunicationPurpose.RECRUITMENT_TRANSACTIONAL)
                .requiredVariables(List.of("title", "message"))
                .optionalVariables(List.of("recipientName", "jobTitle", "companyName", "applicationStatus", "primaryCtaUrl", "referenceCode"))
                .defaultStatusTone("INFO")
                .description("Candidate application submission and recruitment pipeline status transition notifications")
                .build());

        map.put(TPL_INTERVIEW_SCHEDULE, TemplateContractSpec.builder()
                .templateId(TPL_INTERVIEW_SCHEDULE)
                .version(DEFAULT_VERSION)
                .family("INTERVIEW_WORKFLOW")
                .defaultPurpose(CommunicationPurpose.RECRUITMENT_TRANSACTIONAL)
                .requiredVariables(List.of("title", "message"))
                .optionalVariables(List.of("recipientName", "jobTitle", "interviewFormat", "scheduledTime", "primaryCtaUrl", "referenceCode"))
                .defaultStatusTone("SUCCESS")
                .description("Interview scheduling, rescheduling, cancellation, and completion notifications")
                .build());

        map.put(TPL_CALENDAR_REMINDER, TemplateContractSpec.builder()
                .templateId(TPL_CALENDAR_REMINDER)
                .version(DEFAULT_VERSION)
                .family("CALENDAR_AND_REMINDER")
                .defaultPurpose(CommunicationPurpose.SCHEDULE_AND_REMINDER)
                .requiredVariables(List.of("title", "message"))
                .optionalVariables(List.of("recipientName", "eventTitle", "eventTime", "organizerName", "primaryCtaUrl", "referenceCode"))
                .defaultStatusTone("WARNING")
                .description("Calendar event invitations, updates, SLA warnings, and upcoming interview reminders")
                .build());

        map.put(TPL_COMPANY_INVITATION, TemplateContractSpec.builder()
                .templateId(TPL_COMPANY_INVITATION)
                .version(DEFAULT_VERSION)
                .family("TEAM_INVITATION")
                .defaultPurpose(CommunicationPurpose.RECRUITMENT_TRANSACTIONAL)
                .requiredVariables(List.of("title", "message"))
                .optionalVariables(List.of("recipientName", "companyName", "invitedRole", "inviterName", "primaryCtaUrl", "referenceCode"))
                .defaultStatusTone("INFO")
                .description("Company workspace invitations, role activations, and invitation lifecycle updates")
                .build());

        map.put(TPL_GENERAL_NOTICE, TemplateContractSpec.builder()
                .templateId(TPL_GENERAL_NOTICE)
                .version(DEFAULT_VERSION)
                .family("GENERAL_NOTIFICATION")
                .defaultPurpose(CommunicationPurpose.OPTIONAL_GENERAL_AND_SOCIAL)
                .requiredVariables(List.of("title", "message"))
                .optionalVariables(List.of("recipientName", "primaryCtaUrl", "secondaryLinkUrl", "referenceCode"))
                .defaultStatusTone("INFO")
                .description("General platform updates and network follower notifications")
                .build());

        return map;
    }

    private Map<String, LocalizedBundle> buildLocaleBundles() {
        Map<String, LocalizedBundle> bundles = new LinkedHashMap<>();

        bundles.put("en", LocalizedBundle.builder()
                .localeCode("en")
                .greetingPrefix("Hello")
                .defaultRecipient("HirrApp Member")
                .detailsHeading("Summary Details")
                .actionFallbackPrefix("If the button above does not open, copy and paste this link into your browser:")
                .referenceLabel("Reference")
                .timestampLabel("Timestamp")
                .essentialSecurityFooterNotice("This is an essential security and compliance notice regarding your HirrApp account and cannot be unsubscribed from.")
                .transactionalFooterNotice("You received this notification from HirrApp based on your account activity and notification settings.")
                .managePreferencesLabel("Manage notification preferences")
                .unsubscribeLabel("Unsubscribe from optional emails")
                .securityCalloutTitle("Important Security Notice")
                .statusActivePrefix("Status")
                .build());

        bundles.put("es", LocalizedBundle.builder()
                .localeCode("es")
                .greetingPrefix("Hola")
                .defaultRecipient("Miembro de HirrApp")
                .detailsHeading("Detalles del resumen")
                .actionFallbackPrefix("Si el boton no funciona, copie y pegue este enlace en su navegador:")
                .referenceLabel("Referencia")
                .timestampLabel("Fecha y hora")
                .essentialSecurityFooterNotice("Este es un aviso obligatorio de seguridad y cumplimiento sobre su cuenta de HirrApp.")
                .transactionalFooterNotice("Recibio esta notificacion de HirrApp segun la actividad de su cuenta y sus preferencias.")
                .managePreferencesLabel("Administrar preferencias de notificaciones")
                .unsubscribeLabel("Cancelar suscripcion a correos opcionales")
                .securityCalloutTitle("Aviso importante de seguridad")
                .statusActivePrefix("Estado")
                .build());

        bundles.put("fr", LocalizedBundle.builder()
                .localeCode("fr")
                .greetingPrefix("Bonjour")
                .defaultRecipient("Membre HirrApp")
                .detailsHeading("Details du recapitulatif")
                .actionFallbackPrefix("Si le bouton ne fonctionne pas, copiez et collez ce lien dans votre navigateur :")
                .referenceLabel("Reference")
                .timestampLabel("Horodatage")
                .essentialSecurityFooterNotice("Ceci est un avis essentiel de securite et de conformite concernant votre compte HirrApp.")
                .transactionalFooterNotice("Vous avez recu cette notification HirrApp en fonction de l'activite de votre compte.")
                .managePreferencesLabel("Gerer les preferences de notification")
                .unsubscribeLabel("Se desabonner des e-mails optionnels")
                .securityCalloutTitle("Avis de securite important")
                .statusActivePrefix("Statut")
                .build());

        bundles.put("de", LocalizedBundle.builder()
                .localeCode("de")
                .greetingPrefix("Hallo")
                .defaultRecipient("HirrApp-Mitglied")
                .detailsHeading("Zusammenfassung")
                .actionFallbackPrefix("Falls die Schaltflache nicht funktioniert, kopieren Sie diesen Link in Ihren Browser:")
                .referenceLabel("Referenz")
                .timestampLabel("Zeitstempel")
                .essentialSecurityFooterNotice("Dies ist eine wichtige Sicherheits- und Compliance-Mitteilung zu Ihrem HirrApp-Konto.")
                .transactionalFooterNotice("Sie erhalten diese Benachrichtigung von HirrApp basierend auf Ihrer Kontoaktivitat.")
                .managePreferencesLabel("Benachrichtigungseinstellungen verwalten")
                .unsubscribeLabel("Optionale E-Mails abbestellen")
                .securityCalloutTitle("Wichtiger Sicherheitshinweis")
                .statusActivePrefix("Status")
                .build());

        bundles.put("hi", LocalizedBundle.builder()
                .localeCode("hi")
                .greetingPrefix("Namaste")
                .defaultRecipient("HirrApp Sadasya")
                .detailsHeading("Vivaran")
                .actionFallbackPrefix("Yadi upar diya gaya button kaam nahi karta hai, to is link ko apne browser mein copy karein:")
                .referenceLabel("Sandarbh")
                .timestampLabel("Samay")
                .essentialSecurityFooterNotice("Yah aapke HirrApp khaate se sambandhit ek aavashyak suraksha aur anupalan suchna hai.")
                .transactionalFooterNotice("Aapko yah suchna aapke HirrApp khaate ki gatividhi ke aadhar par prapt hui hai.")
                .managePreferencesLabel("Suchna prathmiktaayein prabandhit karein")
                .unsubscribeLabel("Vaikalpik email se unsubscribe karein")
                .securityCalloutTitle("Mahatvapurna Suraksha Suchna")
                .statusActivePrefix("Sthiti")
                .build());

        bundles.put("ar", LocalizedBundle.builder()
                .localeCode("ar")
                .greetingPrefix("مرحباً")
                .defaultRecipient("عضو HirrApp")
                .detailsHeading("تفاصيل الملخص")
                .actionFallbackPrefix("إذا لم يعمل الزر أعلاه، يرجى نسخ هذا الرابط ولصقه في المتصفح:")
                .referenceLabel("المرجع")
                .timestampLabel("الوقت")
                .essentialSecurityFooterNotice("هذا إشعار أمني وإلزامي يتعلق بحسابك في HirrApp ولا يمكن إلغاء الاشتراك فيه.")
                .transactionalFooterNotice("لقدلقيت هذا الإشعار من HirrApp بناءً على نشاط حسابك وإعدادات الإشعارات.")
                .managePreferencesLabel("إدارة تفضيلات الإشعارات")
                .unsubscribeLabel("إلغاء الاشتراك في الرسائل الاختيارية")
                .securityCalloutTitle("إشعار أمني هام")
                .statusActivePrefix("الحالة")
                .build());

        return bundles;
    }

    private String resolveToneForType(NotificationType type) {
        if (type == null) {
            return "INFO";
        }
        return switch (type) {
            case COMPANY_APPROVED,
                 VERIFICATION_COMPLETED,
                 VERIFICATION_STAGE_APPROVED,
                 INTERVIEW_COMPLETED,
                 INVITATION_ACCEPTED,
                 CALENDAR_INVITATION_ACCEPTED,
                 EMAIL_VERIFICATION_COMPLETED,
                 AUTH_REGISTRATION_CONFIRMED,
                 AUTH_PASSWORD_RESET_COMPLETED,
                 ADMIN_ACCOUNT_REACTIVATED,
                 ROLE_ACTIVATED -> "SUCCESS";
            case COMPANY_SUSPENDED,
                 ADMIN_ACCOUNT_SUSPENDED,
                 COMPANY_VERIFICATION_REJECTED,
                 VERIFICATION_STAGE_REJECTED,
                 VERIFICATION_SLA_BREACHED,
                 INTERVIEW_CANCELLED,
                 INTERVIEW_NO_SHOW,
                 CALENDAR_EVENT_CANCELLED,
                 INVITATION_REVOKED -> "DANGER";
            case VERIFICATION_ACTION_REQUIRED,
                 AUTH_EMAIL_VERIFICATION_REQUESTED,
                 AUTH_PASSWORD_RESET_REQUESTED,
                 AUTH_SECURITY_ACCOUNT_CHANGED,
                 VERIFICATION_SLA_WARNING,
                 VERIFICATION_ESCALATED,
                 CORRECTION_REQUEST_CREATED,
                 ADDITIONAL_CORRECTION_REQUIRED,
                 CLARIFICATION_REQUESTED,
                 INTERVIEW_REMINDER,
                 CALENDAR_EVENT_REMINDER -> "WARNING";
            default -> "INFO";
        };
    }

    private String defaultTitleForType(NotificationType type) {
        if (type == null) {
            return "HirrApp Notification";
        }
        return "HirrApp: " + humanizeVariableKey(type.name());
    }

    private String humanizeVariableKey(String key) {
        if (!StringUtils.hasText(key)) {
            return "";
        }
        String spaced = key.replace('_', ' ')
                .replaceAll("([a-z])([A-Z])", "$1 $2")
                .toLowerCase(Locale.ROOT);
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private String truncateClean(String input, int maxLen) {
        if (input == null) {
            return "";
        }
        String singleLine = input.replaceAll("\\s+", " ").trim();
        if (singleLine.length() <= maxLen) {
            return singleLine;
        }
        return singleLine.substring(0, maxLen - 3) + "...";
    }

    private String cleanSubjectForTitle(String subject) {
        return subject != null ? subject : "HirrApp Notification";
    }

    private String computeSha256(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
