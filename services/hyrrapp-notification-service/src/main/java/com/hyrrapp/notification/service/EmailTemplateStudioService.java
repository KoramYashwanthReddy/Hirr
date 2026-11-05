package com.hyrrapp.notification.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.config.NotificationEmailProperties;
import com.hyrrapp.notification.dto.EmailStudioDraftRequest;
import com.hyrrapp.notification.dto.EmailStudioPublishRequest;
import com.hyrrapp.notification.dto.EmailStudioTestSendRequest;
import com.hyrrapp.notification.email.EmailRenderErrorCode;
import com.hyrrapp.notification.email.EmailRenderRequest;
import com.hyrrapp.notification.email.EmailRenderResult;
import com.hyrrapp.notification.email.EmailRenderingException;
import com.hyrrapp.notification.email.EmailTemplateRenderingEngine;
import com.hyrrapp.notification.email.EmailTemplateRenderingEngine.TemplateContractSpec;
import com.hyrrapp.notification.entity.EmailStudioAuditEvent;
import com.hyrrapp.notification.entity.EmailStudioTemplate;
import com.hyrrapp.notification.entity.EmailStudioTemplateVersion;
import com.hyrrapp.notification.entity.EmailTemplateStudioStatus;
import com.hyrrapp.notification.repository.EmailStudioAuditEventRepository;
import com.hyrrapp.notification.repository.EmailStudioTemplateRepository;
import com.hyrrapp.notification.repository.EmailStudioTemplateVersionRepository;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import jakarta.annotation.PostConstruct;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Module 19: Super Admin Email Template Studio, Validation, Safe Preview,
 * Controlled Test Sending, Immutable Publishing & Auditable Rollback Service.
 *
 * Reuses Module 18's EmailTemplateRenderingEngine as the single authoritative
 * rendering, localization, accessibility, and security foundation.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailTemplateStudioService {

    private static final Pattern DANGEROUS_MARKUP_PATTERN = Pattern.compile(
            "(?i)(<\\s*script\\b|<\\s*iframe\\b|<\\s*object\\b|<\\s*embed\\b|<\\s*form\\b|on[a-z]+\\s*=|javascript\\s*:|vbscript\\s*:|data\\s*:\\s*text/html|expression\\s*\\()"
    );
    private static final Pattern UNRESOLVED_PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{[^}]+}}");

    private final EmailStudioTemplateRepository templateRepository;
    private final EmailStudioTemplateVersionRepository versionRepository;
    private final EmailStudioAuditEventRepository auditRepository;
    private final EmailTemplateRenderingEngine renderingEngine;
    private final NotificationConsentPolicyEvaluator consentEvaluator;
    private final NotificationEmailProperties emailProperties;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final ObjectMapper objectMapper;

    // In-memory idempotency and rate-limit tracking for test sends
    private final Map<String, Map<String, Object>> testSendIdempotencyCache = new ConcurrentHashMap<>();
    private final Map<String, List<Long>> actorTestSendTimestamps = new ConcurrentHashMap<>();

    @PostConstruct
    @Transactional
    public void initBaselineTemplates() {
        ensureBaselineTemplatesSeeded();
    }

    @Transactional
    public void ensureBaselineTemplatesSeeded() {
        Map<String, TemplateContractSpec> registry = renderingEngine.getTemplateRegistry();
        for (TemplateContractSpec spec : registry.values()) {
            seedTemplateVariantIfAbsent(spec, "en");
        }
        // Also seed an Arabic RTL variant for verification workflow to demonstrate multi-locale studio support
        TemplateContractSpec verSpec = registry.get(EmailTemplateRenderingEngine.TPL_VERIFICATION_WORKFLOW);
        if (verSpec != null) {
            seedTemplateVariantIfAbsent(verSpec, "ar");
        }
    }

    private void seedTemplateVariantIfAbsent(TemplateContractSpec spec, String locale) {
        if (templateRepository.findByTemplateKeyAndLocale(spec.getTemplateId(), locale).isPresent()) {
            return;
        }
        Map<String, String> defaults = buildDefaultTemplateCopy(spec.getTemplateId(), locale);
        String reqCsv = String.join(",", spec.getRequiredVariables());
        String optCsv = String.join(",", spec.getOptionalVariables());

        EmailRenderRequest renderReq = EmailRenderRequest.builder()
                .templateId(spec.getTemplateId())
                .templateVersion(spec.getVersion())
                .locale(locale)
                .communicationPurpose(spec.getDefaultPurpose())
                .recipientName(defaults.get("recipientName"))
                .subject(defaults.get("subject"))
                .title(defaults.get("title"))
                .preheader(defaults.get("preheader"))
                .message(defaults.get("message"))
                .statusBadgeLabel(defaults.get("badgeLabel"))
                .statusBadgeTone(spec.getDefaultStatusTone())
                .primaryCtaLabel(defaults.get("ctaLabel"))
                .primaryCtaUrl(defaults.get("ctaUrl"))
                .securityCallout(defaults.get("securityCallout"))
                .referenceCode("REF-BASELINE-V1")
                .build();

        EmailRenderResult rendered = renderingEngine.render(renderReq);
        LocalDateTime now = LocalDateTime.now();

        EmailStudioTemplate savedTemplate = templateRepository.save(EmailStudioTemplate.builder()
                .templateKey(spec.getTemplateId())
                .locale(locale)
                .name(defaults.get("name"))
                .description(spec.getDescription())
                .family(spec.getFamily())
                .defaultPurpose(spec.getDefaultPurpose().name())
                .status(EmailTemplateStudioStatus.PUBLISHED)
                .activeVersionNumber(1)
                .latestVersionNumber(1)
                .draftVersionNumber(null)
                .subjectTemplate(defaults.get("subject"))
                .titleTemplate(defaults.get("title"))
                .preheaderTemplate(defaults.get("preheader"))
                .bodyMessageTemplate(defaults.get("message"))
                .statusBadgeLabel(defaults.get("badgeLabel"))
                .statusBadgeTone(spec.getDefaultStatusTone())
                .primaryCtaLabel(defaults.get("ctaLabel"))
                .primaryCtaUrl(defaults.get("ctaUrl"))
                .securityCallout(defaults.get("securityCallout"))
                .requiredVariablesCsv(reqCsv)
                .optionalVariablesCsv(optCsv)
                .createdBy("SYSTEM_MODULE_18_SEED")
                .updatedBy("SYSTEM_MODULE_18_SEED")
                .publishedBy("SYSTEM_MODULE_18_SEED")
                .publishedAt(now)
                .createdAt(now)
                .updatedAt(now)
                .build());

        versionRepository.save(EmailStudioTemplateVersion.builder()
                .templateId(savedTemplate.getId())
                .templateKey(savedTemplate.getTemplateKey())
                .locale(locale)
                .versionNumber(1)
                .status(EmailTemplateStudioStatus.PUBLISHED)
                .subjectTemplate(savedTemplate.getSubjectTemplate())
                .titleTemplate(savedTemplate.getTitleTemplate())
                .preheaderTemplate(savedTemplate.getPreheaderTemplate())
                .bodyMessageTemplate(savedTemplate.getBodyMessageTemplate())
                .statusBadgeLabel(savedTemplate.getStatusBadgeLabel())
                .statusBadgeTone(savedTemplate.getStatusBadgeTone())
                .primaryCtaLabel(savedTemplate.getPrimaryCtaLabel())
                .primaryCtaUrl(savedTemplate.getPrimaryCtaUrl())
                .securityCallout(savedTemplate.getSecurityCallout())
                .requiredVariablesCsv(reqCsv)
                .optionalVariablesCsv(optCsv)
                .renderedHtmlSnapshot(rendered.getHtmlBody())
                .renderedPlainTextSnapshot(rendered.getPlainTextBody())
                .contentSha256(rendered.getContentSha256())
                .validationPassed(true)
                .validationSummaryJson("{\"valid\":true,\"errors\":[],\"warnings\":[]}")
                .changeReason("Initial canonical Module 18 baseline publication")
                .actorId("SYSTEM_MODULE_18_SEED")
                .actorRole("SYSTEM")
                .correlationId("seed-m19-" + spec.getTemplateId() + "-" + locale)
                .createdAt(now)
                .publishedAt(now)
                .build());
    }

    @Transactional(readOnly = true)
    public PageResponse<Map<String, Object>> listTemplates(
            String search,
            String family,
            String locale,
            EmailTemplateStudioStatus status,
            int page,
            int size) {
        ensureBaselineTemplatesSeeded();
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);

        List<EmailStudioTemplate> all = templateRepository.findAllByOrderByTemplateKeyAscLocaleAsc();
        String q = search != null ? search.trim().toLowerCase(Locale.ROOT) : "";

        List<Map<String, Object>> filtered = all.stream()
                .filter(t -> q.isEmpty()
                        || t.getTemplateKey().toLowerCase(Locale.ROOT).contains(q)
                        || t.getName().toLowerCase(Locale.ROOT).contains(q)
                        || (t.getDescription() != null && t.getDescription().toLowerCase(Locale.ROOT).contains(q))
                        || t.getFamily().toLowerCase(Locale.ROOT).contains(q))
                .filter(t -> !StringUtils.hasText(family) || t.getFamily().equalsIgnoreCase(family.trim()))
                .filter(t -> !StringUtils.hasText(locale) || t.getLocale().equalsIgnoreCase(locale.trim()))
                .filter(t -> status == null || t.getStatus() == status)
                .map(this::toTemplateSummaryMap)
                .toList();

        int total = filtered.size();
        int fromIdx = Math.min(safePage * safeSize, total);
        int toIdx = Math.min(fromIdx + safeSize, total);
        List<Map<String, Object>> content = filtered.subList(fromIdx, toIdx);
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);

        return PageResponse.<Map<String, Object>>builder()
                .content(content)
                .page(safePage)
                .size(safeSize)
                .totalElements(total)
                .totalPages(totalPages)
                .last(safePage >= totalPages - 1)
                .build();
    }

    @Transactional(readOnly = true)
    public Optional<EmailStudioTemplateVersion> resolveActivePublishedVersion(String templateKey, String locale) {
        if (!StringUtils.hasText(templateKey)) {
            return Optional.empty();
        }
        ensureBaselineTemplatesSeeded();
        String normLocale = normalizeLocaleKey(locale);
        Optional<EmailStudioTemplate> templateOpt = templateRepository.findByTemplateKeyAndLocale(templateKey.trim(), normLocale);
        if (templateOpt.isEmpty() && normLocale.contains("-")) {
            String langOnly = normLocale.substring(0, normLocale.indexOf('-'));
            templateOpt = templateRepository.findByTemplateKeyAndLocale(templateKey.trim(), langOnly);
        }
        if (templateOpt.isEmpty() && !"en".equals(normLocale)) {
            templateOpt = templateRepository.findByTemplateKeyAndLocale(templateKey.trim(), "en");
        }
        if (templateOpt.isEmpty()) {
            return Optional.empty();
        }
        EmailStudioTemplate template = templateOpt.get();
        if (template.getActiveVersionNumber() == null) {
            return Optional.empty();
        }
        return versionRepository.findByTemplateIdAndVersionNumber(template.getId(), template.getActiveVersionNumber())
                .filter(v -> v.getStatus() == EmailTemplateStudioStatus.PUBLISHED && v.isValidationPassed());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getTemplateDetail(String templateKey, String locale) {
        ensureBaselineTemplatesSeeded();
        String normLocale = normalizeLocaleKey(locale);
        EmailStudioTemplate template = templateRepository.findByTemplateKeyAndLocale(templateKey, normLocale)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Email studio template not found for key '" + templateKey + "' and locale '" + normLocale + "'"));

        List<EmailStudioTemplateVersion> versions = versionRepository
                .findByTemplateIdOrderByVersionNumberDesc(template.getId());

        EmailStudioTemplateVersion activeVer = versions.stream()
                .filter(v -> Objects.equals(v.getVersionNumber(), template.getActiveVersionNumber()))
                .findFirst()
                .orElse(null);

        EmailStudioTemplateVersion draftVer = template.getDraftVersionNumber() != null
                ? versions.stream()
                    .filter(v -> Objects.equals(v.getVersionNumber(), template.getDraftVersionNumber()))
                    .findFirst()
                    .orElse(null)
                : null;

        Map<String, Object> detail = toTemplateSummaryMap(template);
        detail.put("activeVersion", activeVer != null ? toVersionMap(activeVer, template.getActiveVersionNumber()) : null);
        detail.put("draftVersion", draftVer != null ? toVersionMap(draftVer, template.getActiveVersionNumber()) : null);
        detail.put("sampleFixture", getSampleFixtureForTemplate(templateKey, normLocale));
        detail.put("testSendCapability", getTestSendCapabilityPosture());
        return detail;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getVersionHistory(String templateKey, String locale) {
        ensureBaselineTemplatesSeeded();
        String normLocale = normalizeLocaleKey(locale);
        EmailStudioTemplate template = templateRepository.findByTemplateKeyAndLocale(templateKey, normLocale)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Email studio template not found for key '" + templateKey + "' and locale '" + normLocale + "'"));

        return versionRepository.findByTemplateIdOrderByVersionNumberDesc(template.getId()).stream()
                .map(v -> toVersionMap(v, template.getActiveVersionNumber()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getVersionDetail(String templateKey, String locale, int versionNumber) {
        ensureBaselineTemplatesSeeded();
        String normLocale = normalizeLocaleKey(locale);
        EmailStudioTemplate template = templateRepository.findByTemplateKeyAndLocale(templateKey, normLocale)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Email studio template not found for key '" + templateKey + "' and locale '" + normLocale + "'"));

        EmailStudioTemplateVersion version = versionRepository
                .findByTemplateIdAndVersionNumber(template.getId(), versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Version v" + versionNumber + " not found for template '" + templateKey + "' [" + normLocale + "]"));

        return toVersionMap(version, template.getActiveVersionNumber());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> compareVersions(String templateKey, String locale, int baseVersion, int targetVersion) {
        ensureBaselineTemplatesSeeded();
        String normLocale = normalizeLocaleKey(locale);
        EmailStudioTemplate template = templateRepository.findByTemplateKeyAndLocale(templateKey, normLocale)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Email studio template not found for key '" + templateKey + "' and locale '" + normLocale + "'"));

        EmailStudioTemplateVersion vBase = versionRepository
                .findByTemplateIdAndVersionNumber(template.getId(), baseVersion)
                .orElseThrow(() -> new ResourceNotFoundException("Base version v" + baseVersion + " not found"));
        EmailStudioTemplateVersion vTarget = versionRepository
                .findByTemplateIdAndVersionNumber(template.getId(), targetVersion)
                .orElseThrow(() -> new ResourceNotFoundException("Target version v" + targetVersion + " not found"));

        List<Map<String, Object>> fieldDiffs = new ArrayList<>();
        addDiffIfChanged(fieldDiffs, "subjectTemplate", vBase.getSubjectTemplate(), vTarget.getSubjectTemplate());
        addDiffIfChanged(fieldDiffs, "titleTemplate", vBase.getTitleTemplate(), vTarget.getTitleTemplate());
        addDiffIfChanged(fieldDiffs, "preheaderTemplate", vBase.getPreheaderTemplate(), vTarget.getPreheaderTemplate());
        addDiffIfChanged(fieldDiffs, "bodyMessageTemplate", vBase.getBodyMessageTemplate(), vTarget.getBodyMessageTemplate());
        addDiffIfChanged(fieldDiffs, "statusBadgeLabel", vBase.getStatusBadgeLabel(), vTarget.getStatusBadgeLabel());
        addDiffIfChanged(fieldDiffs, "statusBadgeTone", vBase.getStatusBadgeTone(), vTarget.getStatusBadgeTone());
        addDiffIfChanged(fieldDiffs, "primaryCtaLabel", vBase.getPrimaryCtaLabel(), vTarget.getPrimaryCtaLabel());
        addDiffIfChanged(fieldDiffs, "primaryCtaUrl", vBase.getPrimaryCtaUrl(), vTarget.getPrimaryCtaUrl());
        addDiffIfChanged(fieldDiffs, "secondaryLinkLabel", vBase.getSecondaryLinkLabel(), vTarget.getSecondaryLinkLabel());
        addDiffIfChanged(fieldDiffs, "secondaryLinkUrl", vBase.getSecondaryLinkUrl(), vTarget.getSecondaryLinkUrl());
        addDiffIfChanged(fieldDiffs, "securityCallout", vBase.getSecurityCallout(), vTarget.getSecurityCallout());

        Map<String, Object> comparison = new LinkedHashMap<>();
        comparison.put("templateKey", templateKey);
        comparison.put("locale", normLocale);
        comparison.put("baseVersionNumber", baseVersion);
        comparison.put("targetVersionNumber", targetVersion);
        comparison.put("identicalContentHash", Objects.equals(vBase.getContentSha256(), vTarget.getContentSha256()));
        comparison.put("changedFieldCount", fieldDiffs.size());
        comparison.put("fieldDiffs", fieldDiffs);
        return comparison;
    }

    /**
     * Validates a candidate draft against Module 18's rendering, variable, localization, URL, and HTML security rules.
     */
    public Map<String, Object> validateDraft(String templateKey, String locale, EmailStudioDraftRequest request) {
        String normLocale = normalizeLocaleKey(StringUtils.hasText(locale) ? locale : (request != null ? request.getLocale() : "en"));
        List<Map<String, String>> errors = new ArrayList<>();
        List<Map<String, String>> warnings = new ArrayList<>();

        TemplateContractSpec spec = renderingEngine.getTemplateRegistry().get(templateKey);
        if (spec == null) {
            errors.add(validationIssue("UNKNOWN_TEMPLATE", "templateKey", "ERROR", "CONTRACT",
                    "Template key '" + templateKey + "' is not registered in the canonical Module 18 catalog"));
            return buildValidationResponse(templateKey, normLocale, false, errors, warnings, null);
        }

        if (!renderingEngine.getSupportedLocales().contains(normLocale)) {
            errors.add(validationIssue("UNSUPPORTED_LOCALE", "locale", "ERROR", "LOCALIZATION",
                    "Locale '" + normLocale + "' is not in supported studio locales " + renderingEngine.getSupportedLocales()));
        }

        if (request == null) {
            errors.add(validationIssue("MISSING_REQUEST", "request", "ERROR", "STRUCTURE", "Draft request body is required"));
            return buildValidationResponse(templateKey, normLocale, false, errors, warnings, null);
        }

        checkFieldSecurityAndPlaceholders("subjectTemplate", request.getSubjectTemplate(), true, 180, errors);
        checkFieldSecurityAndPlaceholders("titleTemplate", request.getTitleTemplate(), true, 300, errors);
        checkFieldSecurityAndPlaceholders("preheaderTemplate", request.getPreheaderTemplate(), false, 300, errors);
        checkFieldSecurityAndPlaceholders("bodyMessageTemplate", request.getBodyMessageTemplate(), true, 8000, errors);
        checkFieldSecurityAndPlaceholders("statusBadgeLabel", request.getStatusBadgeLabel(), false, 100, errors);
        checkFieldSecurityAndPlaceholders("primaryCtaLabel", request.getPrimaryCtaLabel(), false, 120, errors);
        checkFieldSecurityAndPlaceholders("secondaryLinkLabel", request.getSecondaryLinkLabel(), false, 120, errors);
        checkFieldSecurityAndPlaceholders("securityCallout", request.getSecurityCallout(), false, 1000, errors);

        if (StringUtils.hasText(request.getPrimaryCtaUrl())) {
            try {
                renderingEngine.validateAndSanitizeUrl(templateKey, "primaryCtaUrl", request.getPrimaryCtaUrl());
            } catch (EmailRenderingException ex) {
                errors.add(validationIssue(ex.getErrorCode().name(), "primaryCtaUrl", "ERROR", "SECURITY_URL", ex.getMessage()));
            }
            if (!StringUtils.hasText(request.getPrimaryCtaLabel())) {
                warnings.add(validationIssue("DEFAULT_CTA_LABEL_APPLIED", "primaryCtaLabel", "WARNING", "ACCESSIBILITY",
                        "Primary CTA URL is provided without an explicit label; default accessible label will be used"));
            }
        }

        if (StringUtils.hasText(request.getSecondaryLinkUrl())) {
            try {
                renderingEngine.validateAndSanitizeUrl(templateKey, "secondaryLinkUrl", request.getSecondaryLinkUrl());
            } catch (EmailRenderingException ex) {
                errors.add(validationIssue(ex.getErrorCode().name(), "secondaryLinkUrl", "ERROR", "SECURITY_URL", ex.getMessage()));
            }
        }

        // Validate sample variables if supplied
        if (request.getSampleVariables() != null) {
            for (Map.Entry<String, Object> entry : request.getSampleVariables().entrySet()) {
                String k = entry.getKey();
                if (k != null && (k.toLowerCase(Locale.ROOT).endsWith("html") || k.toLowerCase(Locale.ROOT).contains("rawcontent"))) {
                    errors.add(validationIssue(EmailRenderErrorCode.UNTRUSTED_MARKUP_REJECTED.name(), k, "ERROR", "SECURITY_XSS",
                            "Raw HTML variable '" + k + "' is prohibited"));
                }
                if (entry.getValue() != null && DANGEROUS_MARKUP_PATTERN.matcher(String.valueOf(entry.getValue())).find()) {
                    warnings.add(validationIssue("ESCAPED_UNTRUSTED_SAMPLE_VALUE", k, "WARNING", "SECURITY_XSS",
                            "Sample variable '" + k + "' contains markup/script characters which will be strictly HTML-escaped during rendering"));
                }
            }
        }

        EmailRenderResult rendered = null;
        if (errors.isEmpty()) {
            try {
                EmailRenderRequest renderReq = toRenderRequest(spec, normLocale, request);
                rendered = renderingEngine.render(renderReq);
            } catch (EmailRenderingException ex) {
                errors.add(validationIssue(
                        ex.getErrorCode().name(),
                        ex.getFieldName() != null ? ex.getFieldName() : "template",
                        "ERROR",
                        "RENDER_ENGINE",
                        ex.getMessage()
                ));
            }
        }

        return buildValidationResponse(templateKey, normLocale, errors.isEmpty(), errors, warnings, rendered);
    }

    /**
     * Saves a new immutable draft version without altering the currently active published version.
     */
    @Transactional
    public Map<String, Object> saveDraft(
            String templateKey,
            String locale,
            EmailStudioDraftRequest request,
            String actorId,
            String actorRole,
            String correlationId) {
        ensureBaselineTemplatesSeeded();
        String normLocale = normalizeLocaleKey(locale);

        TemplateContractSpec spec = renderingEngine.getTemplateRegistry().get(templateKey);
        if (spec == null) {
            throw new EmailRenderingException(EmailRenderErrorCode.UNKNOWN_TEMPLATE, templateKey, "templateKey",
                    "Unknown template key: " + templateKey);
        }
        if (!renderingEngine.getSupportedLocales().contains(normLocale)) {
            throw new EmailRenderingException(EmailRenderErrorCode.UNSUPPORTED_LOCALE, templateKey, "locale",
                    "Unsupported locale: " + normLocale);
        }

        EmailStudioTemplate template = templateRepository.findByTemplateKeyAndLocale(templateKey, normLocale)
                .orElseGet(() -> createNewLocalizedTemplateShell(spec, normLocale, request, actorId));

        if (request.getExpectedLockVersion() != null
                && !Objects.equals(request.getExpectedLockVersion(), template.getLockVersion())) {
            throw new IllegalStateException(
                    "Concurrency conflict on template '" + templateKey + "' [" + normLocale + "]: expected lockVersion "
                            + request.getExpectedLockVersion() + " but found " + template.getLockVersion());
        }

        Map<String, Object> validationResult = validateDraft(templateKey, normLocale, request);
        boolean isValid = Boolean.TRUE.equals(validationResult.get("valid"));
        EmailRenderResult rendered = (EmailRenderResult) validationResult.get("renderedPreview");

        int nextVersionNumber = template.getLatestVersionNumber() + 1;
        EmailTemplateStudioStatus draftStatus = isValid
                ? EmailTemplateStudioStatus.VALIDATED
                : EmailTemplateStudioStatus.VALIDATION_FAILED;

        String validationSummaryJson = serializeSafely(Map.of(
                "valid", isValid,
                "errors", validationResult.get("errors"),
                "warnings", validationResult.get("warnings")
        ));

        EmailStudioTemplateVersion savedVersion = versionRepository.save(EmailStudioTemplateVersion.builder()
                .templateId(template.getId())
                .templateKey(templateKey)
                .locale(normLocale)
                .versionNumber(nextVersionNumber)
                .status(draftStatus)
                .subjectTemplate(request.getSubjectTemplate().trim())
                .titleTemplate(request.getTitleTemplate().trim())
                .preheaderTemplate(request.getPreheaderTemplate())
                .bodyMessageTemplate(request.getBodyMessageTemplate().trim())
                .statusBadgeLabel(request.getStatusBadgeLabel())
                .statusBadgeTone(StringUtils.hasText(request.getStatusBadgeTone())
                        ? request.getStatusBadgeTone().trim().toUpperCase(Locale.ROOT)
                        : spec.getDefaultStatusTone())
                .primaryCtaLabel(request.getPrimaryCtaLabel())
                .primaryCtaUrl(request.getPrimaryCtaUrl())
                .secondaryLinkLabel(request.getSecondaryLinkLabel())
                .secondaryLinkUrl(request.getSecondaryLinkUrl())
                .securityCallout(request.getSecurityCallout())
                .requiredVariablesCsv(template.getRequiredVariablesCsv())
                .optionalVariablesCsv(template.getOptionalVariablesCsv())
                .renderedHtmlSnapshot(rendered != null ? rendered.getHtmlBody() : null)
                .renderedPlainTextSnapshot(rendered != null ? rendered.getPlainTextBody() : null)
                .contentSha256(rendered != null ? rendered.getContentSha256() : null)
                .validationPassed(isValid)
                .validationSummaryJson(validationSummaryJson)
                .changeReason(StringUtils.hasText(request.getChangeReason())
                        ? request.getChangeReason().trim()
                        : "Draft saved in Super Admin Email Template Studio")
                .actorId(actorId)
                .actorRole(actorRole)
                .correlationId(correlationId)
                .createdAt(LocalDateTime.now())
                .build());

        // IMPORTANT: Saving a draft updates latestVersionNumber and draftVersionNumber,
        // but NEVER alters activeVersionNumber or the active published template fields!
        template.setLatestVersionNumber(nextVersionNumber);
        template.setDraftVersionNumber(nextVersionNumber);
        template.setUpdatedBy(actorId);
        if (template.getActiveVersionNumber() == null) {
            template.setStatus(draftStatus);
        }
        templateRepository.save(template);

        recordAudit(
                templateKey,
                normLocale,
                nextVersionNumber,
                template.getActiveVersionNumber(),
                template.getActiveVersionNumber(),
                isValid ? "DRAFT_SAVED_VALIDATED" : "DRAFT_SAVED_VALIDATION_FAILED",
                isValid ? "SUCCESS" : "VALIDATION_FAILED",
                actorId,
                actorRole,
                null,
                savedVersion.getChangeReason(),
                correlationId,
                "Saved draft version v" + nextVersionNumber + " (active version remains v" + template.getActiveVersionNumber() + ")"
        );

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("template", toTemplateSummaryMap(template));
        response.put("savedVersion", toVersionMap(savedVersion, template.getActiveVersionNumber()));
        response.put("validation", validationResult);
        return response;
    }

    /**
     * Previews either an unsaved draft request or an existing saved version using Module 18's renderer
     * with zero delivery, publication, or state-mutation side effects.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> previewStudioTemplate(
            String templateKey,
            String locale,
            Integer versionNumber,
            EmailStudioDraftRequest draftOverride) {
        ensureBaselineTemplatesSeeded();
        String normLocale = normalizeLocaleKey(locale);

        if (draftOverride != null && StringUtils.hasText(draftOverride.getSubjectTemplate())) {
            return validateDraft(templateKey, normLocale, draftOverride);
        }

        EmailStudioTemplate template = templateRepository.findByTemplateKeyAndLocale(templateKey, normLocale)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Email studio template not found for key '" + templateKey + "' and locale '" + normLocale + "'"));

        int targetVerNum = versionNumber != null
                ? versionNumber
                : (template.getDraftVersionNumber() != null
                    ? template.getDraftVersionNumber()
                    : template.getActiveVersionNumber());

        EmailStudioTemplateVersion version = versionRepository
                .findByTemplateIdAndVersionNumber(template.getId(), targetVerNum)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Version v" + targetVerNum + " not found for template '" + templateKey + "'"));

        EmailStudioDraftRequest syntheticReq = toDraftRequestFromVersion(version,
                draftOverride != null ? draftOverride.getSampleVariables() : null);

        Map<String, Object> result = validateDraft(templateKey, normLocale, syntheticReq);
        result.put("previewedVersionNumber", version.getVersionNumber());
        result.put("previewedVersionStatus", version.getStatus().name());
        result.put("activeVersionNumber", template.getActiveVersionNumber());
        return result;
    }

    /**
     * Publishes a validated immutable version atomically with concurrency checking and audit logging.
     */
    @Transactional
    public Map<String, Object> publishVersion(
            String templateKey,
            String locale,
            EmailStudioPublishRequest request,
            String actorId,
            String actorRole,
            String correlationId) {
        ensureBaselineTemplatesSeeded();
        String normLocale = normalizeLocaleKey(locale);

        if (request == null || !request.isConfirmed()) {
            throw new IllegalArgumentException("Explicit administrator confirmation (confirmed=true) is required to publish a template version");
        }
        if (!StringUtils.hasText(request.getChangeReason())) {
            throw new IllegalArgumentException("A non-empty changeReason is required to publish a template version");
        }

        EmailStudioTemplate template = templateRepository.findByTemplateKeyAndLocale(templateKey, normLocale)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Email studio template not found for key '" + templateKey + "' and locale '" + normLocale + "'"));

        if (request.getExpectedLockVersion() != null
                && !Objects.equals(request.getExpectedLockVersion(), template.getLockVersion())) {
            throw new IllegalStateException(
                    "Stale template lockVersion on publish for '" + templateKey + "': expected "
                            + request.getExpectedLockVersion() + " but current is " + template.getLockVersion());
        }

        Integer targetVersionNum = request.getTargetVersionNumber() != null
                ? request.getTargetVersionNumber()
                : template.getDraftVersionNumber();
        if (targetVersionNum == null) {
            throw new IllegalArgumentException("No targetVersionNumber or pending draft version exists to publish");
        }

        EmailStudioTemplateVersion targetVersion = versionRepository
                .findByTemplateIdAndVersionNumber(template.getId(), targetVersionNum)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Target version v" + targetVersionNum + " does not belong to template '" + templateKey + "' [" + normLocale + "]"));

        if (targetVersion.getStatus() == EmailTemplateStudioStatus.VALIDATION_FAILED || !targetVersion.isValidationPassed()) {
            throw new IllegalArgumentException(
                    "Cannot publish version v" + targetVersionNum + " because validation failed (status=" + targetVersion.getStatus() + ")");
        }

        // Re-verify against Module 18 rendering contract before activation
        Map<String, Object> revalidation = validateDraft(templateKey, normLocale, toDraftRequestFromVersion(targetVersion, null));
        if (!Boolean.TRUE.equals(revalidation.get("valid"))) {
            throw new IllegalArgumentException("Pre-publication Module 18 validation gate failed for version v" + targetVersionNum);
        }

        Integer previousActive = template.getActiveVersionNumber();
        LocalDateTime now = LocalDateTime.now();

        if (previousActive != null && !Objects.equals(previousActive, targetVersionNum)) {
            versionRepository.findByTemplateIdAndVersionNumber(template.getId(), previousActive)
                    .ifPresent(prev -> {
                        prev.setStatus(EmailTemplateStudioStatus.ARCHIVED);
                        versionRepository.save(prev);
                    });
        }

        targetVersion.setStatus(EmailTemplateStudioStatus.PUBLISHED);
        targetVersion.setPublishedAt(now);
        targetVersion.setChangeReason(request.getChangeReason().trim());
        versionRepository.save(targetVersion);

        // Atomically promote version fields onto logical template active record
        applyVersionContentToTemplate(template, targetVersion);
        template.setStatus(EmailTemplateStudioStatus.PUBLISHED);
        template.setActiveVersionNumber(targetVersionNum);
        if (Objects.equals(template.getDraftVersionNumber(), targetVersionNum)) {
            template.setDraftVersionNumber(null);
        }
        template.setUpdatedBy(actorId);
        template.setPublishedBy(actorId);
        template.setPublishedAt(now);
        EmailStudioTemplate savedTemplate = templateRepository.save(template);

        recordAudit(
                templateKey,
                normLocale,
                targetVersionNum,
                previousActive,
                targetVersionNum,
                "VERSION_PUBLISHED",
                "SUCCESS",
                actorId,
                actorRole,
                null,
                request.getChangeReason().trim(),
                correlationId,
                "Published immutable version v" + targetVersionNum + " (previous active: v" + previousActive + ")"
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("template", toTemplateSummaryMap(savedTemplate));
        result.put("publishedVersion", toVersionMap(targetVersion, savedTemplate.getActiveVersionNumber()));
        result.put("previousActiveVersionNumber", previousActive);
        result.put("newActiveVersionNumber", targetVersionNum);
        return result;
    }

    /**
     * Rolls back to a historical version by re-validating its compatibility with Module 18
     * and creating a new immutable published version derived from the target historical version,
     * preserving complete monotonic version history.
     */
    @Transactional
    public Map<String, Object> rollbackToVersion(
            String templateKey,
            String locale,
            int targetHistoricalVersionNumber,
            EmailStudioPublishRequest request,
            String actorId,
            String actorRole,
            String correlationId) {
        ensureBaselineTemplatesSeeded();
        String normLocale = normalizeLocaleKey(locale);

        if (request == null || !request.isConfirmed()) {
            throw new IllegalArgumentException("Explicit administrator confirmation (confirmed=true) is required for version rollback");
        }
        if (!StringUtils.hasText(request.getChangeReason())) {
            throw new IllegalArgumentException("A non-empty changeReason is required for version rollback");
        }

        EmailStudioTemplate template = templateRepository.findByTemplateKeyAndLocale(templateKey, normLocale)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Email studio template not found for key '" + templateKey + "' and locale '" + normLocale + "'"));

        if (request.getExpectedLockVersion() != null
                && !Objects.equals(request.getExpectedLockVersion(), template.getLockVersion())) {
            throw new IllegalStateException(
                    "Stale template lockVersion on rollback for '" + templateKey + "': expected "
                            + request.getExpectedLockVersion() + " but current is " + template.getLockVersion());
        }

        EmailStudioTemplateVersion historicalVersion = versionRepository
                .findByTemplateIdAndVersionNumber(template.getId(), targetHistoricalVersionNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Historical version v" + targetHistoricalVersionNumber
                                + " does not exist on template '" + templateKey + "' [" + normLocale + "]"));

        if (!historicalVersion.isValidationPassed()
                || historicalVersion.getStatus() == EmailTemplateStudioStatus.VALIDATION_FAILED) {
            throw new IllegalArgumentException(
                    "Cannot roll back to version v" + targetHistoricalVersionNumber + " because it failed validation");
        }

        // Re-validate compatibility with Module 18 renderer
        EmailStudioDraftRequest checkReq = toDraftRequestFromVersion(historicalVersion, null);
        Map<String, Object> revalidation = validateDraft(templateKey, normLocale, checkReq);
        if (!Boolean.TRUE.equals(revalidation.get("valid"))) {
            throw new IllegalArgumentException(
                    "Historical version v" + targetHistoricalVersionNumber + " failed Module 18 compatibility validation");
        }
        EmailRenderResult rendered = (EmailRenderResult) revalidation.get("renderedPreview");

        Integer previousActive = template.getActiveVersionNumber();
        LocalDateTime now = LocalDateTime.now();

        if (previousActive != null) {
            versionRepository.findByTemplateIdAndVersionNumber(template.getId(), previousActive)
                    .ifPresent(prev -> {
                        prev.setStatus(EmailTemplateStudioStatus.ARCHIVED);
                        versionRepository.save(prev);
                    });
        }

        int newVersionNumber = template.getLatestVersionNumber() + 1;
        EmailStudioTemplateVersion rollbackVersion = versionRepository.save(EmailStudioTemplateVersion.builder()
                .templateId(template.getId())
                .templateKey(templateKey)
                .locale(normLocale)
                .versionNumber(newVersionNumber)
                .status(EmailTemplateStudioStatus.PUBLISHED)
                .subjectTemplate(historicalVersion.getSubjectTemplate())
                .titleTemplate(historicalVersion.getTitleTemplate())
                .preheaderTemplate(historicalVersion.getPreheaderTemplate())
                .bodyMessageTemplate(historicalVersion.getBodyMessageTemplate())
                .statusBadgeLabel(historicalVersion.getStatusBadgeLabel())
                .statusBadgeTone(historicalVersion.getStatusBadgeTone())
                .primaryCtaLabel(historicalVersion.getPrimaryCtaLabel())
                .primaryCtaUrl(historicalVersion.getPrimaryCtaUrl())
                .secondaryLinkLabel(historicalVersion.getSecondaryLinkLabel())
                .secondaryLinkUrl(historicalVersion.getSecondaryLinkUrl())
                .securityCallout(historicalVersion.getSecurityCallout())
                .requiredVariablesCsv(historicalVersion.getRequiredVariablesCsv())
                .optionalVariablesCsv(historicalVersion.getOptionalVariablesCsv())
                .renderedHtmlSnapshot(rendered.getHtmlBody())
                .renderedPlainTextSnapshot(rendered.getPlainTextBody())
                .contentSha256(rendered.getContentSha256())
                .validationPassed(true)
                .validationSummaryJson("{\"valid\":true,\"errors\":[],\"warnings\":[]}")
                .changeReason("Rollback to v" + targetHistoricalVersionNumber + ": " + request.getChangeReason().trim())
                .restoredFromVersion(targetHistoricalVersionNumber)
                .actorId(actorId)
                .actorRole(actorRole)
                .correlationId(correlationId)
                .createdAt(now)
                .publishedAt(now)
                .build());

        applyVersionContentToTemplate(template, rollbackVersion);
        template.setStatus(EmailTemplateStudioStatus.PUBLISHED);
        template.setLatestVersionNumber(newVersionNumber);
        template.setActiveVersionNumber(newVersionNumber);
        template.setUpdatedBy(actorId);
        template.setPublishedBy(actorId);
        template.setPublishedAt(now);
        EmailStudioTemplate savedTemplate = templateRepository.save(template);

        recordAudit(
                templateKey,
                normLocale,
                newVersionNumber,
                previousActive,
                newVersionNumber,
                "VERSION_ROLLBACK_ACTIVATED",
                "SUCCESS",
                actorId,
                actorRole,
                null,
                request.getChangeReason().trim(),
                correlationId,
                "Rolled back template '" + templateKey + "' from v" + previousActive
                        + " to historical v" + targetHistoricalVersionNumber + " as new immutable version v" + newVersionNumber
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("template", toTemplateSummaryMap(savedTemplate));
        result.put("activatedVersion", toVersionMap(rollbackVersion, savedTemplate.getActiveVersionNumber()));
        result.put("restoredFromVersionNumber", targetHistoricalVersionNumber);
        result.put("previousActiveVersionNumber", previousActive);
        result.put("newActiveVersionNumber", newVersionNumber);
        return result;
    }

    /**
     * Controlled Test-Send operation (Phase G).
     * Never fabricates a sent email when real delivery is disabled or unconfigured.
     */
    @Transactional(noRollbackFor = IllegalArgumentException.class)
    public Map<String, Object> sendTestEmail(
            String templateKey,
            String locale,
            EmailStudioTestSendRequest request,
            String actorId,
            String actorRole,
            String correlationId) {
        ensureBaselineTemplatesSeeded();
        String normLocale = normalizeLocaleKey(locale);

        if (request == null || !request.isConfirmed()) {
            throw new IllegalArgumentException("Explicit administrator confirmation (confirmed=true) is required for test email sending");
        }
        if (!StringUtils.hasText(request.getRecipientEmail())) {
            throw new IllegalArgumentException("Test recipient email address is required");
        }

        String recipient = request.getRecipientEmail().trim().toLowerCase(Locale.ROOT);
        String maskedRecipient = consentEvaluator.maskEmail(recipient);

        // Idempotency check for duplicate submission protection
        if (StringUtils.hasText(request.getIdempotencyKey())) {
            String idemKey = actorId + ":" + templateKey + ":" + normLocale + ":" + request.getIdempotencyKey().trim();
            Map<String, Object> cached = testSendIdempotencyCache.get(idemKey);
            if (cached != null) {
                Map<String, Object> copy = new LinkedHashMap<>(cached);
                copy.put("duplicateSubmissionReplayed", true);
                return copy;
            }
        }

        // 1. Verify recipient against server-side allowlist
        if (!isAllowedTestRecipient(recipient)) {
            recordAudit(
                    templateKey, normLocale, request.getVersionNumber(), null, null,
                    "TEST_SEND_REJECTED", "DISALLOWED_RECIPIENT", actorId, actorRole, maskedRecipient,
                    request.getReason(), correlationId,
                    "Rejected test send to non-allowlisted address " + maskedRecipient
            );
            throw new IllegalArgumentException(
                    "DISALLOWED_TEST_RECIPIENT: Recipient '" + maskedRecipient
                            + "' is not in the server-side approved test recipient allowlist");
        }

        // 2. Enforce per-administrator rate limit
        enforceTestSendRateLimit(actorId);

        // 3. Load and verify template version & validation status
        EmailStudioTemplate template = templateRepository.findByTemplateKeyAndLocale(templateKey, normLocale)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Email studio template not found for key '" + templateKey + "' and locale '" + normLocale + "'"));

        int targetVerNum = request.getVersionNumber() != null
                ? request.getVersionNumber()
                : (template.getDraftVersionNumber() != null
                    ? template.getDraftVersionNumber()
                    : template.getActiveVersionNumber());

        EmailStudioTemplateVersion version = versionRepository
                .findByTemplateIdAndVersionNumber(template.getId(), targetVerNum)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Version v" + targetVerNum + " not found for template '" + templateKey + "'"));

        if (!version.isValidationPassed() || version.getStatus() == EmailTemplateStudioStatus.VALIDATION_FAILED) {
            recordAudit(
                    templateKey, normLocale, targetVerNum, template.getActiveVersionNumber(), template.getActiveVersionNumber(),
                    "TEST_SEND_REJECTED", "UNVALIDATED_VERSION", actorId, actorRole, maskedRecipient,
                    request.getReason(), correlationId,
                    "Rejected test send for unvalidated version v" + targetVerNum
            );
            throw new IllegalArgumentException(
                    "UNVALIDATED_TEMPLATE_VERSION: Version v" + targetVerNum + " failed validation and cannot be test-sent");
        }

        // Render via Module 18 with [TEST - DO NOT ACTION] subject prefix
        EmailStudioDraftRequest renderInput = toDraftRequestFromVersion(version, request.getSampleVariables());
        Map<String, Object> validation = validateDraft(templateKey, normLocale, renderInput);
        if (!Boolean.TRUE.equals(validation.get("valid"))) {
            throw new IllegalArgumentException("Template version v" + targetVerNum + " failed Module 18 rendering validation");
        }
        EmailRenderResult rendered = (EmailRenderResult) validation.get("renderedPreview");
        String testSubject = renderingEngine.sanitizeAndValidateSubject(
                templateKey, "[TEST] " + rendered.getSubject());

        // 4. Truthful delivery capability check (Never fabricate a sent result!)
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        boolean realDeliveryReady = emailProperties.isEnabled()
                && emailProperties.isTestSendEnabled()
                && mailSender != null;

        Map<String, Object> outcome = new LinkedHashMap<>();
        outcome.put("templateKey", templateKey);
        outcome.put("locale", normLocale);
        outcome.put("versionNumber", targetVerNum);
        outcome.put("versionStatus", version.getStatus().name());
        outcome.put("activeVersionUnchanged", template.getActiveVersionNumber());
        outcome.put("maskedRecipient", maskedRecipient);
        outcome.put("testSubject", testSubject);
        outcome.put("duplicateSubmissionReplayed", false);

        if (!realDeliveryReady) {
            String blockCode = !emailProperties.isEnabled()
                    ? "BLOCKED_SMTP_PROVIDER_DISABLED"
                    : (!emailProperties.isTestSendEnabled()
                        ? "BLOCKED_TEST_SEND_DISABLED_IN_CONFIG"
                        : "BLOCKED_MAIL_SENDER_BEAN_UNAVAILABLE");
            outcome.put("sent", false);
            outcome.put("deliveryStatus", blockCode);
            outcome.put("message", "Test email was validated and rendered via Module 18, but live dispatch is blocked ("
                    + blockCode + "). Module 21 owns production/sandbox email provider integration.");

            recordAudit(
                    templateKey, normLocale, targetVerNum, template.getActiveVersionNumber(), template.getActiveVersionNumber(),
                    "TEST_SEND_BLOCKED", blockCode, actorId, actorRole, maskedRecipient,
                    request.getReason(), correlationId,
                    "Validated test send for v" + targetVerNum + " to " + maskedRecipient + "; blocked because " + blockCode
            );
        } else {
            try {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
                helper.setFrom(new InternetAddress(emailProperties.getFrom(), emailProperties.getFromName(), "UTF-8"));
                helper.setTo(recipient);
                helper.setSubject(testSubject);
                helper.setText(rendered.getPlainTextBody(), rendered.getHtmlBody());
                mailSender.send(mimeMessage);

                outcome.put("sent", true);
                outcome.put("deliveryStatus", "SENT_VIA_CONFIGURED_ADAPTER");
                outcome.put("providerMessageId", "test-smtp-" + UUID.randomUUID());
                outcome.put("message", "Test email dispatched to allowlisted recipient " + maskedRecipient);

                recordAudit(
                        templateKey, normLocale, targetVerNum, template.getActiveVersionNumber(), template.getActiveVersionNumber(),
                        "TEST_SEND_SENT", "SENT", actorId, actorRole, maskedRecipient,
                        request.getReason(), correlationId,
                        "Dispatched test email for v" + targetVerNum + " to " + maskedRecipient
                );
            } catch (Exception ex) {
                String safeErr = consentEvaluator.sanitizeSensitiveContent(
                        ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName());
                outcome.put("sent", false);
                outcome.put("deliveryStatus", "DELIVERY_ADAPTER_ERROR");
                outcome.put("message", "Configured mail adapter failed to send test email: " + safeErr);

                recordAudit(
                        templateKey, normLocale, targetVerNum, template.getActiveVersionNumber(), template.getActiveVersionNumber(),
                        "TEST_SEND_FAILED", "ADAPTER_ERROR", actorId, actorRole, maskedRecipient,
                        request.getReason(), correlationId,
                        "Test send adapter failure for v" + targetVerNum + ": " + safeErr
                );
            }
        }

        if (StringUtils.hasText(request.getIdempotencyKey())) {
            String idemKey = actorId + ":" + templateKey + ":" + normLocale + ":" + request.getIdempotencyKey().trim();
            testSendIdempotencyCache.put(idemKey, new LinkedHashMap<>(outcome));
        }

        return outcome;
    }

    @Transactional(readOnly = true)
    public List<EmailStudioAuditEvent> getAuditHistory(String templateKey, String locale) {
        ensureBaselineTemplatesSeeded();
        if (StringUtils.hasText(templateKey) && StringUtils.hasText(locale)) {
            return auditRepository.findByTemplateKeyAndLocaleOrderByCreatedAtDesc(
                    templateKey.trim(), normalizeLocaleKey(locale));
        }
        return auditRepository.findTop50ByOrderByCreatedAtDesc();
    }

    public Map<String, Object> getTestSendCapabilityPosture() {
        boolean mailBeanPresent = mailSenderProvider.getIfAvailable() != null;
        boolean ready = emailProperties.isEnabled() && emailProperties.isTestSendEnabled() && mailBeanPresent;
        Map<String, Object> posture = new LinkedHashMap<>();
        posture.put("liveTestSendAvailable", ready);
        posture.put("emailEnabled", emailProperties.isEnabled());
        posture.put("testSendEnabled", emailProperties.isTestSendEnabled());
        posture.put("mailSenderBeanConfigured", mailBeanPresent);
        posture.put("allowedTestRecipients", emailProperties.getAllowedTestRecipients());
        posture.put("rateLimitPerMinute", emailProperties.getTestSendMaxPerMinute());
        posture.put("statusSummary", ready
                ? "READY_ALLOWLIST_ONLY"
                : "BLOCKED_BY_SAFE_DEFAULT_CONFIG (Set hyrrapp.email.enabled=true and hyrrapp.email.test-send-enabled=true with a sandbox JavaMailSender; full provider integration belongs to Module 21)");
        return posture;
    }

    public Map<String, Object> getSampleFixtureForTemplate(String templateKey, String locale) {
        Map<String, Object> sample = new LinkedHashMap<>();
        sample.put("recipientName", "Alex Rivera (Synthetic Sample)");
        sample.put("companyName", "ExampleCorp Talent Lab (Synthetic)");
        sample.put("jobTitle", "Staff Backend Software Engineer");
        sample.put("stageName", "Domain Ownership Verification");
        sample.put("caseStatus", "IN_REVIEW");
        sample.put("applicationStatus", "TECHNICAL_INTERVIEW");
        sample.put("interviewFormat", "System Design Panel (45m)");
        sample.put("scheduledTime", "2026-11-20T15:00:00Z");
        sample.put("eventTitle", "Architecture Sync & Candidate Debrief");
        sample.put("invitedRole", "RECRUITER");
        sample.put("inviterName", "Jordan Taylor (Synthetic Admin)");
        sample.put("referenceCode", "SAMPLE-REF-001");
        sample.put("syntheticDataOnly", true);
        return sample;
    }

    public void resetRateLimitAndIdempotencyCacheForTests() {
        this.testSendIdempotencyCache.clear();
        this.actorTestSendTimestamps.clear();
    }

    private boolean isAllowedTestRecipient(String email) {
        if (!StringUtils.hasText(email) || !email.contains("@")) {
            return false;
        }
        if (email.endsWith("@sandbox.hyrrapp.test") || email.endsWith("@sandbox.hirrapp.test")) {
            return true;
        }
        if (emailProperties.getAllowedTestRecipients() == null) {
            return false;
        }
        return emailProperties.getAllowedTestRecipients().stream()
                .anyMatch(allowed -> allowed != null && allowed.trim().equalsIgnoreCase(email));
    }

    private void enforceTestSendRateLimit(String actorId) {
        String key = actorId != null ? actorId : "ANONYMOUS";
        long now = System.currentTimeMillis();
        long windowStart = now - 60_000L;
        int maxPerMin = Math.max(emailProperties.getTestSendMaxPerMinute(), 1);

        List<Long> timestamps = actorTestSendTimestamps.computeIfAbsent(key, k -> new ArrayList<>());
        synchronized (timestamps) {
            timestamps.removeIf(ts -> ts < windowStart);
            if (timestamps.size() >= maxPerMin) {
                throw new IllegalStateException(
                        "RATE_LIMIT_EXCEEDED: Administrator '" + key + "' exceeded maximum "
                                + maxPerMin + " test-send requests per minute");
            }
            timestamps.add(now);
        }
    }

    private void checkFieldSecurityAndPlaceholders(
            String fieldName,
            String value,
            boolean required,
            int maxLength,
            List<Map<String, String>> errors) {
        if (!StringUtils.hasText(value)) {
            if (required) {
                errors.add(validationIssue(
                        EmailRenderErrorCode.MISSING_REQUIRED_VARIABLE.name(),
                        fieldName,
                        "ERROR",
                        "REQUIRED_FIELD",
                        "Required field '" + fieldName + "' cannot be blank"
                ));
            }
            return;
        }
        if (value.length() > maxLength) {
            errors.add(validationIssue(
                    "MAX_LENGTH_EXCEEDED",
                    fieldName,
                    "ERROR",
                    "STRUCTURE",
                    "Field '" + fieldName + "' exceeds maximum length of " + maxLength + " characters"
            ));
        }
        if (DANGEROUS_MARKUP_PATTERN.matcher(value).find()) {
            errors.add(validationIssue(
                    EmailRenderErrorCode.UNTRUSTED_MARKUP_REJECTED.name(),
                    fieldName,
                    "ERROR",
                    "SECURITY_XSS",
                    "Executable script, iframe, event-handler attribute, or unsafe URI detected in field '" + fieldName + "'"
            ));
        }
        if (UNRESOLVED_PLACEHOLDER_PATTERN.matcher(value).find()) {
            errors.add(validationIssue(
                    EmailRenderErrorCode.INVALID_VARIABLE_VALUE.name(),
                    fieldName,
                    "ERROR",
                    "VARIABLE_CONTRACT",
                    "Unresolved template placeholder '{{...}}' detected in field '" + fieldName + "'"
            ));
        }
    }

    private EmailRenderRequest toRenderRequest(
            TemplateContractSpec spec,
            String locale,
            EmailStudioDraftRequest request) {
        Map<String, Object> sampleVars = new LinkedHashMap<>(getSampleFixtureForTemplate(spec.getTemplateId(), locale));
        if (request.getSampleVariables() != null) {
            sampleVars.putAll(request.getSampleVariables());
        }
        sampleVars.remove("syntheticDataOnly");

        String recipientName = sampleVars.get("recipientName") != null
                ? String.valueOf(sampleVars.get("recipientName"))
                : "HirrApp Member";

        return EmailRenderRequest.builder()
                .templateId(spec.getTemplateId())
                .templateVersion(spec.getVersion())
                .locale(locale)
                .timeZone("UTC")
                .communicationPurpose(spec.getDefaultPurpose())
                .recipientName(recipientName)
                .subject(request.getSubjectTemplate())
                .title(request.getTitleTemplate())
                .preheader(request.getPreheaderTemplate())
                .message(request.getBodyMessageTemplate())
                .statusBadgeLabel(request.getStatusBadgeLabel())
                .statusBadgeTone(StringUtils.hasText(request.getStatusBadgeTone())
                        ? request.getStatusBadgeTone().trim().toUpperCase(Locale.ROOT)
                        : spec.getDefaultStatusTone())
                .primaryCtaLabel(request.getPrimaryCtaLabel())
                .primaryCtaUrl(request.getPrimaryCtaUrl())
                .secondaryLinkLabel(request.getSecondaryLinkLabel())
                .secondaryLinkUrl(request.getSecondaryLinkUrl())
                .securityCallout(request.getSecurityCallout())
                .referenceCode("STUDIO-PREVIEW-REF")
                .eventTimestamp(Instant.parse("2026-11-20T15:00:00Z"))
                .variables(sampleVars)
                .build();
    }

    private EmailStudioDraftRequest toDraftRequestFromVersion(
            EmailStudioTemplateVersion version,
            Map<String, Object> sampleVariablesOverride) {
        return EmailStudioDraftRequest.builder()
                .locale(version.getLocale())
                .subjectTemplate(version.getSubjectTemplate())
                .titleTemplate(version.getTitleTemplate())
                .preheaderTemplate(version.getPreheaderTemplate())
                .bodyMessageTemplate(version.getBodyMessageTemplate())
                .statusBadgeLabel(version.getStatusBadgeLabel())
                .statusBadgeTone(version.getStatusBadgeTone())
                .primaryCtaLabel(version.getPrimaryCtaLabel())
                .primaryCtaUrl(version.getPrimaryCtaUrl())
                .secondaryLinkLabel(version.getSecondaryLinkLabel())
                .secondaryLinkUrl(version.getSecondaryLinkUrl())
                .securityCallout(version.getSecurityCallout())
                .changeReason(version.getChangeReason())
                .sampleVariables(sampleVariablesOverride)
                .build();
    }

    private void applyVersionContentToTemplate(EmailStudioTemplate template, EmailStudioTemplateVersion version) {
        template.setSubjectTemplate(version.getSubjectTemplate());
        template.setTitleTemplate(version.getTitleTemplate());
        template.setPreheaderTemplate(version.getPreheaderTemplate());
        template.setBodyMessageTemplate(version.getBodyMessageTemplate());
        template.setStatusBadgeLabel(version.getStatusBadgeLabel());
        template.setStatusBadgeTone(version.getStatusBadgeTone());
        template.setPrimaryCtaLabel(version.getPrimaryCtaLabel());
        template.setPrimaryCtaUrl(version.getPrimaryCtaUrl());
        template.setSecondaryLinkLabel(version.getSecondaryLinkLabel());
        template.setSecondaryLinkUrl(version.getSecondaryLinkUrl());
        template.setSecurityCallout(version.getSecurityCallout());
    }

    private EmailStudioTemplate createNewLocalizedTemplateShell(
            TemplateContractSpec spec,
            String locale,
            EmailStudioDraftRequest request,
            String actorId) {
        Map<String, String> defaults = buildDefaultTemplateCopy(spec.getTemplateId(), locale);
        LocalDateTime now = LocalDateTime.now();
        return templateRepository.save(EmailStudioTemplate.builder()
                .templateKey(spec.getTemplateId())
                .locale(locale)
                .name(defaults.get("name") + " (" + locale.toUpperCase(Locale.ROOT) + ")")
                .description(spec.getDescription())
                .family(spec.getFamily())
                .defaultPurpose(spec.getDefaultPurpose().name())
                .status(EmailTemplateStudioStatus.DRAFT)
                .activeVersionNumber(null)
                .latestVersionNumber(0)
                .draftVersionNumber(null)
                .subjectTemplate(request.getSubjectTemplate())
                .titleTemplate(request.getTitleTemplate())
                .preheaderTemplate(request.getPreheaderTemplate())
                .bodyMessageTemplate(request.getBodyMessageTemplate())
                .statusBadgeLabel(request.getStatusBadgeLabel())
                .statusBadgeTone(spec.getDefaultStatusTone())
                .primaryCtaLabel(request.getPrimaryCtaLabel())
                .primaryCtaUrl(request.getPrimaryCtaUrl())
                .secondaryLinkLabel(request.getSecondaryLinkLabel())
                .secondaryLinkUrl(request.getSecondaryLinkUrl())
                .securityCallout(request.getSecurityCallout())
                .requiredVariablesCsv(String.join(",", spec.getRequiredVariables()))
                .optionalVariablesCsv(String.join(",", spec.getOptionalVariables()))
                .createdBy(actorId)
                .updatedBy(actorId)
                .createdAt(now)
                .updatedAt(now)
                .build());
    }

    private Map<String, Object> toTemplateSummaryMap(EmailStudioTemplate t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("templateKey", t.getTemplateKey());
        m.put("locale", t.getLocale());
        m.put("name", t.getName());
        m.put("description", t.getDescription());
        m.put("family", t.getFamily());
        m.put("defaultPurpose", t.getDefaultPurpose());
        m.put("status", t.getStatus().name());
        m.put("activeVersionNumber", t.getActiveVersionNumber());
        m.put("latestVersionNumber", t.getLatestVersionNumber());
        m.put("draftVersionNumber", t.getDraftVersionNumber());
        m.put("hasUnpublishedDraft", t.getDraftVersionNumber() != null
                && !Objects.equals(t.getDraftVersionNumber(), t.getActiveVersionNumber()));
        m.put("subjectTemplate", t.getSubjectTemplate());
        m.put("titleTemplate", t.getTitleTemplate());
        m.put("preheaderTemplate", t.getPreheaderTemplate());
        m.put("bodyMessageTemplate", t.getBodyMessageTemplate());
        m.put("statusBadgeLabel", t.getStatusBadgeLabel());
        m.put("statusBadgeTone", t.getStatusBadgeTone());
        m.put("primaryCtaLabel", t.getPrimaryCtaLabel());
        m.put("primaryCtaUrl", t.getPrimaryCtaUrl());
        m.put("secondaryLinkLabel", t.getSecondaryLinkLabel());
        m.put("secondaryLinkUrl", t.getSecondaryLinkUrl());
        m.put("securityCallout", t.getSecurityCallout());
        m.put("requiredVariables", splitCsv(t.getRequiredVariablesCsv()));
        m.put("optionalVariables", splitCsv(t.getOptionalVariablesCsv()));
        m.put("createdBy", t.getCreatedBy());
        m.put("updatedBy", t.getUpdatedBy());
        m.put("publishedBy", t.getPublishedBy());
        m.put("publishedAt", t.getPublishedAt());
        m.put("updatedAt", t.getUpdatedAt());
        m.put("lockVersion", t.getLockVersion());
        return m;
    }

    private Map<String, Object> toVersionMap(EmailStudioTemplateVersion v, Integer activeVersionNumber) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", v.getId());
        m.put("templateId", v.getTemplateId());
        m.put("templateKey", v.getTemplateKey());
        m.put("locale", v.getLocale());
        m.put("versionNumber", v.getVersionNumber());
        m.put("status", v.getStatus().name());
        m.put("active", Objects.equals(v.getVersionNumber(), activeVersionNumber));
        m.put("subjectTemplate", v.getSubjectTemplate());
        m.put("titleTemplate", v.getTitleTemplate());
        m.put("preheaderTemplate", v.getPreheaderTemplate());
        m.put("bodyMessageTemplate", v.getBodyMessageTemplate());
        m.put("statusBadgeLabel", v.getStatusBadgeLabel());
        m.put("statusBadgeTone", v.getStatusBadgeTone());
        m.put("primaryCtaLabel", v.getPrimaryCtaLabel());
        m.put("primaryCtaUrl", v.getPrimaryCtaUrl());
        m.put("secondaryLinkLabel", v.getSecondaryLinkLabel());
        m.put("secondaryLinkUrl", v.getSecondaryLinkUrl());
        m.put("securityCallout", v.getSecurityCallout());
        m.put("requiredVariables", splitCsv(v.getRequiredVariablesCsv()));
        m.put("optionalVariables", splitCsv(v.getOptionalVariablesCsv()));
        m.put("contentSha256", v.getContentSha256());
        m.put("validationPassed", v.isValidationPassed());
        m.put("validationSummaryJson", v.getValidationSummaryJson());
        m.put("changeReason", v.getChangeReason());
        m.put("restoredFromVersion", v.getRestoredFromVersion());
        m.put("actorId", v.getActorId());
        m.put("actorRole", v.getActorRole());
        m.put("correlationId", v.getCorrelationId());
        m.put("createdAt", v.getCreatedAt());
        m.put("publishedAt", v.getPublishedAt());
        return m;
    }

    private void addDiffIfChanged(List<Map<String, Object>> diffs, String field, String baseVal, String targetVal) {
        String b = baseVal != null ? baseVal : "";
        String t = targetVal != null ? targetVal : "";
        if (!b.equals(t)) {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("field", field);
            d.put("baseValue", b);
            d.put("targetValue", t);
            diffs.add(d);
        }
    }

    private Map<String, String> validationIssue(
            String errorCode,
            String field,
            String severity,
            String category,
            String message) {
        Map<String, String> item = new LinkedHashMap<>();
        item.put("errorCode", errorCode);
        item.put("field", field);
        item.put("severity", severity);
        item.put("category", category);
        item.put("message", message);
        return item;
    }

    private Map<String, Object> buildValidationResponse(
            String templateKey,
            String locale,
            boolean valid,
            List<Map<String, String>> errors,
            List<Map<String, String>> warnings,
            EmailRenderResult renderedPreview) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("templateKey", templateKey);
        res.put("locale", locale);
        res.put("valid", valid);
        res.put("errorCount", errors.size());
        res.put("warningCount", warnings.size());
        res.put("errors", errors);
        res.put("warnings", warnings);
        res.put("renderedPreview", renderedPreview);
        return res;
    }

    private void recordAudit(
            String templateKey,
            String locale,
            Integer versionNumber,
            Integer previousActive,
            Integer newActive,
            String operation,
            String outcome,
            String actorId,
            String actorRole,
            String maskedRecipient,
            String reason,
            String correlationId,
            String details) {
        auditRepository.save(EmailStudioAuditEvent.builder()
                .templateKey(templateKey)
                .locale(locale)
                .versionNumber(versionNumber)
                .previousActiveVersion(previousActive)
                .newActiveVersion(newActive)
                .operation(operation)
                .outcome(outcome)
                .actorId(actorId != null ? actorId : "SYSTEM")
                .actorRole(actorRole)
                .maskedRecipient(maskedRecipient)
                .changeReason(reason)
                .correlationId(correlationId)
                .details(details)
                .createdAt(LocalDateTime.now())
                .build());
    }

    private Map<String, String> buildDefaultTemplateCopy(String templateId, String locale) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("recipientName", "Alex Rivera");
        if ("ar".equalsIgnoreCase(locale)) {
            m.put("name", "سير عمل التحقق من الشركة (العربية)");
            m.put("subject", "HirrApp: تحديث حالة التحقق من الشركة");
            m.put("title", "تحديث مرحلة التحقق من الشركة");
            m.put("preheader", "تم تحديث حالة ملف التحقق الخاص بشركتك في HirrApp.");
            m.put("message", "تمت مراجعة مستندات التحقق الخاصة بشركتك وتحديث المرحلة الحالية في مركز التحقق.");
            m.put("badgeLabel", "قيد المراجعة");
            m.put("ctaLabel", "عرض حالة التحقق");
            m.put("ctaUrl", "/app/company/verification");
            m.put("securityCallout", null);
            return m;
        }
        return switch (templateId) {
            case EmailTemplateRenderingEngine.TPL_SECURITY_ALERT -> {
                m.put("name", "Security & Compliance Action Alert");
                m.put("subject", "HirrApp Security Notice: Immediate Verification or Compliance Action Required");
                m.put("title", "Essential Account & Compliance Notice");
                m.put("preheader", "Mandatory security or compliance review action is required on your HirrApp workspace.");
                m.put("message", "An important security or compliance event requires your review in the HirrApp workspace.");
                m.put("badgeLabel", "ACTION REQUIRED");
                m.put("ctaLabel", "Review Security Notice");
                m.put("ctaUrl", "/app/settings/security");
                m.put("securityCallout", "Essential security and compliance notifications cannot be disabled.");
                yield m;
            }
            case EmailTemplateRenderingEngine.TPL_VERIFICATION_WORKFLOW -> {
                m.put("name", "Company Verification Workflow Update");
                m.put("subject", "HirrApp: Company Verification Stage Update");
                m.put("title", "Company Verification Progress Update");
                m.put("preheader", "Your organization verification case has progressed to a new review stage.");
                m.put("message", "Your company verification submission has been updated by the HirrApp Trust & Verification team.");
                m.put("badgeLabel", "VERIFICATION UPDATE");
                m.put("ctaLabel", "Open Verification Center");
                m.put("ctaUrl", "/app/company/verification");
                m.put("securityCallout", null);
                yield m;
            }
            case EmailTemplateRenderingEngine.TPL_APPLICATION_UPDATE -> {
                m.put("name", "Candidate Application Pipeline Update");
                m.put("subject", "HirrApp: Your Application Status Has Been Updated");
                m.put("title", "Application Pipeline Update");
                m.put("preheader", "There is a new status update on your job application in HirrApp.");
                m.put("message", "The hiring team has updated the status of your application. View your candidate dashboard for current stage details.");
                m.put("badgeLabel", "APPLICATION STATUS");
                m.put("ctaLabel", "View Application");
                m.put("ctaUrl", "/candidate/applications");
                m.put("securityCallout", null);
                yield m;
            }
            case EmailTemplateRenderingEngine.TPL_INTERVIEW_SCHEDULE -> {
                m.put("name", "Interview Schedule & Confirmation");
                m.put("subject", "HirrApp: Technical Interview Schedule Confirmation");
                m.put("title", "Interview Session Scheduled");
                m.put("preheader", "Your upcoming interview session details and preparation links are ready.");
                m.put("message", "Your interview session has been scheduled. Please review the time slot and meeting link below.");
                m.put("badgeLabel", "INTERVIEW SCHEDULED");
                m.put("ctaLabel", "Open Interview Details");
                m.put("ctaUrl", "/candidate/interviews");
                m.put("securityCallout", null);
                yield m;
            }
            case EmailTemplateRenderingEngine.TPL_CALENDAR_REMINDER -> {
                m.put("name", "Calendar Event & SLA Reminder");
                m.put("subject", "HirrApp Reminder: Upcoming Scheduled Event");
                m.put("title", "Upcoming Event & Deadline Reminder");
                m.put("preheader", "Reminder for your upcoming scheduled event or verification deadline.");
                m.put("message", "This is an automated reminder for your upcoming scheduled event or milestone on HirrApp.");
                m.put("badgeLabel", "UPCOMING REMINDER");
                m.put("ctaLabel", "Open Calendar");
                m.put("ctaUrl", "/app/calendar");
                m.put("securityCallout", null);
                yield m;
            }
            case EmailTemplateRenderingEngine.TPL_COMPANY_INVITATION -> {
                m.put("name", "Company Workspace Team Invitation");
                m.put("subject", "HirrApp: Invitation to Join Company Workspace");
                m.put("title", "You Have Been Invited to Collaborate");
                m.put("preheader", "Accept your workspace invitation to access recruitment workflows on HirrApp.");
                m.put("message", "You have been invited to join an organization workspace on HirrApp. Review your assigned role and accept below.");
                m.put("badgeLabel", "TEAM INVITATION");
                m.put("ctaLabel", "Review Invitation");
                m.put("ctaUrl", "/app/invitations");
                m.put("securityCallout", null);
                yield m;
            }
            default -> {
                m.put("name", "General Platform Notification");
                m.put("subject", "HirrApp Notification Update");
                m.put("title", "Platform Activity Update");
                m.put("preheader", "You have a new notification waiting in your HirrApp workspace.");
                m.put("message", "There is a new update in your HirrApp account. Sign in to review the latest details.");
                m.put("badgeLabel", "PLATFORM NOTICE");
                m.put("ctaLabel", "Open Dashboard");
                m.put("ctaUrl", "/app/notifications");
                m.put("securityCallout", null);
                yield m;
            }
        };
    }

    private String normalizeLocaleKey(String raw) {
        if (!StringUtils.hasText(raw)) {
            return "en";
        }
        return raw.trim().replace('_', '-').toLowerCase(Locale.ROOT);
    }

    private List<String> splitCsv(String csv) {
        if (!StringUtils.hasText(csv)) {
            return Collections.emptyList();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String serializeSafely(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{\"valid\":false}";
        }
    }
}
