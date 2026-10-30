package com.hyrrapp.modules.billing.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.audit.AuditActionOutcome;
import com.hyrrapp.modules.billing.audit.AuditActorType;
import com.hyrrapp.modules.billing.audit.AuditEventCategory;
import com.hyrrapp.modules.billing.audit.BillingAuditTrailService;
import com.hyrrapp.modules.billing.audit.dto.BillingAuditEventRequest;
import com.hyrrapp.modules.billing.cache.SubscriptionCacheService;
import com.hyrrapp.modules.billing.dto.PlanVersionDto;
import com.hyrrapp.modules.billing.dto.publishing.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanConfigurationException;
import com.hyrrapp.modules.billing.domain.exception.InvalidPlanVersionTransitionException;
import com.hyrrapp.modules.billing.domain.exception.PlanVersionNotFoundException;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.ControlledPlanPublishingService;
import com.hyrrapp.modules.billing.service.PlanCatalogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ControlledPlanPublishingServiceImpl implements ControlledPlanPublishingService {

    private final PlanVersionRepository versionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final BillingSettingRepository settingRepository;
    private final PlanCatalogService planCatalogService;
    private final SubscriptionCacheService subscriptionCacheService;
    private final BillingAuditTrailService auditTrailService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public PlanPublishingOverviewDto getPublishingOverview() {
        long totalPlans = planRepository.count();
        long publishedCount = versionRepository.countByStatus(PlanVersionStatus.PUBLISHED);
        long draftCount = versionRepository.countByStatus(PlanVersionStatus.DRAFT);
        long pendingApprovalCount = versionRepository.countByStatus(PlanVersionStatus.PENDING_APPROVAL);
        long scheduledCount = versionRepository.countByStatus(PlanVersionStatus.SCHEDULED);
        long deprecatedCount = versionRepository.countByStatus(PlanVersionStatus.DEPRECATED);
        long retiredCount = versionRepository.countByStatus(PlanVersionStatus.RETIRED);

        List<PlanVersionEntity> recentEntities = versionRepository.findTop10ByStatusOrderByPublishedAtDesc(PlanVersionStatus.PUBLISHED);
        List<PlanVersionDto> recentDtos = recentEntities.stream()
                .map(e -> planCatalogService.getPlanVersion(e.getId()))
                .toList();

        List<String> healthWarnings = new ArrayList<>();
        List<SubscriptionPlanEntity> allPlans = planRepository.findAll();
        for (SubscriptionPlanEntity plan : allPlans) {
            if (plan.getActiveVersionId() == null) {
                healthWarnings.add("Plan [" + plan.getCode() + "] has no active published version.");
            }
        }

        // Check for overdue scheduled publications
        List<PlanVersionEntity> overdue = versionRepository.findByStatusAndScheduledPublishAtLessThanEqual(
                PlanVersionStatus.SCHEDULED, LocalDateTime.now());
        if (!overdue.isEmpty()) {
            healthWarnings.add(overdue.size() + " scheduled plan publication(s) are overdue for execution.");
        }

        return PlanPublishingOverviewDto.builder()
                .totalPlans(totalPlans)
                .publishedPlans(publishedCount)
                .draftPlans(draftCount)
                .pendingApprovalPlans(pendingApprovalCount)
                .scheduledPlans(scheduledCount)
                .deprecatedPlans(deprecatedCount)
                .retiredPlans(retiredCount)
                .recentPublications(recentDtos)
                .healthWarnings(healthWarnings)
                .build();
    }

    @Override
    @Transactional
    public PlanValidationResultDto validateDraftVersion(Long versionId) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        List<ValidationIssueDto> issues = new ArrayList<>();

        if (version.getName() == null || version.getName().trim().isEmpty()) {
            issues.add(ValidationIssueDto.builder()
                    .field("name")
                    .code("REQUIRED")
                    .message("Plan version name cannot be empty")
                    .severity("ERROR")
                    .build());
        }

        if (version.getPrice() == null) {
            issues.add(ValidationIssueDto.builder()
                    .field("price")
                    .code("REQUIRED")
                    .message("Price is required")
                    .severity("ERROR")
                    .build());
        } else if (version.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            issues.add(ValidationIssueDto.builder()
                    .field("price")
                    .code("INVALID_AMOUNT")
                    .message("Price cannot be negative: " + version.getPrice())
                    .severity("ERROR")
                    .build());
        }

        BillingConfigurationDto config = getBillingConfiguration();
        if (version.getCurrency() == null || version.getCurrency().trim().isEmpty()) {
            issues.add(ValidationIssueDto.builder()
                    .field("currency")
                    .code("REQUIRED")
                    .message("Currency is required")
                    .severity("ERROR")
                    .build());
        } else if (config.getSupportedCurrencies() != null && !config.getSupportedCurrencies().contains(version.getCurrency().trim().toUpperCase())) {
            issues.add(ValidationIssueDto.builder()
                    .field("currency")
                    .code("UNSUPPORTED_CURRENCY")
                    .message("Currency [" + version.getCurrency() + "] is not in supported currencies: " + config.getSupportedCurrencies())
                    .severity("ERROR")
                    .build());
        }

        if (version.getBillingInterval() == null) {
            issues.add(ValidationIssueDto.builder()
                    .field("billingInterval")
                    .code("REQUIRED")
                    .message("Billing interval is required")
                    .severity("ERROR")
                    .build());
        } else if (config.getSupportedIntervals() != null && !config.getSupportedIntervals().contains(version.getBillingInterval())) {
            issues.add(ValidationIssueDto.builder()
                    .field("billingInterval")
                    .code("UNSUPPORTED_INTERVAL")
                    .message("Billing interval [" + version.getBillingInterval() + "] is not supported: " + config.getSupportedIntervals())
                    .severity("WARNING")
                    .build());
        }

        if (version.getTrialPeriodDays() != null && version.getTrialPeriodDays() < 0) {
            issues.add(ValidationIssueDto.builder()
                    .field("trialPeriodDays")
                    .code("INVALID_VALUE")
                    .message("Trial period days cannot be negative")
                    .severity("ERROR")
                    .build());
        }

        boolean hasErrors = issues.stream().anyMatch(i -> "ERROR".equalsIgnoreCase(i.getSeverity()));
        boolean valid = !hasErrors;

        if (valid && version.getStatus() == PlanVersionStatus.DRAFT) {
            version.setStatus(PlanVersionStatus.VALIDATED);
            versionRepository.save(version);
        }

        return PlanValidationResultDto.builder()
                .versionId(version.getId())
                .planCode(version.getPlanCode())
                .versionNumber(version.getVersionNumber())
                .valid(valid)
                .issues(issues)
                .validatedAt(Instant.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PlanVersionDiffDto previewVersionDiff(Long draftVersionId) {
        PlanVersionEntity draft = versionRepository.findById(draftVersionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(draftVersionId));

        SubscriptionPlanEntity plan = planRepository.findById(draft.getPlanId())
                .orElseThrow(() -> new InvalidPlanConfigurationException("Parent plan not found: " + draft.getPlanId()));

        PlanVersionEntity published = null;
        if (plan.getActiveVersionId() != null) {
            published = versionRepository.findById(plan.getActiveVersionId()).orElse(null);
        }
        if (published == null) {
            published = versionRepository.findFirstByPlanIdAndStatusOrderByVersionNumberDesc(
                    draft.getPlanId(), PlanVersionStatus.PUBLISHED).orElse(null);
        }

        boolean hasPublished = (published != null);
        boolean priceChanged = hasPublished && published.getPrice() != null && draft.getPrice() != null
                && published.getPrice().compareTo(draft.getPrice()) != 0;
        boolean currencyChanged = hasPublished && !Objects.equals(published.getCurrency(), draft.getCurrency());
        boolean intervalChanged = hasPublished && published.getBillingInterval() != draft.getBillingInterval();
        boolean trialChanged = hasPublished && !Objects.equals(published.getTrialPeriodDays(), draft.getTrialPeriodDays());

        List<String> publishedFeatures = parseFeatures(published != null ? published.getFeaturesJson() : null);
        List<String> draftFeatures = parseFeatures(draft.getFeaturesJson());

        List<String> addedFeatures = new ArrayList<>(draftFeatures);
        addedFeatures.removeAll(publishedFeatures);

        List<String> removedFeatures = new ArrayList<>(publishedFeatures);
        removedFeatures.removeAll(draftFeatures);

        Map<String, String> modifiedLimits = new HashMap<>();
        Map<String, Object> pubLimits = parseLimits(published != null ? published.getFeatureLimitsJson() : null);
        Map<String, Object> draftLimits = parseLimits(draft.getFeatureLimitsJson());

        List<String> warnings = new ArrayList<>();
        boolean hasSensitiveDowngrades = !removedFeatures.isEmpty();
        if (hasSensitiveDowngrades) {
            warnings.add("Feature removal detected: " + removedFeatures + ". This will revoke capabilities for subscribers.");
        }

        for (Map.Entry<String, Object> entry : draftLimits.entrySet()) {
            Object pubVal = pubLimits.get(entry.getKey());
            if (pubVal != null && !pubVal.equals(entry.getValue())) {
                modifiedLimits.put(entry.getKey(), "Previous: " + pubVal + " -> Proposed: " + entry.getValue());
                if (pubVal instanceof Number && entry.getValue() instanceof Number) {
                    if (((Number) entry.getValue()).longValue() < ((Number) pubVal).longValue()) {
                        hasSensitiveDowngrades = true;
                        warnings.add("Quota reduction detected for [" + entry.getKey() + "]: " + pubVal + " -> " + entry.getValue());
                    }
                }
            } else if (pubVal == null) {
                modifiedLimits.put(entry.getKey(), "New limit added: " + entry.getValue());
            }
        }

        String financialImpactSummary;
        if (!hasPublished) {
            financialImpactSummary = "Initial publication for plan [" + draft.getPlanCode() + "]. "
                    + "New subscribers will be billed " + draft.getCurrency() + " " + draft.getPrice() + "/" + draft.getBillingInterval() + ".";
        } else if (priceChanged) {
            financialImpactSummary = "Price modification from " + published.getCurrency() + " " + published.getPrice()
                    + " to " + draft.getCurrency() + " " + draft.getPrice() + ". "
                    + "AUTHORITATIVE COMMERCIAL SAFETY: Existing active subscribers will NOT be automatically repriced "
                    + "and will retain their contractual rate. Only new purchases and explicit contract migrations will resolve the new rate.";
            if (draft.getPrice().compareTo(published.getPrice()) > 0) {
                hasSensitiveDowngrades = true;
                warnings.add("Price increase detected: +"
                        + draft.getPrice().subtract(published.getPrice()) + " " + draft.getCurrency() + ". Verify commercial approvals.");
            }
        } else {
            financialImpactSummary = "Pricing remains unchanged at " + draft.getCurrency() + " " + draft.getPrice() + ". Terms updated.";
        }

        if (intervalChanged) {
            warnings.add("Billing interval changed from " + published.getBillingInterval() + " to " + draft.getBillingInterval() + ".");
        }
        if (currencyChanged) {
            warnings.add("Currency changed from " + published.getCurrency() + " to " + draft.getCurrency() + ".");
        }

        long affectedSubscribersCount = subscriptionRepository.countActiveOrTrialingSubscriptionsByPlanId(plan.getId());
        if (affectedSubscribersCount > 0 && hasSensitiveDowngrades) {
            warnings.add("Impact Warning: " + affectedSubscribersCount + " active/trialing subscriber(s) are bound to this plan.");
        }

        BillingConfigurationDto config = getBillingConfiguration();
        boolean approvalRequired = (config != null && config.isApprovalRequiredForPublication()) || hasSensitiveDowngrades;

        return PlanVersionDiffDto.builder()
                .planId(plan.getId())
                .planCode(plan.getCode())
                .draftVersionId(draft.getId())
                .draftVersionNumber(draft.getVersionNumber())
                .publishedVersionId(hasPublished ? published.getId() : null)
                .publishedVersionNumber(hasPublished ? published.getVersionNumber() : null)
                .hasPublishedVersion(hasPublished)
                .priceChanged(priceChanged)
                .currentPrice(hasPublished ? published.getPrice() : null)
                .proposedPrice(draft.getPrice())
                .currencyChanged(currencyChanged)
                .currentCurrency(hasPublished ? published.getCurrency() : null)
                .proposedCurrency(draft.getCurrency())
                .intervalChanged(intervalChanged)
                .currentInterval(hasPublished ? published.getBillingInterval() : null)
                .proposedInterval(draft.getBillingInterval())
                .trialChanged(trialChanged)
                .currentTrialDays(hasPublished ? published.getTrialPeriodDays() : null)
                .proposedTrialDays(draft.getTrialPeriodDays())
                .addedFeatures(addedFeatures)
                .removedFeatures(removedFeatures)
                .modifiedLimits(modifiedLimits)
                .affectedSubscribersCount(affectedSubscribersCount)
                .approvalRequired(approvalRequired)
                .hasSensitiveDowngrades(hasSensitiveDowngrades)
                .financialImpactSummary(financialImpactSummary)
                .warnings(warnings)
                .build();
    }

    @Override
    @Transactional
    public PlanVersionDto submitForApproval(Long versionId, String changeNotes, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (version.getStatus() != PlanVersionStatus.DRAFT && version.getStatus() != PlanVersionStatus.VALIDATED) {
            throw new InvalidPlanVersionTransitionException(version.getStatus(), PlanVersionStatus.PENDING_APPROVAL);
        }

        PlanValidationResultDto validation = validateDraftVersion(versionId);
        if (!validation.isValid()) {
            throw new InvalidPlanConfigurationException("Cannot submit invalid plan version for approval. Fix validation errors first.");
        }

        version.setStatus(PlanVersionStatus.PENDING_APPROVAL);
        if (changeNotes != null && !changeNotes.isBlank()) {
            version.setChangeSummary(changeNotes.trim());
        }
        version.setUpdatedBy(actorEmail);

        PlanVersionEntity saved = versionRepository.save(version);

        recordAudit(actorEmail, "SUBMIT_FOR_APPROVAL", "PlanVersion", saved.getId().toString(),
                "Submitted plan version " + saved.getVersionNumber() + " (" + saved.getPlanCode() + ") for publication approval.",
                changeNotes);

        return planCatalogService.getPlanVersion(saved.getId());
    }

    @Override
    @Transactional
    public PlanVersionDto approveVersion(Long versionId, PlanApprovalRequest request, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (version.getStatus() != PlanVersionStatus.PENDING_APPROVAL) {
            throw new InvalidPlanVersionTransitionException(version.getStatus(), PlanVersionStatus.VALIDATED);
        }

        BillingConfigurationDto config = getBillingConfiguration();
        if (config.isApprovalRequiredForPublication() && !config.isAllowSelfApproval()) {
            String author = version.getCreatedBy();
            String updater = version.getUpdatedBy();
            if ((author != null && author.equalsIgnoreCase(actorEmail)) ||
                (updater != null && updater.equalsIgnoreCase(actorEmail))) {
                throw new AccessDeniedException("Separation of duties enforced: Authors cannot approve their own plan draft version.");
            }
        }

        version.setStatus(PlanVersionStatus.VALIDATED);
        version.setApprovedBy(actorEmail);
        version.setApprovedAt(LocalDateTime.now());
        version.setApprovalNotes(request != null ? request.getNotes() : "Approved for publication");
        version.setUpdatedBy(actorEmail);

        PlanVersionEntity saved = versionRepository.save(version);

        recordAudit(actorEmail, "APPROVE_PLAN_VERSION", "PlanVersion", saved.getId().toString(),
                "Approved plan version " + saved.getVersionNumber() + " (" + saved.getPlanCode() + ") for publication.",
                version.getApprovalNotes());

        return planCatalogService.getPlanVersion(saved.getId());
    }

    @Override
    @Transactional
    public PlanVersionDto rejectVersion(Long versionId, String reason, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (version.getStatus() != PlanVersionStatus.PENDING_APPROVAL) {
            throw new InvalidPlanVersionTransitionException(version.getStatus(), PlanVersionStatus.DRAFT);
        }

        version.setStatus(PlanVersionStatus.DRAFT);
        version.setApprovalNotes("REJECTED: " + (reason != null ? reason : "No reason specified"));
        version.setUpdatedBy(actorEmail);

        PlanVersionEntity saved = versionRepository.save(version);

        recordAudit(actorEmail, "REJECT_PLAN_VERSION", "PlanVersion", saved.getId().toString(),
                "Rejected plan version " + saved.getVersionNumber() + " (" + saved.getPlanCode() + "). Reverted to DRAFT.",
                reason);

        return planCatalogService.getPlanVersion(saved.getId());
    }

    @Override
    @Transactional
    public PlanVersionDto schedulePublication(Long versionId, SchedulePublicationRequest request, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (version.getStatus() != PlanVersionStatus.DRAFT && version.getStatus() != PlanVersionStatus.VALIDATED) {
            throw new InvalidPlanVersionTransitionException(version.getStatus(), PlanVersionStatus.SCHEDULED);
        }

        PlanValidationResultDto validation = validateDraftVersion(versionId);
        if (!validation.isValid()) {
            throw new InvalidPlanConfigurationException("Cannot schedule publication for an invalid draft.");
        }

        BillingConfigurationDto config = getBillingConfiguration();
        if (config.isApprovalRequiredForPublication() && version.getApprovedAt() == null) {
            throw new InvalidPlanConfigurationException("Plan version must be formally approved before scheduling publication.");
        }

        Instant scheduledTime = request.getScheduledPublishAt();
        Instant maxAllowed = Instant.now().plus(config.getMaxSchedulingDaysAhead(), ChronoUnit.DAYS);
        if (scheduledTime.isAfter(maxAllowed)) {
            throw new InvalidPlanConfigurationException("Scheduled publication cannot be further ahead than "
                    + config.getMaxSchedulingDaysAhead() + " days.");
        }

        version.setStatus(PlanVersionStatus.SCHEDULED);
        version.setScheduledPublishAt(LocalDateTime.ofInstant(scheduledTime, ZoneOffset.UTC));
        if (request.getNotes() != null && !request.getNotes().isBlank()) {
            version.setChangeSummary(request.getNotes().trim());
        }
        version.setUpdatedBy(actorEmail);

        PlanVersionEntity saved = versionRepository.save(version);

        recordAudit(actorEmail, "SCHEDULE_PLAN_PUBLICATION", "PlanVersion", saved.getId().toString(),
                "Scheduled publication of plan version " + saved.getVersionNumber() + " (" + saved.getPlanCode()
                        + ") for " + scheduledTime,
                request.getNotes());

        return planCatalogService.getPlanVersion(saved.getId());
    }

    @Override
    @Transactional
    public PlanVersionDto cancelScheduledPublication(Long versionId, String reason, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (version.getStatus() != PlanVersionStatus.SCHEDULED) {
            throw new InvalidPlanVersionTransitionException(version.getStatus(), PlanVersionStatus.VALIDATED);
        }

        version.setStatus(PlanVersionStatus.VALIDATED);
        version.setScheduledPublishAt(null);
        version.setUpdatedBy(actorEmail);

        PlanVersionEntity saved = versionRepository.save(version);

        recordAudit(actorEmail, "CANCEL_SCHEDULED_PUBLICATION", "PlanVersion", saved.getId().toString(),
                "Cancelled scheduled publication of plan version " + saved.getVersionNumber() + " (" + saved.getPlanCode() + ").",
                reason);

        return planCatalogService.getPlanVersion(saved.getId());
    }

    @Override
    @Transactional
    public PlanVersionDto publishImmediately(Long versionId, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        PlanValidationResultDto validation = validateDraftVersion(versionId);
        if (!validation.isValid()) {
            throw new InvalidPlanConfigurationException("Cannot publish plan version with validation errors.");
        }

        BillingConfigurationDto config = getBillingConfiguration();
        if (config.isApprovalRequiredForPublication() && version.getApprovedAt() == null) {
            throw new InvalidPlanConfigurationException("Plan version requires authorized approval prior to publication.");
        }

        // Delegate authoritative transition and commercial mirror updates to PlanCatalogService
        PlanVersionDto published = planCatalogService.publishVersion(versionId, actorEmail);

        if (subscriptionCacheService != null) {
            subscriptionCacheService.invalidateCatalog("Immediate publication of plan version " + published.getVersionNumber() + " (" + published.getPlanCode() + ")", actorEmail);
        }

        recordAudit(actorEmail, "PUBLISH_PLAN_VERSION_CONTROLLED", "PlanVersion", published.getId().toString(),
                "Published version " + published.getVersionNumber() + " (" + published.getPlanCode() + "). Terms are now active and immutable.",
                published.getChangeSummary());

        return published;
    }

    @Override
    @Transactional
    public PlanVersionDto deprecateVersion(Long versionId, String reason, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        if (version.getStatus() != PlanVersionStatus.PUBLISHED) {
            throw new InvalidPlanVersionTransitionException(version.getStatus(), PlanVersionStatus.DEPRECATED);
        }

        version.setStatus(PlanVersionStatus.DEPRECATED);
        version.setUpdatedBy(actorEmail);

        PlanVersionEntity saved = versionRepository.save(version);

        if (subscriptionCacheService != null) {
            subscriptionCacheService.invalidateCatalog("Deprecated plan version " + saved.getVersionNumber() + " (" + saved.getPlanCode() + ")", actorEmail);
        }

        recordAudit(actorEmail, "DEPRECATE_PLAN_VERSION", "PlanVersion", saved.getId().toString(),
                "Deprecated plan version " + saved.getVersionNumber() + " (" + saved.getPlanCode() + "). Hidden from new purchases; existing subscribers preserved.",
                reason);

        return planCatalogService.getPlanVersion(saved.getId());
    }

    @Override
    @Transactional
    public PlanVersionDto retireVersion(Long versionId, String reason, String actorEmail) {
        PlanVersionEntity version = versionRepository.findById(versionId)
                .orElseThrow(() -> new PlanVersionNotFoundException(versionId));

        long activeSubs = subscriptionRepository.countActiveOrTrialingSubscriptionsByPlanVersionId(versionId);
        if (activeSubs > 0) {
            log.warn("Retiring plan version {} with {} active subscriptions. Subscriptions will continue until migration/cancellation.", versionId, activeSubs);
        }

        PlanVersionDto retired = planCatalogService.retireVersion(versionId, actorEmail);

        if (subscriptionCacheService != null) {
            subscriptionCacheService.invalidateCatalog("Retired plan version " + retired.getVersionNumber() + " (" + retired.getPlanCode() + ")", actorEmail);
        }

        recordAudit(actorEmail, "RETIRE_PLAN_VERSION_CONTROLLED", "PlanVersion", retired.getId().toString(),
                "Retired plan version " + retired.getVersionNumber() + " (" + retired.getPlanCode() + ").",
                reason);

        return retired;
    }

    @Override
    @Transactional(readOnly = true)
    public PlanRetirementImpactDto previewPlanRetirementImpact(Long planId) {
        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new InvalidPlanConfigurationException("Plan not found: " + planId));

        long activeSubs = subscriptionRepository.countActiveOrTrialingSubscriptionsByPlanId(planId);
        List<PlanVersionEntity> versions = versionRepository.findByPlanIdOrderByVersionNumberDesc(planId);
        int activeVersionsCount = (int) versions.stream()
                .filter(v -> v.getStatus() == PlanVersionStatus.PUBLISHED || v.getStatus() == PlanVersionStatus.DEPRECATED)
                .count();

        boolean canRetireDirectly = (activeSubs == 0);
        List<String> recommendations = new ArrayList<>();
        if (activeSubs > 0) {
            recommendations.add("Plan has " + activeSubs + " active subscription(s). Deprecate the plan first to prevent new checkouts.");
            recommendations.add("Notify existing subscribers or schedule a migration to a modern plan before final retirement.");
            recommendations.add("Do not delete historical plan or invoice records to maintain billing audit integrity.");
        } else {
            recommendations.add("Plan has no active subscribers. Safe to retire immediately.");
        }

        return PlanRetirementImpactDto.builder()
                .planId(plan.getId())
                .planCode(plan.getCode())
                .activeSubscriptionsCount(activeSubs)
                .activeVersionsCount(activeVersionsCount)
                .hasActiveSubscriptions(activeSubs > 0)
                .canRetireDirectly(canRetireDirectly)
                .migrationRecommendations(recommendations)
                .message(activeSubs > 0
                        ? "Plan has active subscribers. Deprecation is recommended prior to retirement."
                        : "No active subscribers found. Direct retirement is safe.")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public BillingConfigurationDto getBillingConfiguration() {
        return BillingConfigurationDto.builder()
                .supportedCurrencies(getSettingList("billing.supported_currencies", List.of("INR", "USD", "EUR", "GBP")))
                .defaultCurrency(getSetting("billing.default_currency", "INR"))
                .supportedIntervals(getIntervalList("billing.supported_intervals", List.of(BillingInterval.MONTHLY, BillingInterval.ANNUAL, BillingInterval.QUARTERLY)))
                .approvalRequiredForPublication(getSettingBoolean("billing.approval_required_for_publication", true))
                .allowSelfApproval(getSettingBoolean("billing.allow_self_approval", false))
                .maxSchedulingDaysAhead(getSettingInt("billing.max_scheduling_days_ahead", 90))
                .defaultTrialDays(getSettingInt("billing.default_trial_days", 14))
                .gracePeriodDays(getSettingInt("billing.grace_period_days", 7))
                .dunningMaxRetryCount(getSettingInt("billing.dunning_max_retry_count", 4))
                .prorationMode(getSetting("billing.proration_mode", "PRORATED_IMMEDIATE"))
                .taxCalculationEnabled(getSettingBoolean("billing.tax_calculation_enabled", true))
                .publicCheckoutEnabled(getSettingBoolean("billing.public_checkout_enabled", true))
                .lastUpdatedBy(getSetting("billing.config_last_updated_by", "system"))
                .lastUpdatedAt(getSettingInstant("billing.config_last_updated_at"))
                .build();
    }

    @Override
    @Transactional
    public BillingConfigurationDto updateBillingConfiguration(BillingConfigurationUpdateRequest request, String actorEmail) {
        if (request.getSupportedCurrencies() != null) {
            saveSetting("billing.supported_currencies", String.join(",", request.getSupportedCurrencies()), "GENERAL", false, actorEmail);
        }
        if (request.getDefaultCurrency() != null && !request.getDefaultCurrency().isBlank()) {
            saveSetting("billing.default_currency", request.getDefaultCurrency().trim().toUpperCase(), "GENERAL", false, actorEmail);
        }
        if (request.getSupportedIntervals() != null) {
            List<String> intervalNames = request.getSupportedIntervals().stream().map(Enum::name).toList();
            saveSetting("billing.supported_intervals", String.join(",", intervalNames), "GENERAL", false, actorEmail);
        }
        if (request.getApprovalRequiredForPublication() != null) {
            saveSetting("billing.approval_required_for_publication", request.getApprovalRequiredForPublication().toString(), "OPERATIONAL", false, actorEmail);
        }
        if (request.getAllowSelfApproval() != null) {
            saveSetting("billing.allow_self_approval", request.getAllowSelfApproval().toString(), "OPERATIONAL", false, actorEmail);
        }
        if (request.getMaxSchedulingDaysAhead() != null) {
            saveSetting("billing.max_scheduling_days_ahead", request.getMaxSchedulingDaysAhead().toString(), "OPERATIONAL", false, actorEmail);
        }
        if (request.getDefaultTrialDays() != null) {
            saveSetting("billing.default_trial_days", request.getDefaultTrialDays().toString(), "LIFECYCLE", false, actorEmail);
        }
        if (request.getGracePeriodDays() != null) {
            saveSetting("billing.grace_period_days", request.getGracePeriodDays().toString(), "LIFECYCLE", false, actorEmail);
        }
        if (request.getDunningMaxRetryCount() != null) {
            saveSetting("billing.dunning_max_retry_count", request.getDunningMaxRetryCount().toString(), "LIFECYCLE", false, actorEmail);
        }
        if (request.getProrationMode() != null && !request.getProrationMode().isBlank()) {
            saveSetting("billing.proration_mode", request.getProrationMode().trim(), "FINANCIAL", false, actorEmail);
        }
        if (request.getTaxCalculationEnabled() != null) {
            saveSetting("billing.tax_calculation_enabled", request.getTaxCalculationEnabled().toString(), "FINANCIAL", false, actorEmail);
        }
        if (request.getPublicCheckoutEnabled() != null) {
            saveSetting("billing.public_checkout_enabled", request.getPublicCheckoutEnabled().toString(), "GENERAL", false, actorEmail);
        }

        saveSetting("billing.config_last_updated_by", actorEmail, "METADATA", false, actorEmail);
        saveSetting("billing.config_last_updated_at", Instant.now().toString(), "METADATA", false, actorEmail);

        if (subscriptionCacheService != null) {
            subscriptionCacheService.invalidateCatalog("Billing configuration updated by " + actorEmail, actorEmail);
        }

        recordAudit(actorEmail, "UPDATE_BILLING_CONFIGURATION", "BillingConfiguration", "GLOBAL",
                "Updated global billing configuration policies.", request.getChangeReason());

        return getBillingConfiguration();
    }

    @Override
    @Transactional
    public void executeDueScheduledPublications() {
        List<PlanVersionEntity> dueVersions = versionRepository.findByStatusAndScheduledPublishAtLessThanEqual(
                PlanVersionStatus.SCHEDULED, LocalDateTime.now());

        log.info("Found {} due scheduled plan publication(s) for execution", dueVersions.size());
        for (PlanVersionEntity version : dueVersions) {
            try {
                publishImmediately(version.getId(), "scheduler@hyrrapp.internal");
                log.info("Successfully published scheduled version {} for plan {}", version.getVersionNumber(), version.getPlanCode());
            } catch (Exception ex) {
                log.error("Failed to execute scheduled publication for version id: {}", version.getId(), ex);
                recordAudit("scheduler@hyrrapp.internal", "SCHEDULED_PUBLISH_FAILED", "PlanVersion",
                        version.getId().toString(), "Scheduled publication failed: " + ex.getMessage(), ex.getMessage());
            }
        }
    }

    private void saveSetting(String key, String value, String category, boolean isSecret, String actorEmail) {
        BillingSettingEntity entity = settingRepository.findBySettingKey(key)
                .orElse(BillingSettingEntity.builder()
                        .settingKey(key)
                        .category(category)
                        .isSecret(isSecret)
                        .build());
        entity.setSettingValue(value);
        entity.setUpdatedBy(actorEmail);
        entity.setUpdatedAt(LocalDateTime.now());
        settingRepository.save(entity);
    }

    private String getSetting(String key, String defaultValue) {
        return settingRepository.findBySettingKey(key)
                .map(BillingSettingEntity::getSettingValue)
                .filter(v -> !v.isBlank())
                .orElse(defaultValue);
    }

    private boolean getSettingBoolean(String key, boolean defaultValue) {
        String val = getSetting(key, null);
        return val != null ? Boolean.parseBoolean(val) : defaultValue;
    }

    private int getSettingInt(String key, int defaultValue) {
        String val = getSetting(key, null);
        try {
            return val != null ? Integer.parseInt(val) : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private Instant getSettingInstant(String key) {
        String val = getSetting(key, null);
        if (val == null) return Instant.now();
        try {
            return Instant.parse(val);
        } catch (Exception e) {
            return Instant.now();
        }
    }

    private List<String> getSettingList(String key, List<String> defaultList) {
        String val = getSetting(key, null);
        if (val == null) return new ArrayList<>(defaultList);
        return Arrays.stream(val.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private List<BillingInterval> getIntervalList(String key, List<BillingInterval> defaultList) {
        String val = getSetting(key, null);
        if (val == null) return new ArrayList<>(defaultList);
        List<BillingInterval> list = new ArrayList<>();
        for (String part : val.split(",")) {
            try {
                list.add(BillingInterval.valueOf(part.trim().toUpperCase()));
            } catch (Exception ignored) {}
        }
        return list.isEmpty() ? new ArrayList<>(defaultList) : list;
    }

    private List<String> parseFeatures(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private Map<String, Object> parseLimits(String json) {
        if (json == null || json.isBlank()) return new HashMap<>();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return new HashMap<>();
        }
    }

    private void recordAudit(String actorEmail, String action, String targetEntity, String targetId, String summary, String reason) {
        try {
            if (auditTrailService != null) {
                auditTrailService.recordEvent(BillingAuditEventRequest.builder()
                        .actorEmail(actorEmail != null ? actorEmail : "system@hyrrapp.internal")
                        .actorRole("SUPER_ADMIN")
                        .actorType(AuditActorType.USER)
                        .eventCategory(AuditEventCategory.PLAN_PRICING)
                        .action(action)
                        .targetEntity(targetEntity)
                        .targetEntityId(targetId)
                        .outcome(AuditActionOutcome.SUCCESS)
                        .severity("INFO")
                        .safeSummary(summary)
                        .reason(reason)
                        .build());
            }
        } catch (Exception e) {
            log.warn("Failed to write billing audit trail log for action {}: {}", action, e.getMessage());
        }
    }
}
