package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralBountyEvaluationEntity;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleEntity;
import com.hyrrapp.modules.referral.entity.ReferralBountyRuleVersionEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.service.ReferralAuditService;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralBountyRuleService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralBountyRuleServiceImpl implements ReferralBountyRuleService {

    private final ReferralBountyRuleRepository bountyRuleRepository;
    private final ReferralBountyRuleVersionRepository bountyRuleVersionRepository;
    private final ReferralBountyEvaluationRepository bountyEvaluationRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final JobPostingRepository jobPostingRepository;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralAuditService auditService;

    @Override
    @Transactional
    public ReferralBountyRuleDto createRule(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            CreateBountyRuleRequest request) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        ReferralCampaignEntity campaign = findCampaignOrThrow(campaignId, effectiveCompanyId);
        assertCampaignModifiable(campaign);

        validateBountyAmount(request.getBountyAmount());
        String normalizedCurrency = validateAndNormalizeCurrency(request.getCurrency());
        validateDates(request.getEffectiveStartDate(), request.getEffectiveEndDate());
        validateCampaignCap(campaign, request.getBountyAmount());

        JobPosting job = null;
        if (request.getJobId() != null) {
            job = findAndValidateJob(effectiveCompanyId, request.getJobId());
        }

        BigDecimal normalizedAmount = request.getBountyAmount().setScale(2, RoundingMode.HALF_UP);
        com.hyrrapp.modules.referral.credits.enums.RewardUnitType resolvedUnitType = request.getRewardUnitType() != null
                ? request.getRewardUnitType()
                : com.hyrrapp.modules.referral.credits.enums.RewardUnitType.HIRR_CREDITS;
        BigDecimal normalizedCreditQty = request.getCreditRewardQuantity() != null
                ? request.getCreditRewardQuantity().setScale(2, RoundingMode.HALF_UP)
                : normalizedAmount;

        ReferralBountyRuleEntity rule = ReferralBountyRuleEntity.builder()
                .companyId(effectiveCompanyId)
                .campaignId(campaign.getId())
                .jobId(request.getJobId())
                .ruleName(request.getRuleName().trim())
                .description(request.getDescription())
                .status(BountyRuleStatus.DRAFT)
                .rewardType(request.getRewardType() != null ? request.getRewardType() : BountyRewardType.FIXED_AMOUNT)
                .bountyAmount(normalizedAmount)
                .currency(normalizedCurrency)
                .rewardUnitType(resolvedUnitType)
                .creditRewardQuantity(normalizedCreditQty)
                .targetMilestone(request.getTargetMilestone() != null ? request.getTargetMilestone() : RewardMilestone.CANDIDATE_HIRED)
                .probationDays(request.getProbationDays() != null ? request.getProbationDays() : 90)
                .rulePriority(request.getRulePriority() != null ? request.getRulePriority() : 0)
                .effectiveStartDate(request.getEffectiveStartDate())
                .effectiveEndDate(request.getEffectiveEndDate())
                .conditionsJson(request.getConditionsJson())
                .ruleVersion(1)
                .createdByUserId(principal.getId())
                .updatedByUserId(principal.getId())
                .build();

        ReferralBountyRuleEntity savedRule = bountyRuleRepository.save(rule);

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_BOUNTY_RULE",
                savedRule.getId(),
                null,
                campaign.getId(),
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Created bounty rule '" + savedRule.getRuleName() + "' (v1) in DRAFT status for campaign #" + campaign.getId(),
                null,
                describeRuleState(savedRule),
                "Initial creation of bounty rule",
                null,
                "BOUNTY_RULE_ENGINE",
                Map.of("ruleId", savedRule.getId(), "milestone", savedRule.getTargetMilestone().name(), "amount", savedRule.getBountyAmount())
        );

        return toDto(savedRule, job);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralBountyRuleDto> getRulesForCampaign(
            Authentication authentication,
            Long companyId,
            Long campaignId,
            BountyRuleStatus statusFilter) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        findCampaignOrThrow(campaignId, effectiveCompanyId);

        List<ReferralBountyRuleEntity> rules;
        if (statusFilter != null) {
            rules = bountyRuleRepository.findByCompanyIdAndCampaignIdAndStatusOrderByRulePriorityDescCreatedAtDesc(
                    effectiveCompanyId, campaignId, statusFilter);
        } else {
            rules = bountyRuleRepository.findByCompanyIdAndCampaignIdOrderByRulePriorityDescCreatedAtDesc(
                    effectiveCompanyId, campaignId);
        }

        return rules.stream().map(this::toDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralBountyRuleDto getRuleById(
            Authentication authentication,
            Long companyId,
            Long ruleId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        ReferralBountyRuleEntity rule = findRuleOrThrow(ruleId, effectiveCompanyId);
        return toDto(rule);
    }

    @Override
    @Transactional
    public ReferralBountyRuleDto updateRule(
            Authentication authentication,
            Long companyId,
            Long ruleId,
            UpdateBountyRuleRequest request) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        ReferralBountyRuleEntity rule = findRuleOrThrow(ruleId, effectiveCompanyId);
        if (rule.getStatus() == BountyRuleStatus.ARCHIVED) {
            throw new ReferralDomainException(
                    "REF-BOUNTY-001",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Cannot modify archived bounty rule #" + ruleId
            );
        }

        ReferralCampaignEntity campaign = findCampaignOrThrow(rule.getCampaignId(), effectiveCompanyId);
        assertCampaignModifiable(campaign);

        Map<String, Object> previousState = describeRuleState(rule);

        // If rule is ACTIVE, record an immutable version snapshot before mutation
        if (rule.getStatus() == BountyRuleStatus.ACTIVE) {
            ReferralBountyRuleVersionEntity versionSnapshot = ReferralBountyRuleVersionEntity.builder()
                    .ruleId(rule.getId())
                    .ruleVersion(rule.getRuleVersion())
                    .companyId(rule.getCompanyId())
                    .campaignId(rule.getCampaignId())
                    .jobId(rule.getJobId())
                    .ruleName(rule.getRuleName())
                    .description(rule.getDescription())
                    .rewardType(rule.getRewardType())
                    .bountyAmount(rule.getBountyAmount())
                    .currency(rule.getCurrency())
                    .targetMilestone(rule.getTargetMilestone())
                    .probationDays(rule.getProbationDays())
                    .rulePriority(rule.getRulePriority())
                    .effectiveStartDate(rule.getEffectiveStartDate())
                    .effectiveEndDate(rule.getEffectiveEndDate())
                    .conditionsJson(rule.getConditionsJson())
                    .snapshotReason(request.getChangeReason() != null ? request.getChangeReason() : "Rule modified while ACTIVE")
                    .createdByUserId(principal.getId())
                    .createdAt(LocalDateTime.now())
                    .build();

            bountyRuleVersionRepository.save(versionSnapshot);
            rule.setRuleVersion(rule.getRuleVersion() + 1);
        }

        if (request.getRuleName() != null && !request.getRuleName().trim().isEmpty()) {
            rule.setRuleName(request.getRuleName().trim());
        }
        if (request.getDescription() != null) {
            rule.setDescription(request.getDescription());
        }
        if (request.getRewardType() != null) {
            rule.setRewardType(request.getRewardType());
        }
        if (request.getBountyAmount() != null) {
            validateBountyAmount(request.getBountyAmount());
            validateCampaignCap(campaign, request.getBountyAmount());
            rule.setBountyAmount(request.getBountyAmount().setScale(2, RoundingMode.HALF_UP));
        }
        if (request.getCurrency() != null) {
            rule.setCurrency(validateAndNormalizeCurrency(request.getCurrency()));
        }
        if (request.getRewardUnitType() != null) {
            rule.setRewardUnitType(request.getRewardUnitType());
        }
        if (request.getCreditRewardQuantity() != null) {
            validateBountyAmount(request.getCreditRewardQuantity());
            rule.setCreditRewardQuantity(request.getCreditRewardQuantity().setScale(2, RoundingMode.HALF_UP));
        }
        if (request.getTargetMilestone() != null) {
            rule.setTargetMilestone(request.getTargetMilestone());
        }
        if (request.getJobId() != null) {
            findAndValidateJob(effectiveCompanyId, request.getJobId());
            rule.setJobId(request.getJobId());
        }
        if (request.getProbationDays() != null) {
            rule.setProbationDays(request.getProbationDays());
        }
        if (request.getRulePriority() != null) {
            rule.setRulePriority(request.getRulePriority());
        }
        if (request.getEffectiveStartDate() != null || request.getEffectiveEndDate() != null) {
            LocalDateTime start = request.getEffectiveStartDate() != null ? request.getEffectiveStartDate() : rule.getEffectiveStartDate();
            LocalDateTime end = request.getEffectiveEndDate() != null ? request.getEffectiveEndDate() : rule.getEffectiveEndDate();
            validateDates(start, end);
            rule.setEffectiveStartDate(start);
            rule.setEffectiveEndDate(end);
        }
        if (request.getConditionsJson() != null) {
            rule.setConditionsJson(request.getConditionsJson());
        }

        rule.setUpdatedByUserId(principal.getId());
        ReferralBountyRuleEntity updatedRule = bountyRuleRepository.save(rule);

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_BOUNTY_RULE",
                updatedRule.getId(),
                null,
                campaign.getId(),
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Updated bounty rule #" + updatedRule.getId() + " (v" + updatedRule.getRuleVersion() + ")",
                previousState,
                describeRuleState(updatedRule),
                request.getChangeReason() != null ? request.getChangeReason() : "Bounty rule configuration updated",
                null,
                "BOUNTY_RULE_ENGINE",
                Map.of("ruleId", updatedRule.getId(), "ruleVersion", updatedRule.getRuleVersion())
        );

        return toDto(updatedRule);
    }

    @Override
    @Transactional
    public ReferralBountyRuleDto activateRule(
            Authentication authentication,
            Long companyId,
            Long ruleId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        ReferralBountyRuleEntity rule = findRuleOrThrow(ruleId, effectiveCompanyId);
        if (!rule.getStatus().canTransitionTo(BountyRuleStatus.ACTIVE)) {
            throw new ReferralDomainException(
                    "REF-BOUNTY-002",
                    ReferralErrorCode.INVALID_STATUS_TRANSITION,
                    "Cannot activate bounty rule in status " + rule.getStatus()
            );
        }

        // Conflict check: Ensure no active rule exists for the exact same campaign, jobId, and targetMilestone
        List<ReferralBountyRuleEntity> conflicts = bountyRuleRepository.findConflictingActiveRules(
                effectiveCompanyId,
                rule.getCampaignId(),
                rule.getJobId(),
                rule.getTargetMilestone(),
                rule.getId()
        );

        if (!conflicts.isEmpty()) {
            throw new ReferralValidationException(
                    "Conflict detected: An active rule already exists for target milestone " +
                            rule.getTargetMilestone() +
                            (rule.getJobId() != null ? " and job #" + rule.getJobId() : " (campaign default)") +
                            " in campaign #" + rule.getCampaignId(),
                    Map.of(
                            "targetMilestone", rule.getTargetMilestone().name(),
                            "conflictingRuleId", conflicts.get(0).getId().toString(),
                            "conflictingRuleName", conflicts.get(0).getRuleName()
                    )
            );
        }

        Map<String, Object> previousState = describeRuleState(rule);
        rule.setStatus(BountyRuleStatus.ACTIVE);
        rule.setUpdatedByUserId(principal.getId());
        ReferralBountyRuleEntity savedRule = bountyRuleRepository.save(rule);

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_BOUNTY_RULE",
                savedRule.getId(),
                null,
                rule.getCampaignId(),
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Activated bounty rule #" + savedRule.getId() + " ('" + savedRule.getRuleName() + "')",
                previousState,
                describeRuleState(savedRule),
                "Bounty rule activated for live evaluation",
                null,
                "BOUNTY_RULE_ENGINE",
                Map.of("ruleId", savedRule.getId(), "status", "ACTIVE")
        );

        return toDto(savedRule);
    }

    @Override
    @Transactional
    public ReferralBountyRuleDto deactivateRule(
            Authentication authentication,
            Long companyId,
            Long ruleId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        ReferralBountyRuleEntity rule = findRuleOrThrow(ruleId, effectiveCompanyId);
        if (!rule.getStatus().canTransitionTo(BountyRuleStatus.INACTIVE)) {
            throw new ReferralDomainException(
                    "REF-BOUNTY-003",
                    ReferralErrorCode.INVALID_STATUS_TRANSITION,
                    "Cannot deactivate bounty rule in status " + rule.getStatus()
            );
        }

        Map<String, Object> previousState = describeRuleState(rule);
        rule.setStatus(BountyRuleStatus.INACTIVE);
        rule.setUpdatedByUserId(principal.getId());
        ReferralBountyRuleEntity savedRule = bountyRuleRepository.save(rule);

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_BOUNTY_RULE",
                savedRule.getId(),
                null,
                rule.getCampaignId(),
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Deactivated bounty rule #" + savedRule.getId() + " ('" + savedRule.getRuleName() + "')",
                previousState,
                describeRuleState(savedRule),
                "Bounty rule deactivated",
                null,
                "BOUNTY_RULE_ENGINE",
                Map.of("ruleId", savedRule.getId(), "status", "INACTIVE")
        );

        return toDto(savedRule);
    }

    @Override
    @Transactional
    public ReferralBountyRuleDto archiveRule(
            Authentication authentication,
            Long companyId,
            Long ruleId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        ReferralBountyRuleEntity rule = findRuleOrThrow(ruleId, effectiveCompanyId);
        if (!rule.getStatus().canTransitionTo(BountyRuleStatus.ARCHIVED)) {
            throw new ReferralDomainException(
                    "REF-BOUNTY-004",
                    ReferralErrorCode.INVALID_STATUS_TRANSITION,
                    "Cannot archive bounty rule in status " + rule.getStatus()
            );
        }

        Map<String, Object> previousState = describeRuleState(rule);
        rule.setStatus(BountyRuleStatus.ARCHIVED);
        rule.setUpdatedByUserId(principal.getId());
        ReferralBountyRuleEntity savedRule = bountyRuleRepository.save(rule);

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_CAMPAIGN_UPDATED,
                "REFERRAL_BOUNTY_RULE",
                savedRule.getId(),
                null,
                rule.getCampaignId(),
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Archived bounty rule #" + savedRule.getId() + " ('" + savedRule.getRuleName() + "')",
                previousState,
                describeRuleState(savedRule),
                "Bounty rule archived",
                null,
                "BOUNTY_RULE_ENGINE",
                Map.of("ruleId", savedRule.getId(), "status", "ARCHIVED")
        );

        return toDto(savedRule);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralBountyRuleVersionDto> getRuleVersions(
            Authentication authentication,
            Long companyId,
            Long ruleId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        findRuleOrThrow(ruleId, effectiveCompanyId);

        List<ReferralBountyRuleVersionEntity> versions = bountyRuleVersionRepository.findByRuleIdOrderByRuleVersionDesc(ruleId);
        return versions.stream().map(this::toVersionDto).toList();
    }

    @Override
    @Transactional
    public ReferralRewardEvaluationResultDto evaluateReferralReward(
            Authentication authentication,
            Long companyId,
            ReferralRewardEvaluationRequest request) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_MANAGE);
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().trim().isEmpty()) {
            Optional<ReferralBountyEvaluationEntity> existing = bountyEvaluationRepository
                    .findByIdempotencyKeyAndCompanyId(request.getIdempotencyKey().trim(), effectiveCompanyId);
            if (existing.isPresent()) {
                log.info("Returning cached evaluation result for idempotency key: {}", request.getIdempotencyKey());
                return toEvaluationResultDto(existing.get());
            }
        }

        LocalDateTime evalTime = request.getEventTimestamp() != null ? request.getEventTimestamp() : LocalDateTime.now();

        // Find candidate rules matching milestone, ordered by precedence:
        // 1) Job-specific rule matching jobId
        // 2) Campaign default rule (jobId IS NULL)
        // 3) Rule priority DESC, createdAt DESC
        List<ReferralBountyRuleEntity> candidates = bountyRuleRepository.findCandidateRulesForEvaluation(
                effectiveCompanyId,
                request.getCampaignId(),
                request.getJobId(),
                request.getMilestone()
        );

        // Filter active candidate rules by effective date boundaries
        Optional<ReferralBountyRuleEntity> matchingRule = candidates.stream()
                .filter(r -> (r.getEffectiveStartDate() == null || !r.getEffectiveStartDate().isAfter(evalTime))
                        && (r.getEffectiveEndDate() == null || !r.getEffectiveEndDate().isBefore(evalTime)))
                .findFirst();

        ReferralBountyEvaluationEntity evaluation;

        if (matchingRule.isEmpty()) {
            evaluation = ReferralBountyEvaluationEntity.builder()
                    .companyId(effectiveCompanyId)
                    .referralId(request.getReferralId())
                    .campaignId(request.getCampaignId())
                    .jobId(request.getJobId())
                    .ruleId(null)
                    .ruleVersion(null)
                    .evaluatedMilestone(request.getMilestone())
                    .evaluationOutcome(EligibilityEvaluationOutcome.NOT_ELIGIBLE)
                    .evaluatedAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .currency("USD")
                    .reasonCode("NO_ACTIVE_RULE")
                    .reasonMessage("No active bounty rule configured for milestone " + request.getMilestone() +
                            (request.getJobId() != null ? " and job #" + request.getJobId() : ""))
                    .evidenceJson(request.getEvidenceJson())
                    .idempotencyKey(request.getIdempotencyKey())
                    .evaluatedByUserId(principal.getId())
                    .evaluatedAt(LocalDateTime.now())
                    .build();
        } else {
            ReferralBountyRuleEntity rule = matchingRule.get();
            boolean isJobSpecific = Objects.equals(rule.getJobId(), request.getJobId()) && rule.getJobId() != null;
            String precedenceDesc = isJobSpecific ? "[Job-Specific Override]" : "[Campaign Default]";

            evaluation = ReferralBountyEvaluationEntity.builder()
                    .companyId(effectiveCompanyId)
                    .referralId(request.getReferralId())
                    .campaignId(rule.getCampaignId())
                    .jobId(rule.getJobId() != null ? rule.getJobId() : request.getJobId())
                    .ruleId(rule.getId())
                    .ruleVersion(rule.getRuleVersion())
                    .evaluatedMilestone(request.getMilestone())
                    .evaluationOutcome(EligibilityEvaluationOutcome.ELIGIBLE)
                    .evaluatedAmount(rule.getBountyAmount())
                    .currency(rule.getCurrency())
                    .reasonCode("RULE_EVALUATED_ELIGIBLE")
                    .reasonMessage("Qualified under rule '" + rule.getRuleName() + "' (v" + rule.getRuleVersion() +
                            ") for milestone " + request.getMilestone() + " " + precedenceDesc)
                    .evidenceJson(request.getEvidenceJson())
                    .idempotencyKey(request.getIdempotencyKey())
                    .evaluatedByUserId(principal.getId())
                    .evaluatedAt(LocalDateTime.now())
                    .build();
        }

        ReferralBountyEvaluationEntity savedEvaluation = bountyEvaluationRepository.save(evaluation);

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_ELIGIBILITY_CHANGED,
                "REFERRAL_BOUNTY_EVALUATION",
                savedEvaluation.getId(),
                request.getReferralId(),
                request.getCampaignId(),
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Evaluated referral #" + request.getReferralId() + " for milestone " + request.getMilestone() +
                        ": " + savedEvaluation.getEvaluationOutcome() + " (" + savedEvaluation.getEvaluatedAmount() + " " + savedEvaluation.getCurrency() + ")",
                null,
                Map.of(
                        "evaluationId", savedEvaluation.getId(),
                        "outcome", savedEvaluation.getEvaluationOutcome().name(),
                        "amount", savedEvaluation.getEvaluatedAmount(),
                        "currency", savedEvaluation.getCurrency(),
                        "ruleId", savedEvaluation.getRuleId() != null ? savedEvaluation.getRuleId() : -1
                ),
                request.getEvaluationNotes() != null ? request.getEvaluationNotes() : "Bounty reward eligibility evaluation",
                savedEvaluation.getIdempotencyKey(),
                "BOUNTY_EVALUATION_ENGINE",
                Map.of("milestone", request.getMilestone().name(), "reasonCode", savedEvaluation.getReasonCode())
        );

        return toEvaluationResultDto(savedEvaluation);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReferralRewardEvaluationResultDto> getEvaluationHistory(
            Authentication authentication,
            Long companyId,
            Long referralId) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(authentication, companyId, ReferralPermission.REFERRAL_CAMPAIGN_READ);
        List<ReferralBountyEvaluationEntity> history = bountyEvaluationRepository
                .findByCompanyIdAndReferralIdOrderByEvaluatedAtDesc(effectiveCompanyId, referralId);

        return history.stream().map(this::toEvaluationResultDto).toList();
    }

    // --- Private Helper Methods ---

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authentication required");
        }
        return principal;
    }

    private Long resolveAuthorizedCompanyId(Authentication authentication, Long requestedCompanyId, ReferralPermission permission) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = requestedCompanyId;
        if (effectiveCompanyId == null) {
            effectiveCompanyId = TenantContextHolder.getTenantId();
        }

        if (effectiveCompanyId == null) {
            if (isPlatformAdmin) {
                throw new ReferralValidationException(
                        "Company ID is required for platform admin bounty operations",
                        Map.of("companyId", "Must provide target companyId")
                );
            }
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001",
                    ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                    "No active company tenant context found"
            );
        }

        if (!isPlatformAdmin) {
            tenantIsolationService.resolveTrustedTenantContext(authentication, effectiveCompanyId);
            if (permission != null && !authorizationService.hasCompanyPermission(authentication, permission, effectiveCompanyId)) {
                throw new ReferralAccessDeniedException(
                        "REF-AUTH-001",
                        ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "User lacks permission " + permission.name() + " for company #" + effectiveCompanyId
                );
            }
        }

        return effectiveCompanyId;
    }

    private ReferralCampaignEntity findCampaignOrThrow(Long campaignId, Long companyId) {
        return campaignRepository.findById(campaignId)
                .filter(c -> Objects.equals(c.getCompanyId(), companyId))
                .orElseThrow(() -> new ReferralNotFoundException("Referral campaign not found with ID: " + campaignId));
    }

    private ReferralBountyRuleEntity findRuleOrThrow(Long ruleId, Long companyId) {
        return bountyRuleRepository.findByIdAndCompanyId(ruleId, companyId)
                .orElseThrow(() -> new ReferralNotFoundException("Referral bounty rule not found with ID: " + ruleId));
    }

    private JobPosting findAndValidateJob(Long companyId, Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ReferralNotFoundException("Job posting not found with ID: " + jobId));

        if (!Objects.equals(job.getCompanyId(), companyId)) {
            throw new ReferralAccessDeniedException(
                    "Job posting with ID " + jobId + " does not belong to authorized company #" + companyId
            );
        }

        return job;
    }

    private void assertCampaignModifiable(ReferralCampaignEntity campaign) {
        if (campaign.getStatus() == ReferralCampaignStatus.ARCHIVED || campaign.getStatus() == ReferralCampaignStatus.CANCELLED) {
            throw new ReferralDomainException(
                    "REF-BOUNTY-005",
                    ReferralErrorCode.REFERRAL_POLICY_VIOLATION,
                    "Cannot modify bounty rules for campaign in status " + campaign.getStatus()
            );
        }
    }

    private void validateBountyAmount(BigDecimal amount) {
        if (amount == null) {
            throw new ReferralValidationException("Bounty amount is required", Map.of("bountyAmount", "Cannot be null"));
        }
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new ReferralValidationException("Bounty amount cannot be negative", Map.of("bountyAmount", "Must be >= 0.00"));
        }
    }

    private String validateAndNormalizeCurrency(String currency) {
        if (currency == null || currency.trim().isEmpty()) {
            return "USD";
        }
        String normalized = currency.trim().toUpperCase();
        try {
            Currency.getInstance(normalized);
            return normalized;
        } catch (Exception e) {
            throw new ReferralValidationException(
                    "Invalid ISO-4217 currency code: " + currency,
                    Map.of("currency", "Must be a recognized 3-letter currency code (e.g., USD, EUR, GBP)")
            );
        }
    }

    private void validateDates(LocalDateTime start, LocalDateTime end) {
        if (start != null && end != null && start.isAfter(end)) {
            throw new ReferralValidationException(
                    "Effective start date cannot be after effective end date",
                    Map.of("effectiveStartDate", start.toString(), "effectiveEndDate", end.toString())
            );
        }
    }

    private void validateCampaignCap(ReferralCampaignEntity campaign, BigDecimal amount) {
        if (campaign.getMaxBountyCap() != null && amount != null) {
            if (amount.compareTo(campaign.getMaxBountyCap()) > 0) {
                throw new ReferralValidationException(
                        "Bounty rule amount (" + amount + ") exceeds campaign max bounty cap (" + campaign.getMaxBountyCap() + ")",
                        Map.of("bountyAmount", amount.toString(), "maxBountyCap", campaign.getMaxBountyCap().toString())
                );
            }
        }
    }

    private Map<String, Object> describeRuleState(ReferralBountyRuleEntity rule) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("id", rule.getId());
        state.put("campaignId", rule.getCampaignId());
        state.put("jobId", rule.getJobId());
        state.put("ruleName", rule.getRuleName());
        state.put("status", rule.getStatus().name());
        state.put("rewardType", rule.getRewardType().name());
        state.put("bountyAmount", rule.getBountyAmount());
        state.put("currency", rule.getCurrency());
        state.put("rewardUnitType", rule.getRewardUnitType() != null ? rule.getRewardUnitType().name() : null);
        state.put("creditRewardQuantity", rule.getCreditRewardQuantity());
        state.put("targetMilestone", rule.getTargetMilestone().name());
        state.put("rulePriority", rule.getRulePriority());
        state.put("ruleVersion", rule.getRuleVersion());
        return state;
    }

    private ReferralBountyRuleDto toDto(ReferralBountyRuleEntity entity) {
        JobPosting job = null;
        if (entity.getJobId() != null) {
            job = jobPostingRepository.findById(entity.getJobId()).orElse(null);
        }
        return toDto(entity, job);
    }

    private ReferralBountyRuleDto toDto(ReferralBountyRuleEntity entity, JobPosting job) {
        return ReferralBountyRuleDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .jobId(entity.getJobId())
                .jobTitle(job != null ? job.getTitle() : (entity.getJobId() != null ? "Job #" + entity.getJobId() : null))
                .ruleName(entity.getRuleName())
                .description(entity.getDescription())
                .status(entity.getStatus())
                .rewardType(entity.getRewardType())
                .bountyAmount(entity.getBountyAmount())
                .currency(entity.getCurrency())
                .rewardUnitType(entity.getRewardUnitType())
                .creditRewardQuantity(entity.getCreditRewardQuantity())
                .targetMilestone(entity.getTargetMilestone())
                .probationDays(entity.getProbationDays())
                .rulePriority(entity.getRulePriority())
                .effectiveStartDate(entity.getEffectiveStartDate())
                .effectiveEndDate(entity.getEffectiveEndDate())
                .conditionsJson(entity.getConditionsJson())
                .ruleVersion(entity.getRuleVersion())
                .createdByUserId(entity.getCreatedByUserId())
                .updatedByUserId(entity.getUpdatedByUserId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ReferralBountyRuleVersionDto toVersionDto(ReferralBountyRuleVersionEntity version) {
        return ReferralBountyRuleVersionDto.builder()
                .id(version.getId())
                .ruleId(version.getRuleId())
                .ruleVersion(version.getRuleVersion())
                .companyId(version.getCompanyId())
                .campaignId(version.getCampaignId())
                .jobId(version.getJobId())
                .ruleName(version.getRuleName())
                .description(version.getDescription())
                .rewardType(version.getRewardType())
                .bountyAmount(version.getBountyAmount())
                .currency(version.getCurrency())
                .targetMilestone(version.getTargetMilestone())
                .probationDays(version.getProbationDays())
                .rulePriority(version.getRulePriority())
                .effectiveStartDate(version.getEffectiveStartDate())
                .effectiveEndDate(version.getEffectiveEndDate())
                .conditionsJson(version.getConditionsJson())
                .snapshotReason(version.getSnapshotReason())
                .createdByUserId(version.getCreatedByUserId())
                .createdAt(version.getCreatedAt())
                .build();
    }

    private ReferralRewardEvaluationResultDto toEvaluationResultDto(ReferralBountyEvaluationEntity entity) {
        return ReferralRewardEvaluationResultDto.builder()
                .evaluationId(entity.getId())
                .referralId(entity.getReferralId())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .jobId(entity.getJobId())
                .ruleId(entity.getRuleId())
                .ruleVersion(entity.getRuleVersion())
                .evaluatedMilestone(entity.getEvaluatedMilestone())
                .outcome(entity.getEvaluationOutcome())
                .evaluatedAmount(entity.getEvaluatedAmount())
                .currency(entity.getCurrency())
                .reasonCode(entity.getReasonCode())
                .reasonMessage(entity.getReasonMessage())
                .idempotencyKey(entity.getIdempotencyKey())
                .evidenceJson(entity.getEvidenceJson())
                .evaluatedAt(entity.getEvaluatedAt())
                .build();
    }
}
