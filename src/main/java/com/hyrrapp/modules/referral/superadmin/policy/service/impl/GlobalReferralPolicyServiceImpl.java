package com.hyrrapp.modules.referral.superadmin.policy.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.superadmin.policy.dto.*;
import com.hyrrapp.modules.referral.superadmin.policy.entity.GlobalReferralPolicyAuditEntity;
import com.hyrrapp.modules.referral.superadmin.policy.entity.GlobalReferralPolicyEntity;
import com.hyrrapp.modules.referral.superadmin.policy.entity.GlobalReferralPolicyVersionEntity;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyCategory;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyStatus;
import com.hyrrapp.modules.referral.superadmin.policy.repository.GlobalReferralPolicyAuditRepository;
import com.hyrrapp.modules.referral.superadmin.policy.repository.GlobalReferralPolicyRepository;
import com.hyrrapp.modules.referral.superadmin.policy.repository.GlobalReferralPolicyVersionRepository;
import com.hyrrapp.modules.referral.superadmin.policy.service.GlobalReferralPolicyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GlobalReferralPolicyServiceImpl implements GlobalReferralPolicyService {

    private final GlobalReferralPolicyRepository policyRepository;
    private final GlobalReferralPolicyVersionRepository versionRepository;
    private final GlobalReferralPolicyAuditRepository auditRepository;

    // =========================================================================
    // 1. POLICY OVERVIEW METRICS
    // =========================================================================

    @Override
    public GlobalPolicyMetricsDto getPolicyMetrics() {
        long total = policyRepository.count();
        long active = policyRepository.countByCurrentStatus(GlobalPolicyStatus.ACTIVE);
        long draft = policyRepository.countByCurrentStatus(GlobalPolicyStatus.DRAFT);
        long scheduled = policyRepository.countByCurrentStatus(GlobalPolicyStatus.SCHEDULED);
        long retired = policyRepository.countByCurrentStatus(GlobalPolicyStatus.RETIRED);

        Map<String, Long> categoryDistribution = new LinkedHashMap<>();
        for (GlobalPolicyCategory cat : GlobalPolicyCategory.values()) {
            categoryDistribution.put(cat.name(), policyRepository.countByCategory(cat));
        }

        Map<String, Long> statusDistribution = new LinkedHashMap<>();
        for (GlobalPolicyStatus st : GlobalPolicyStatus.values()) {
            statusDistribution.put(st.name(), policyRepository.countByCurrentStatus(st));
        }

        return GlobalPolicyMetricsDto.builder()
                .totalPolicies(total)
                .activePolicies(active)
                .draftPolicies(draft)
                .scheduledPolicies(scheduled)
                .retiredPolicies(retired)
                .categoryDistribution(categoryDistribution)
                .statusDistribution(statusDistribution)
                .build();
    }

    // =========================================================================
    // 2. SEARCH & LIST POLICIES
    // =========================================================================

    @Override
    public Page<GlobalPolicySummaryDto> searchPolicies(
            GlobalPolicyCategory category,
            GlobalPolicyStatus status,
            String query,
            Pageable pageable) {

        String searchPattern = (query != null && !query.isBlank()) ? "%" + query.trim().toLowerCase() + "%" : null;

        Page<GlobalReferralPolicyEntity> page = policyRepository.searchPolicies(
                category, status, searchPattern, pageable);

        List<GlobalPolicySummaryDto> dtos = page.getContent().stream()
                .map(this::toSummaryDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    // =========================================================================
    // 3. GET POLICY DETAIL & VERSION HISTORY
    // =========================================================================

    @Override
    public GlobalPolicyDetailDto getPolicyDetail(String policyKey) {
        GlobalReferralPolicyEntity policy = findPolicyOrThrow(policyKey);
        List<GlobalReferralPolicyVersionEntity> versions = versionRepository.findByPolicyKeyOrderByVersionNumberDesc(policyKey);

        GlobalPolicyVersionDto activeDto = null;
        if (policy.getActiveVersionNumber() != null) {
            activeDto = versions.stream()
                    .filter(v -> v.getVersionNumber().equals(policy.getActiveVersionNumber()))
                    .findFirst()
                    .map(this::toVersionDto)
                    .orElse(null);
        }

        GlobalPolicyVersionDto draftDto = versions.stream()
                .filter(v -> v.getStatus() == GlobalPolicyStatus.DRAFT)
                .findFirst()
                .map(this::toVersionDto)
                .orElse(null);

        List<GlobalPolicyVersionDto> versionDtos = versions.stream()
                .map(this::toVersionDto)
                .collect(Collectors.toList());

        List<PolicyAuditLogDto> auditDtos = auditRepository.findByPolicyKeyOrderByCreatedAtDesc(policyKey).stream()
                .map(this::toAuditDto)
                .collect(Collectors.toList());

        return GlobalPolicyDetailDto.builder()
                .summary(toSummaryDto(policy))
                .activeVersion(activeDto)
                .draftVersion(draftDto)
                .versionHistory(versionDtos)
                .auditHistory(auditDtos)
                .build();
    }

    @Override
    public GlobalPolicyVersionDto getPolicyVersion(String policyKey, Integer versionNumber) {
        GlobalReferralPolicyVersionEntity version = versionRepository.findByPolicyKeyAndVersionNumber(policyKey, versionNumber)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-POL-404", "Policy version not found: " + policyKey + " v" + versionNumber));
        return toVersionDto(version);
    }

    @Override
    public List<GlobalPolicyVersionDto> getVersionHistory(String policyKey) {
        findPolicyOrThrow(policyKey);
        return versionRepository.findByPolicyKeyOrderByVersionNumberDesc(policyKey).stream()
                .map(this::toVersionDto)
                .collect(Collectors.toList());
    }

    // =========================================================================
    // 4. CREATE POLICY DEFINITION (DRAFT)
    // =========================================================================

    @Override
    @Transactional
    public GlobalPolicyDetailDto createPolicy(CreateGlobalPolicyRequest request, Authentication authentication) {
        if (request == null) {
            throw new ReferralValidationException("CreateGlobalPolicyRequest cannot be null.");
        }

        if (policyRepository.existsByPolicyKey(request.getPolicyKey())) {
            throw new ReferralValidationException("A policy with key '" + request.getPolicyKey() + "' already exists.");
        }

        UserPrincipal principal = extractPrincipal(authentication);
        Long userId = principal != null ? principal.getId() : null;
        String userEmail = principal != null ? principal.getEmail() : "superadmin@hyrrapp.com";

        GlobalReferralPolicyEntity policy = GlobalReferralPolicyEntity.builder()
                .policyKey(request.getPolicyKey().toUpperCase().trim())
                .name(request.getName().trim())
                .category(request.getCategory())
                .description(request.getDescription())
                .currentStatus(GlobalPolicyStatus.DRAFT)
                .createdByUserId(userId)
                .updatedByUserId(userId)
                .build();

        GlobalReferralPolicyEntity savedPolicy = policyRepository.save(policy);

        GlobalReferralPolicyVersionEntity draftVersion = GlobalReferralPolicyVersionEntity.builder()
                .policy(savedPolicy)
                .policyKey(savedPolicy.getPolicyKey())
                .versionNumber(1)
                .status(GlobalPolicyStatus.DRAFT)
                .changeRationale(request.getChangeRationale() != null ? request.getChangeRationale() : "Initial policy definition")
                .coolingOffPeriodDays(request.getCoolingOffPeriodDays() != null ? request.getCoolingOffPeriodDays() : 180)
                .attributionWindowDays(request.getAttributionWindowDays() != null ? request.getAttributionWindowDays() : 90)
                .probationPeriodDays(request.getProbationPeriodDays() != null ? request.getProbationPeriodDays() : 90)
                .allowExternalSourcers(Boolean.TRUE.equals(request.getAllowExternalSourcers()))
                .requireEmailDomainMatch(request.getRequireEmailDomainMatch() == null || request.getRequireEmailDomainMatch())
                .attributionModel(request.getAttributionModel() != null ? request.getAttributionModel() : "FIRST_TOUCH")
                .maxCampaignDurationDays(request.getMaxCampaignDurationDays() != null ? request.getMaxCampaignDurationDays() : 365)
                .requireJobAssociation(request.getRequireJobAssociation() == null || request.getRequireJobAssociation())
                .baseRewardCredits(request.getBaseRewardCredits() != null ? request.getBaseRewardCredits() : BigDecimal.ZERO)
                .interviewMicroCredits(request.getInterviewMicroCredits() != null ? request.getInterviewMicroCredits() : BigDecimal.ZERO)
                .hiringMilestoneCredits(request.getHiringMilestoneCredits() != null ? request.getHiringMilestoneCredits() : BigDecimal.ZERO)
                .maxCreditCap(request.getMaxCreditCap())
                .retentionDays(request.getRetentionDays() != null ? request.getRetentionDays() : 90)
                .expirationDays(request.getExpirationDays() != null ? request.getExpirationDays() : 365)
                .expirationPolicyType(request.getExpirationPolicyType() != null ? request.getExpirationPolicyType() : "DAYS_FROM_AVAILABILITY")
                .effectiveFrom(request.getEffectiveFrom())
                .effectiveUntil(request.getEffectiveUntil())
                .build();

        draftVersion.setVersionChecksum(draftVersion.calculateChecksum());
        GlobalReferralPolicyVersionEntity savedVersion = versionRepository.save(draftVersion);
        savedPolicy.getVersions().add(savedVersion);

        // Audit Log
        recordAudit(savedPolicy.getPolicyKey(), 1, "CREATE_POLICY", userId, userEmail,
                "Created new global referral policy: " + savedPolicy.getName(), null);

        log.info("SuperAdmin created global referral policy key={} category={}", savedPolicy.getPolicyKey(), savedPolicy.getCategory());
        return getPolicyDetail(savedPolicy.getPolicyKey());
    }

    // =========================================================================
    // 5. UPDATE POLICY DRAFT
    // =========================================================================

    @Override
    @Transactional
    public GlobalPolicyVersionDto updatePolicyDraft(String policyKey, UpdatePolicyDraftRequest request, Authentication authentication) {
        if (request == null || request.getChangeRationale() == null || request.getChangeRationale().isBlank()) {
            throw new ReferralValidationException("Change rationale is required when modifying policy draft.");
        }

        GlobalReferralPolicyEntity policy = findPolicyOrThrow(policyKey);
        UserPrincipal principal = extractPrincipal(authentication);
        Long userId = principal != null ? principal.getId() : null;
        String userEmail = principal != null ? principal.getEmail() : "superadmin@hyrrapp.com";

        if (request.getName() != null && !request.getName().isBlank()) {
            policy.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            policy.setDescription(request.getDescription());
        }
        policy.setUpdatedByUserId(userId);
        policyRepository.save(policy);

        // Check if an existing draft exists
        Optional<GlobalReferralPolicyVersionEntity> existingDraft = versionRepository
                .findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc(policyKey, GlobalPolicyStatus.DRAFT);

        GlobalReferralPolicyVersionEntity draftVersion;
        if (existingDraft.isPresent()) {
            draftVersion = existingDraft.get();
            applyDraftUpdates(draftVersion, request);
        } else {
            // Immutable versioning: create a new draft incrementing versionNumber
            int nextVersion = versionRepository.findByPolicyKeyOrderByVersionNumberDesc(policyKey).stream()
                    .mapToInt(GlobalReferralPolicyVersionEntity::getVersionNumber)
                    .max()
                    .orElse(0) + 1;

            // Clone from current active or default
            GlobalReferralPolicyVersionEntity base = versionRepository
                    .findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc(policyKey, GlobalPolicyStatus.ACTIVE)
                    .orElse(null);

            draftVersion = cloneToNewDraft(policy, base, nextVersion, request);
        }

        draftVersion.setVersionChecksum(draftVersion.calculateChecksum());
        GlobalReferralPolicyVersionEntity saved = versionRepository.save(draftVersion);

        recordAudit(policyKey, saved.getVersionNumber(), "UPDATE_DRAFT", userId, userEmail,
                "Updated draft version v" + saved.getVersionNumber() + ": " + request.getChangeRationale(), null);

        log.info("SuperAdmin updated draft policy key={} version={}", policyKey, saved.getVersionNumber());
        return toVersionDto(saved);
    }

    // =========================================================================
    // 6. VALIDATE POLICY DRAFT
    // =========================================================================

    @Override
    public PolicyValidationResultDto validatePolicyDraft(String policyKey) {
        findPolicyOrThrow(policyKey);
        GlobalReferralPolicyVersionEntity draft = versionRepository
                .findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc(policyKey, GlobalPolicyStatus.DRAFT)
                .orElseThrow(() -> new ReferralValidationException("No editable draft exists for policy: " + policyKey));

        return executeDomainValidation(draft);
    }

    private PolicyValidationResultDto executeDomainValidation(GlobalReferralPolicyVersionEntity draft) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (draft.getCoolingOffPeriodDays() == null || draft.getCoolingOffPeriodDays() < 0) {
            errors.add("Cooling-off period days cannot be negative.");
        }
        if (draft.getAttributionWindowDays() == null || draft.getAttributionWindowDays() < 1) {
            errors.add("Attribution window days must be at least 1 day.");
        }
        if (draft.getProbationPeriodDays() == null || draft.getProbationPeriodDays() < 0) {
            errors.add("Probation period days cannot be negative.");
        }
        if (draft.getMaxCampaignDurationDays() == null || draft.getMaxCampaignDurationDays() < 1) {
            errors.add("Max campaign duration days must be at least 1 day.");
        }

        // Reward credits validation (strictly non-negative BigDecimal)
        if (draft.getBaseRewardCredits() == null || draft.getBaseRewardCredits().compareTo(BigDecimal.ZERO) < 0) {
            errors.add("Base reward credits quantity cannot be negative.");
        }
        if (draft.getInterviewMicroCredits() == null || draft.getInterviewMicroCredits().compareTo(BigDecimal.ZERO) < 0) {
            errors.add("Interview micro credits quantity cannot be negative.");
        }
        if (draft.getHiringMilestoneCredits() == null || draft.getHiringMilestoneCredits().compareTo(BigDecimal.ZERO) < 0) {
            errors.add("Hiring milestone credits quantity cannot be negative.");
        }

        BigDecimal totalStandardReward = (draft.getBaseRewardCredits() != null ? draft.getBaseRewardCredits() : BigDecimal.ZERO)
                .add(draft.getInterviewMicroCredits() != null ? draft.getInterviewMicroCredits() : BigDecimal.ZERO)
                .add(draft.getHiringMilestoneCredits() != null ? draft.getHiringMilestoneCredits() : BigDecimal.ZERO);

        if (draft.getMaxCreditCap() != null) {
            if (draft.getMaxCreditCap().compareTo(BigDecimal.ZERO) <= 0) {
                errors.add("Max credit cap must be greater than zero when configured.");
            } else if (draft.getMaxCreditCap().compareTo(totalStandardReward) < 0) {
                errors.add("Max credit cap (" + draft.getMaxCreditCap() + " HC) cannot be less than the total standard reward (" + totalStandardReward + " HC).");
            }
        }

        // Maturation & expiration invariants
        if (draft.getRetentionDays() == null || draft.getRetentionDays() < 0) {
            errors.add("Retention days cannot be negative.");
        }
        if (draft.getExpirationDays() == null || draft.getExpirationDays() <= 0) {
            errors.add("Credit expiration days must be greater than zero.");
        } else if (draft.getRetentionDays() != null && draft.getExpirationDays() < draft.getRetentionDays()) {
            errors.add("Credit expiration days (" + draft.getExpirationDays() + ") cannot be shorter than retention period (" + draft.getRetentionDays() + ").");
        }

        // Date range invariant
        if (draft.getEffectiveFrom() != null && draft.getEffectiveUntil() != null) {
            if (draft.getEffectiveUntil().isBefore(draft.getEffectiveFrom())) {
                errors.add("Effective until date cannot precede effective from date.");
            }
        }

        if (totalStandardReward.compareTo(BigDecimal.ZERO) == 0) {
            warnings.add("Total credit reward configured is 0.00 HC; referrals under this policy will award zero credits.");
        }

        boolean isValid = errors.isEmpty();
        return PolicyValidationResultDto.builder()
                .valid(isValid)
                .errors(errors)
                .warnings(warnings)
                .validatedAt(LocalDateTime.now())
                .build();
    }

    // =========================================================================
    // 7. COMPARE DRAFT WITH ACTIVE (DIFF & IMPACT PREVIEW)
    // =========================================================================

    @Override
    public PolicyDiffResultDto compareDraftWithActive(String policyKey) {
        GlobalReferralPolicyEntity policy = findPolicyOrThrow(policyKey);
        GlobalReferralPolicyVersionEntity draft = versionRepository
                .findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc(policyKey, GlobalPolicyStatus.DRAFT)
                .orElseThrow(() -> new ReferralNotFoundException("REF-POL-404", "No draft version exists to compare for: " + policyKey));

        GlobalReferralPolicyVersionEntity active = versionRepository
                .findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc(policyKey, GlobalPolicyStatus.ACTIVE)
                .orElse(null);

        List<PolicyDiffResultDto.FieldDiffDto> diffs = new ArrayList<>();

        if (active == null) {
            diffs.add(PolicyDiffResultDto.FieldDiffDto.builder()
                    .fieldName("POLICY_VERSION")
                    .oldValue("NONE (First Version)")
                    .newValue("v" + draft.getVersionNumber())
                    .impactExplanation("Initial activation of policy rules for platform.")
                    .build());
        } else {
            compareField(diffs, "Base Reward Credits", active.getBaseRewardCredits(), draft.getBaseRewardCredits(), "HC", "Alters standard base reward awarded for qualified candidate submissions.");
            compareField(diffs, "Interview Micro Credits", active.getInterviewMicroCredits(), draft.getInterviewMicroCredits(), "HC", "Adjusts credits awarded upon verified candidate interview scheduling.");
            compareField(diffs, "Hiring Milestone Credits", active.getHiringMilestoneCredits(), draft.getHiringMilestoneCredits(), "HC", "Changes main bounty awarded upon candidate joining and hiring confirmation.");
            compareField(diffs, "Max Credit Cap", active.getMaxCreditCap(), draft.getMaxCreditCap(), "HC", "Updates platform maximum allowable credit award limit.");
            compareField(diffs, "Retention Days", active.getRetentionDays(), draft.getRetentionDays(), "days", "Modifies cooling-off maturation delay before pending credits become available.");
            compareField(diffs, "Expiration Days", active.getExpirationDays(), draft.getExpirationDays(), "days", "Changes duration before unspent credits expire.");
            compareField(diffs, "Cooling Off Period", active.getCoolingOffPeriodDays(), draft.getCoolingOffPeriodDays(), "days", "Changes candidate re-referral eligibility window.");
            compareField(diffs, "Attribution Window", active.getAttributionWindowDays(), draft.getAttributionWindowDays(), "days", "Modifies candidate attribution lifetime after link click.");
            compareField(diffs, "Allow External Sourcers", active.getAllowExternalSourcers(), draft.getAllowExternalSourcers(), "", "Controls whether individuals outside the tenant network may submit referrals.");
            compareField(diffs, "Require Email Domain Match", active.getRequireEmailDomainMatch(), draft.getRequireEmailDomainMatch(), "", "Enforces verified corporate email domain matching.");
            compareField(diffs, "Attribution Model", active.getAttributionModel(), draft.getAttributionModel(), "", "Changes arbitration algorithm for competing referrer link attributions.");
        }

        String summary = diffs.isEmpty()
                ? "No differences detected between draft and active policy."
                : String.format("Found %d configuration field difference(s) between v%d and draft v%d.",
                        diffs.size(), active != null ? active.getVersionNumber() : 0, draft.getVersionNumber());

        return PolicyDiffResultDto.builder()
                .policyKey(policyKey)
                .draftVersionNumber(draft.getVersionNumber())
                .activeVersionNumber(active != null ? active.getVersionNumber() : null)
                .summary(summary)
                .fieldDifferences(diffs)
                .build();
    }

    private void compareField(List<PolicyDiffResultDto.FieldDiffDto> diffs, String label, Object oldVal, Object newVal, String unit, String impact) {
        if (!Objects.equals(oldVal, newVal)) {
            String suffix = unit.isBlank() ? "" : " " + unit;
            diffs.add(PolicyDiffResultDto.FieldDiffDto.builder()
                    .fieldName(label)
                    .oldValue(oldVal != null ? oldVal.toString() + suffix : "Not Set")
                    .newValue(newVal != null ? newVal.toString() + suffix : "Not Set")
                    .impactExplanation(impact)
                    .build());
        }
    }

    // =========================================================================
    // 8. PUBLISH POLICY DRAFT
    // =========================================================================

    @Override
    @Transactional
    public GlobalPolicyVersionDto publishPolicy(String policyKey, PublishPolicyRequest request, Authentication authentication) {
        if (request == null || request.getChangeRationale() == null || request.getChangeRationale().isBlank()) {
            throw new ReferralValidationException("Publication rationale is mandatory for governance audit.");
        }

        GlobalReferralPolicyEntity policy = findPolicyOrThrow(policyKey);
        GlobalReferralPolicyVersionEntity draft = versionRepository
                .findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc(policyKey, GlobalPolicyStatus.DRAFT)
                .orElseThrow(() -> new ReferralNotFoundException("REF-POL-404", "No editable draft found to publish for: " + policyKey));

        // 1. Validate domain invariants
        PolicyValidationResultDto validation = executeDomainValidation(draft);
        if (!validation.isValid()) {
            throw new ReferralValidationException("Cannot publish policy with validation errors: " + String.join("; ", validation.getErrors()));
        }

        // 2. Set effective window
        LocalDateTime from = request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDateTime.now();
        LocalDateTime until = request.getEffectiveUntil();
        if (until != null && until.isBefore(from)) {
            throw new ReferralValidationException("Effective until timestamp cannot precede effective from timestamp.");
        }

        // 3. Overlapping effective period verification
        List<GlobalReferralPolicyVersionEntity> overlaps = versionRepository
                .findOverlappingEffectiveVersions(policyKey, draft.getId(), from, until);
        if (!overlaps.isEmpty()) {
            throw new ReferralValidationException("Cannot publish policy: effective period overlaps with existing active or scheduled version(s).");
        }

        UserPrincipal principal = extractPrincipal(authentication);
        Long userId = principal != null ? principal.getId() : null;
        String userEmail = principal != null ? principal.getEmail() : "superadmin@hyrrapp.com";

        LocalDateTime now = LocalDateTime.now();
        draft.setEffectiveFrom(from);
        draft.setEffectiveUntil(until);
        draft.setPublishedByUserId(userId);
        draft.setPublishedAt(now);
        draft.setChangeRationale(request.getChangeRationale());

        // 4. Supersede current active version if immediate activation
        if (from.isAfter(now)) {
            draft.setStatus(GlobalPolicyStatus.SCHEDULED);
            policy.setCurrentStatus(GlobalPolicyStatus.SCHEDULED);
            log.info("Policy key={} v{} scheduled for future activation at {}", policyKey, draft.getVersionNumber(), from);
        } else {
            draft.setStatus(GlobalPolicyStatus.ACTIVE);
            policy.setCurrentStatus(GlobalPolicyStatus.ACTIVE);
            policy.setActiveVersionNumber(draft.getVersionNumber());

            // Supersede any previously active version
            versionRepository.findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc(policyKey, GlobalPolicyStatus.ACTIVE)
                    .ifPresent(prevActive -> {
                        if (!prevActive.getId().equals(draft.getId())) {
                            prevActive.setStatus(GlobalPolicyStatus.SUPERSEDED);
                            prevActive.setEffectiveUntil(from);
                            versionRepository.save(prevActive);
                        }
                    });
        }

        draft.setVersionChecksum(draft.calculateChecksum());
        GlobalReferralPolicyVersionEntity published = versionRepository.save(draft);

        policy.setUpdatedByUserId(userId);
        policyRepository.save(policy);

        recordAudit(policyKey, published.getVersionNumber(),
                draft.getStatus() == GlobalPolicyStatus.ACTIVE ? "PUBLISHED_POLICY" : "SCHEDULED_POLICY",
                userId, userEmail, "Published policy version v" + published.getVersionNumber() + ": " + request.getChangeRationale(), null);

        log.info("SuperAdmin successfully published global policy key={} version={} status={}",
                policyKey, published.getVersionNumber(), published.getStatus());
        return toVersionDto(published);
    }

    // =========================================================================
    // 9. RETIRE POLICY
    // =========================================================================

    @Override
    @Transactional
    public GlobalPolicyVersionDto retirePolicy(String policyKey, String changeRationale, Authentication authentication) {
        if (changeRationale == null || changeRationale.isBlank()) {
            throw new ReferralValidationException("Retirement rationale is required.");
        }

        GlobalReferralPolicyEntity policy = findPolicyOrThrow(policyKey);
        GlobalReferralPolicyVersionEntity activeVersion = versionRepository
                .findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc(policyKey, GlobalPolicyStatus.ACTIVE)
                .orElseThrow(() -> new ReferralNotFoundException("REF-POL-404", "No active policy version found to retire for: " + policyKey));

        UserPrincipal principal = extractPrincipal(authentication);
        Long userId = principal != null ? principal.getId() : null;
        String userEmail = principal != null ? principal.getEmail() : "superadmin@hyrrapp.com";

        LocalDateTime now = LocalDateTime.now();
        activeVersion.setStatus(GlobalPolicyStatus.RETIRED);
        activeVersion.setRetiredByUserId(userId);
        activeVersion.setRetiredAt(now);
        activeVersion.setEffectiveUntil(now);
        activeVersion.setChangeRationale(changeRationale);
        GlobalReferralPolicyVersionEntity retired = versionRepository.save(activeVersion);

        policy.setCurrentStatus(GlobalPolicyStatus.RETIRED);
        policy.setActiveVersionNumber(null);
        policy.setUpdatedByUserId(userId);
        policyRepository.save(policy);

        recordAudit(policyKey, retired.getVersionNumber(), "RETIRE_POLICY",
                userId, userEmail, "Retired policy version v" + retired.getVersionNumber() + ": " + changeRationale, null);

        log.info("SuperAdmin retired global policy key={} version={}", policyKey, retired.getVersionNumber());
        return toVersionDto(retired);
    }

    // =========================================================================
    // 10. RUNTIME RESOLUTION ENGINE
    // =========================================================================

    @Override
    public Optional<GlobalPolicyVersionDto> resolveEffectivePolicy(String policyKey, LocalDateTime asOf) {
        LocalDateTime timestamp = asOf != null ? asOf : LocalDateTime.now();
        List<GlobalReferralPolicyVersionEntity> effective = versionRepository.findEffectiveVersions(policyKey, timestamp);
        if (effective.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(toVersionDto(effective.get(0)));
    }

    // =========================================================================
    // HELPER METHODS & MAPPERS
    // =========================================================================

    private GlobalReferralPolicyEntity findPolicyOrThrow(String policyKey) {
        return policyRepository.findByPolicyKey(policyKey)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "REF-POL-404", "Global referral policy not found: " + policyKey));
    }

    private void applyDraftUpdates(GlobalReferralPolicyVersionEntity draft, UpdatePolicyDraftRequest req) {
        draft.setChangeRationale(req.getChangeRationale());
        if (req.getCoolingOffPeriodDays() != null) draft.setCoolingOffPeriodDays(req.getCoolingOffPeriodDays());
        if (req.getAttributionWindowDays() != null) draft.setAttributionWindowDays(req.getAttributionWindowDays());
        if (req.getProbationPeriodDays() != null) draft.setProbationPeriodDays(req.getProbationPeriodDays());
        if (req.getAllowExternalSourcers() != null) draft.setAllowExternalSourcers(req.getAllowExternalSourcers());
        if (req.getRequireEmailDomainMatch() != null) draft.setRequireEmailDomainMatch(req.getRequireEmailDomainMatch());
        if (req.getAttributionModel() != null) draft.setAttributionModel(req.getAttributionModel());
        if (req.getMaxCampaignDurationDays() != null) draft.setMaxCampaignDurationDays(req.getMaxCampaignDurationDays());
        if (req.getRequireJobAssociation() != null) draft.setRequireJobAssociation(req.getRequireJobAssociation());

        if (req.getBaseRewardCredits() != null) draft.setBaseRewardCredits(req.getBaseRewardCredits());
        if (req.getInterviewMicroCredits() != null) draft.setInterviewMicroCredits(req.getInterviewMicroCredits());
        if (req.getHiringMilestoneCredits() != null) draft.setHiringMilestoneCredits(req.getHiringMilestoneCredits());
        if (req.getMaxCreditCap() != null) draft.setMaxCreditCap(req.getMaxCreditCap());

        if (req.getRetentionDays() != null) draft.setRetentionDays(req.getRetentionDays());
        if (req.getExpirationDays() != null) draft.setExpirationDays(req.getExpirationDays());
        if (req.getExpirationPolicyType() != null) draft.setExpirationPolicyType(req.getExpirationPolicyType());

        if (req.getEffectiveFrom() != null) draft.setEffectiveFrom(req.getEffectiveFrom());
        if (req.getEffectiveUntil() != null) draft.setEffectiveUntil(req.getEffectiveUntil());
    }

    private GlobalReferralPolicyVersionEntity cloneToNewDraft(
            GlobalReferralPolicyEntity policy,
            GlobalReferralPolicyVersionEntity base,
            int nextVersion,
            UpdatePolicyDraftRequest req) {

        return GlobalReferralPolicyVersionEntity.builder()
                .policy(policy)
                .policyKey(policy.getPolicyKey())
                .versionNumber(nextVersion)
                .status(GlobalPolicyStatus.DRAFT)
                .changeRationale(req.getChangeRationale())
                .coolingOffPeriodDays(req.getCoolingOffPeriodDays() != null ? req.getCoolingOffPeriodDays() : (base != null ? base.getCoolingOffPeriodDays() : 180))
                .attributionWindowDays(req.getAttributionWindowDays() != null ? req.getAttributionWindowDays() : (base != null ? base.getAttributionWindowDays() : 90))
                .probationPeriodDays(req.getProbationPeriodDays() != null ? req.getProbationPeriodDays() : (base != null ? base.getProbationPeriodDays() : 90))
                .allowExternalSourcers(req.getAllowExternalSourcers() != null ? req.getAllowExternalSourcers() : (base != null && Boolean.TRUE.equals(base.getAllowExternalSourcers())))
                .requireEmailDomainMatch(req.getRequireEmailDomainMatch() != null ? req.getRequireEmailDomainMatch() : (base == null || base.getRequireEmailDomainMatch()))
                .attributionModel(req.getAttributionModel() != null ? req.getAttributionModel() : (base != null ? base.getAttributionModel() : "FIRST_TOUCH"))
                .maxCampaignDurationDays(req.getMaxCampaignDurationDays() != null ? req.getMaxCampaignDurationDays() : (base != null ? base.getMaxCampaignDurationDays() : 365))
                .requireJobAssociation(req.getRequireJobAssociation() != null ? req.getRequireJobAssociation() : (base == null || base.getRequireJobAssociation()))
                .baseRewardCredits(req.getBaseRewardCredits() != null ? req.getBaseRewardCredits() : (base != null ? base.getBaseRewardCredits() : BigDecimal.ZERO))
                .interviewMicroCredits(req.getInterviewMicroCredits() != null ? req.getInterviewMicroCredits() : (base != null ? base.getInterviewMicroCredits() : BigDecimal.ZERO))
                .hiringMilestoneCredits(req.getHiringMilestoneCredits() != null ? req.getHiringMilestoneCredits() : (base != null ? base.getHiringMilestoneCredits() : BigDecimal.ZERO))
                .maxCreditCap(req.getMaxCreditCap() != null ? req.getMaxCreditCap() : (base != null ? base.getMaxCreditCap() : null))
                .retentionDays(req.getRetentionDays() != null ? req.getRetentionDays() : (base != null ? base.getRetentionDays() : 90))
                .expirationDays(req.getExpirationDays() != null ? req.getExpirationDays() : (base != null ? base.getExpirationDays() : 365))
                .expirationPolicyType(req.getExpirationPolicyType() != null ? req.getExpirationPolicyType() : (base != null ? base.getExpirationPolicyType() : "DAYS_FROM_AVAILABILITY"))
                .effectiveFrom(req.getEffectiveFrom())
                .effectiveUntil(req.getEffectiveUntil())
                .build();
    }

    private void recordAudit(String policyKey, Integer versionNumber, String action, Long userId, String email, String summary, String diffJson) {
        GlobalReferralPolicyAuditEntity audit = GlobalReferralPolicyAuditEntity.builder()
                .policyKey(policyKey)
                .versionNumber(versionNumber)
                .action(action)
                .operatorUserId(userId)
                .operatorEmail(email)
                .changeSummary(summary)
                .diffJson(diffJson)
                .build();
        auditRepository.save(audit);
    }

    private UserPrincipal extractPrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal) {
            return (UserPrincipal) authentication.getPrincipal();
        }
        return null;
    }

    private GlobalPolicySummaryDto toSummaryDto(GlobalReferralPolicyEntity entity) {
        return GlobalPolicySummaryDto.builder()
                .id(entity.getId())
                .policyKey(entity.getPolicyKey())
                .name(entity.getName())
                .category(entity.getCategory())
                .description(entity.getDescription())
                .activeVersionNumber(entity.getActiveVersionNumber())
                .currentStatus(entity.getCurrentStatus())
                .totalVersions(entity.getVersions() != null ? entity.getVersions().size() : 0)
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private GlobalPolicyVersionDto toVersionDto(GlobalReferralPolicyVersionEntity v) {
        return GlobalPolicyVersionDto.builder()
                .id(v.getId())
                .policyKey(v.getPolicyKey())
                .versionNumber(v.getVersionNumber())
                .status(v.getStatus())
                .changeRationale(v.getChangeRationale())
                .coolingOffPeriodDays(v.getCoolingOffPeriodDays())
                .attributionWindowDays(v.getAttributionWindowDays())
                .probationPeriodDays(v.getProbationPeriodDays())
                .allowExternalSourcers(v.getAllowExternalSourcers())
                .requireEmailDomainMatch(v.getRequireEmailDomainMatch())
                .attributionModel(v.getAttributionModel())
                .maxCampaignDurationDays(v.getMaxCampaignDurationDays())
                .requireJobAssociation(v.getRequireJobAssociation())
                .baseRewardCredits(v.getBaseRewardCredits())
                .interviewMicroCredits(v.getInterviewMicroCredits())
                .hiringMilestoneCredits(v.getHiringMilestoneCredits())
                .maxCreditCap(v.getMaxCreditCap())
                .currencyUnit("HC")
                .retentionDays(v.getRetentionDays())
                .expirationDays(v.getExpirationDays())
                .expirationPolicyType(v.getExpirationPolicyType())
                .effectiveFrom(v.getEffectiveFrom())
                .effectiveUntil(v.getEffectiveUntil())
                .publishedByUserId(v.getPublishedByUserId())
                .publishedAt(v.getPublishedAt())
                .retiredByUserId(v.getRetiredByUserId())
                .retiredAt(v.getRetiredAt())
                .versionChecksum(v.getVersionChecksum())
                .concurrencyVersion(v.getVersion())
                .createdAt(v.getCreatedAt())
                .updatedAt(v.getUpdatedAt())
                .build();
    }

    private PolicyAuditLogDto toAuditDto(GlobalReferralPolicyAuditEntity a) {
        return PolicyAuditLogDto.builder()
                .id(a.getId())
                .policyKey(a.getPolicyKey())
                .versionNumber(a.getVersionNumber())
                .action(a.getAction())
                .operatorUserId(a.getOperatorUserId())
                .operatorEmail(a.getOperatorEmail())
                .changeSummary(a.getChangeSummary())
                .diffJson(a.getDiffJson())
                .createdAt(a.getCreatedAt())
                .build();
    }
}

