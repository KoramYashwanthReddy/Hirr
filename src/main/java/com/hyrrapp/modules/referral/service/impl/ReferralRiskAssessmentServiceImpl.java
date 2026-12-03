package com.hyrrapp.modules.referral.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.*;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralRiskAssessmentServiceImpl implements ReferralRiskAssessmentService {

    private final ReferralRiskAssessmentRepository riskAssessmentRepository;
    private final ReferralRiskFindingRepository riskFindingRepository;
    private final ReferralRiskRuleRepository riskRuleRepository;
    private final ReferralRiskPolicyVersionRepository riskPolicyRepository;
    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralCampaignRepository referralCampaignRepository;
    private final ReferralAttributionConflictRepository attributionConflictRepository;
    private final ReferralAttributionRepository attributionRepository;
    private final ReferralShareInteractionRepository shareInteractionRepository;
    private final ReferralIdentityEvaluationRepository identityEvaluationRepository;
    private final ReferralAuthorizationService authorizationService;
    private final ReferralTenantIsolationService tenantIsolationService;
    private final ReferralAuditService auditService;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.application.repository.JobApplicationRepository> jobApplicationRepoProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.duplicate.repository.DuplicateMatchRepository> duplicateMatchRepoProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.screening.repository.EmailDomainClassificationRepository> domainClassificationRepoProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.screening.repository.AccountScreeningCaseRepository> screeningCaseRepoProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.auth.repository.UserRepository> userRepoProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.velocity.repository.ReferralVelocityEventRepository> velocityEventRepoProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.anomaly.repository.ReferralAnomalyFindingRepository> anomalyFindingRepoProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.fraudring.repository.FraudRingClusterMemberRepository> fraudRingMemberRepoProvider;

    // =========================================================================
    // 1. ASSESS REFERRAL RISK
    // =========================================================================

    @Override
    @Transactional
    public ReferralRiskAssessmentDto assessReferralRisk(
            Authentication authentication, Long companyId, Long referralId, AssessReferralRiskRequest request) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_EVALUATE);

        // Check idempotency if key supplied
        if (request != null && request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<ReferralRiskAssessmentEntity> existing = riskAssessmentRepository
                    .findByIdempotencyKeyAndCompanyId(request.getIdempotencyKey().trim(), effectiveCompanyId);
            if (existing.isPresent()) {
                log.info("Returning existing idempotent risk assessment #{} for key '{}'",
                        existing.get().getAssessmentReference(), request.getIdempotencyKey());
                return toDto(existing.get(), true);
            }
        }

        // Authoritative referral loading
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(referralId)
                .filter(s -> Objects.equals(s.getCompanyId(), effectiveCompanyId))
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Referral submission #" + referralId + " not found for company #" + effectiveCompanyId));

        // Load active scoring policy
        ReferralRiskPolicyVersionEntity policy = riskPolicyRepository
                .findFirstByStatusOrderByEffectiveFromDesc("PUBLISHED")
                .orElseGet(this::createFallbackPolicy);

        // Load active rules
        List<ReferralRiskRuleEntity> activeRules = riskRuleRepository.findByEnabledTrueOrderByWeightDesc();
        if (activeRules.isEmpty()) {
            activeRules = getBootstrapRules();
        }

        // Evaluate evidence and generate findings
        List<ReferralRiskFindingEntity> findings = new ArrayList<>();
        boolean missingEssentialEvidence = (submission.getCandidateEmail() == null || submission.getCandidateEmail().isBlank());

        if (!missingEssentialEvidence) {
            evaluateRules(submission, activeRules, findings);
        }

        // Deterministic score calculation
        int rawScore = 0;
        boolean hasHighSeverity = false;

        for (ReferralRiskFindingEntity f : findings) {
            rawScore += f.getScoreContribution();
            if (f.getFindingSeverity() == RiskSeverity.HIGH || f.getFindingSeverity() == RiskSeverity.CRITICAL) {
                hasHighSeverity = true;
            }
        }

        int maxScore = policy.getMaxPermittedScore() != null ? policy.getMaxPermittedScore() : 100;
        int clampedScore = Math.max(0, Math.min(rawScore, maxScore));

        RiskCategory category;
        RiskRecommendedAction action;
        boolean requiresReview;

        if (missingEssentialEvidence) {
            category = RiskCategory.INSUFFICIENT_DATA;
            action = RiskRecommendedAction.REQUIRE_REVIEW;
            requiresReview = true;
            clampedScore = 0;
        } else if (clampedScore <= policy.getLowThreshold()) {
            category = RiskCategory.LOW;
            action = RiskRecommendedAction.ALLOW;
            requiresReview = hasHighSeverity;
        } else if (clampedScore <= policy.getMediumThreshold()) {
            category = RiskCategory.MEDIUM;
            action = RiskRecommendedAction.MONITOR;
            requiresReview = hasHighSeverity;
        } else if (clampedScore <= policy.getHighThreshold()) {
            category = RiskCategory.HIGH;
            action = RiskRecommendedAction.REQUIRE_REVIEW;
            requiresReview = true;
        } else {
            category = RiskCategory.CRITICAL;
            action = RiskRecommendedAction.REQUIRE_REVIEW;
            requiresReview = true;
        }

        String explanationSummary = buildExplanationSummary(category, clampedScore, findings, missingEssentialEvidence);
        String assessmentRef = "RRA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        ReferralRiskAssessmentEntity assessment = ReferralRiskAssessmentEntity.builder()
                .assessmentReference(assessmentRef)
                .companyId(effectiveCompanyId)
                .referralId(submission.getId())
                .campaignId(submission.getCampaignId())
                .activityType(request != null && request.getActivityType() != null ? request.getActivityType() : "REFERRAL_SUBMISSION")
                .activityReference(request != null && request.getActivityReference() != null ? request.getActivityReference() : "SUB-" + submission.getId())
                .assessmentStatus(RiskAssessmentStatus.COMPLETED)
                .riskScore(clampedScore)
                .riskCategory(category)
                .recommendedAction(action)
                .requiresHumanReview(requiresReview)
                .ruleSetVersion("v" + activeRules.size() + ".0")
                .scoringPolicyVersion(policy.getPolicyCode())
                .algorithmVersion(policy.getAlgorithmVersion())
                .explanationSummary(explanationSummary)
                .idempotencyKey(request != null && request.getIdempotencyKey() != null ? request.getIdempotencyKey().trim() : null)
                .assessedByUserId(principal.getId())
                .assessedAt(LocalDateTime.now())
                .findings(new ArrayList<>())
                .build();

        for (ReferralRiskFindingEntity f : findings) {
            f.setAssessment(assessment);
            assessment.getFindings().add(f);
        }

        ReferralRiskAssessmentEntity saved = riskAssessmentRepository.save(assessment);

        // Audit Trail
        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_RISK_ASSESSED,
                "REFERRAL_RISK_ASSESSMENT",
                saved.getId(),
                submission.getId(),
                submission.getCampaignId(),
                effectiveCompanyId,
                ReferralAuditOutcome.SUCCESS,
                "Referral #" + submission.getId() + " risk assessed: score=" + clampedScore + ", category=" + category + ", action=" + action,
                null,
                Map.of(
                        "assessmentReference", assessmentRef,
                        "riskScore", clampedScore,
                        "riskCategory", category.name(),
                        "recommendedAction", action.name(),
                        "requiresHumanReview", requiresReview,
                        "findingsCount", findings.size()
                ),
                null,
                request != null ? request.getIdempotencyKey() : null,
                "ReferralRiskAssessmentService",
                Map.of(
                        "submissionId", submission.getId(),
                        "assessedBy", principal.getEmail()
                )
        );

        log.info("Completed risk assessment {} for referral #{} (Company #{}, Score: {}, Category: {})",
                assessmentRef, submission.getId(), effectiveCompanyId, clampedScore, category);

        return toDto(saved, true);
    }

    // =========================================================================
    // 2. RETRIEVE RISK ASSESSMENTS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public ReferralRiskAssessmentDto getLatestAssessment(Authentication authentication, Long companyId, Long referralId) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ);

        return riskAssessmentRepository
                .findFirstByCompanyIdAndReferralIdOrderByAssessedAtDesc(effectiveCompanyId, referralId)
                .map(a -> toDto(a, true))
                .orElseThrow(() -> new ReferralNotFoundException(
                        "No risk assessment found for referral #" + referralId + " in company #" + effectiveCompanyId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralRiskAssessmentDto> getAssessmentHistory(
            Authentication authentication, Long companyId, Long referralId, Pageable pageable) {

        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ);

        return riskAssessmentRepository
                .findByCompanyIdAndReferralIdOrderByAssessedAtDesc(effectiveCompanyId, referralId, pageable)
                .map(a -> toDto(a, false));
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralRiskAssessmentDto getAssessmentDetails(Authentication authentication, Long companyId, Long assessmentId) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ);

        ReferralRiskAssessmentEntity assessment = riskAssessmentRepository.findByIdAndCompanyId(assessmentId, effectiveCompanyId)
                .orElseThrow(() -> new ReferralNotFoundException(
                        "Risk assessment #" + assessmentId + " not found for company #" + effectiveCompanyId));

        return toDto(assessment, true);
    }

    // =========================================================================
    // 3. COMPANY RISK SUMMARY METRICS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public ReferralRiskSummaryDto getCompanyRiskSummary(Authentication authentication, Long companyId) {
        Long effectiveCompanyId = resolveAuthorizedCompanyId(
                authentication, companyId, ReferralPermission.REFERRAL_PIPELINE_COMPANY_READ);

        long total = riskAssessmentRepository.countByCompanyId(effectiveCompanyId);
        long reviewCount = riskAssessmentRepository.countByCompanyIdAndRequiresHumanReviewTrue(effectiveCompanyId);
        long failedCount = riskAssessmentRepository.countByCompanyIdAndAssessmentStatus(effectiveCompanyId, RiskAssessmentStatus.FAILED);

        Map<String, Long> distribution = new LinkedHashMap<>();
        for (RiskCategory cat : RiskCategory.values()) {
            distribution.put(cat.name(), riskAssessmentRepository.countByCompanyIdAndRiskCategory(effectiveCompanyId, cat));
        }

        ReferralRiskPolicyVersionEntity policy = riskPolicyRepository
                .findFirstByStatusOrderByEffectiveFromDesc("PUBLISHED")
                .orElseGet(this::createFallbackPolicy);

        return ReferralRiskSummaryDto.builder()
                .companyId(effectiveCompanyId)
                .totalAssessedReferrals(total)
                .requiresReviewCount(reviewCount)
                .failedAssessmentsCount(failedCount)
                .categoryDistribution(distribution)
                .averageRiskScore(calculateAverageScore(effectiveCompanyId, total))
                .scoringPolicyVersion(policy.getPolicyCode())
                .build();
    }

    // =========================================================================
    // 4. RISK RULE MANAGEMENT
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<ReferralRiskRuleDto> getRiskRules(
            Authentication authentication, RiskRuleCategory category, Boolean enabledOnly) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;
        if (!isPlatformAdmin && !authorizationService.hasPermission(authentication, ReferralPermission.REFERRAL_ADMINISTRATION_READ)) {
            throw new ReferralAccessDeniedException(
                    "REF-AUTH-001", ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(), "Platform administration rights required to view risk rules.");
        }

        List<ReferralRiskRuleEntity> rules;
        if (category != null && Boolean.TRUE.equals(enabledOnly)) {
            rules = riskRuleRepository.findByCategoryAndEnabledTrue(category);
        } else if (Boolean.TRUE.equals(enabledOnly)) {
            rules = riskRuleRepository.findByEnabledTrueOrderByWeightDesc();
        } else {
            rules = riskRuleRepository.findAllByOrderByCategoryAscWeightDesc();
        }

        return rules.stream().map(this::toRuleDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ReferralRiskRuleDto updateRiskRule(
            Authentication authentication, Long ruleId, UpdateRiskRuleRequest request) {

        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;
        if (!isPlatformAdmin && !authorizationService.hasPermission(authentication, ReferralPermission.REFERRAL_ADMINISTRATION_MANAGE)) {
            throw new ReferralAccessDeniedException(
                    "REF-AUTH-001", ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(), "Platform administration rights required to modify risk rules.");
        }

        ReferralRiskRuleEntity rule = riskRuleRepository.findById(ruleId)
                .orElseThrow(() -> new ReferralNotFoundException("Risk rule #" + ruleId + " not found."));

        if (request.getWeight() != null) {
            if (request.getWeight() < 1 || request.getWeight() > 100) {
                throw new ReferralValidationException("Weight must be between 1 and 100.");
            }
            rule.setWeight(request.getWeight());
        }

        if (request.getSeverity() != null) {
            rule.setSeverity(request.getSeverity());
        }

        if (request.getEnabled() != null) {
            rule.setEnabled(request.getEnabled());
        }

        if (request.getRuleName() != null && !request.getRuleName().isBlank()) {
            rule.setRuleName(request.getRuleName().trim());
        }

        if (request.getDescription() != null) {
            rule.setDescription(request.getDescription().trim());
        }

        rule.setRuleVersion(rule.getRuleVersion() + 1);
        ReferralRiskRuleEntity updated = riskRuleRepository.save(rule);

        auditService.recordEvent(
                authentication,
                ReferralAuditEventType.REFERRAL_RISK_RULE_UPDATED,
                "REFERRAL_RISK_RULE",
                updated.getId(),
                null,
                null,
                null,
                ReferralAuditOutcome.SUCCESS,
                "Risk rule '" + updated.getRuleCode() + "' updated: weight=" + updated.getWeight() + ", severity=" + updated.getSeverity() + ", enabled=" + updated.getEnabled(),
                null,
                Map.of("ruleCode", updated.getRuleCode(), "weight", updated.getWeight(), "severity", updated.getSeverity().name(), "enabled", updated.getEnabled()),
                request.getReason() != null ? request.getReason() : "Administrative rule adjustment",
                null,
                "ReferralRiskAssessmentService",
                Map.of("updatedBy", principal.getEmail())
        );

        return toRuleDto(updated);
    }

    // =========================================================================
    // 5. PRIVATE EVIDENCE EVALUATORS
    // =========================================================================

    private void evaluateRules(
            ReferralSubmissionEntity submission,
            List<ReferralRiskRuleEntity> activeRules,
            List<ReferralRiskFindingEntity> findings) {

        for (ReferralRiskRuleEntity rule : activeRules) {
            switch (rule.getRuleCode()) {
                case "ATTR_CONFLICT_UNRESOLVED" -> evaluateUnresolvedAttributionConflict(submission, rule, findings);
                case "ATTR_CONFLICT_OVERRULED" -> evaluateOverruledAttributionConflict(submission, rule, findings);
                case "CAMPAIGN_NOT_APPROVED_ACTIVITY" -> evaluateCampaignGovernance(submission, rule, findings);
                case "UNLINKED_ATTRIBUTION_LINEAGE" -> evaluateAttributionLineage(submission, rule, findings);
                case "COOLING_OFF_SUSPICION" -> evaluateCoolingOffSuspicion(submission, rule, findings);
                case "MULTI_CHANNEL_BURST_CLAIMS" -> evaluateMultiChannelInteractions(submission, rule, findings);
                case "IDENTITY_DIRECT_SELF_REFERRAL", "REFERRER_SELF_SUBMISSION_ATTEMPT" -> evaluateIdentityDirectSelfReferral(submission, rule, findings);
                case "IDENTITY_VERIFIED_CONTACT_OVERLAP" -> evaluateIdentityVerifiedContactOverlap(submission, rule, findings);
                case "IDENTITY_UNVERIFIED_CONTACT_OVERLAP" -> evaluateIdentityUnverifiedContactOverlap(submission, rule, findings);
                case "DUPLICATE_ACTIVE_APPLICATION" -> evaluateDuplicateActiveApplication(submission, rule, findings);
                case "DUPLICATE_RESUME_CONTENT_COLLISION" -> evaluateDuplicateResumeCollision(submission, rule, findings);
                case "DUPLICATE_CANDIDATE_PROFILE_MATCH" -> evaluateDuplicateCandidateMatch(submission, rule, findings);
                case "DISPOSABLE_EMAIL_DOMAIN" -> evaluateDisposableEmailDomain(submission, rule, findings);
                case "SUSPICIOUS_UNVERIFIED_ACCOUNT" -> evaluateSuspiciousUnverifiedAccount(submission, rule, findings);
                case "SUSPICIOUS_ACCOUNT_PROFILE_INCONSISTENCY" -> evaluateSuspiciousAccountProfileInconsistency(submission, rule, findings);
                case "REFERRAL_BURST_VELOCITY_EXCEEDED" -> evaluateBurstVelocity(submission, rule, findings);
                case "RAPID_CLAIM_ATTEMPTS_EXCEEDED" -> evaluateRapidClaims(submission, rule, findings);
                case "REPEATED_FAILED_OPERATIONS_EXCEEDED" -> evaluateFailedOperations(submission, rule, findings);
                case "DEVICE_NETWORK_ANOMALY_DETECTED" -> evaluateDeviceNetworkAnomaly(submission, rule, findings);
                case "RAPID_CONTEXT_SWITCHING" -> evaluateRapidContextSwitching(submission, rule, findings);
                case "SHARED_DEVICE_SUSPICION" -> evaluateSharedDeviceSuspicion(submission, rule, findings);
                case "FRAUD_RING_SUSPICION" -> evaluateFraudRingSuspicion(submission, rule, findings);
                case "COORDINATED_CLUSTER_DETECTED" -> evaluateCoordinatedClusterDetected(submission, rule, findings);
                case "RECIPROCAL_REFERRAL_LOOP" -> evaluateReciprocalReferralLoop(submission, rule, findings);
                default -> log.debug("Rule code {} has no custom evaluator; skipped", rule.getRuleCode());
            }
        }
    }

    private void evaluateUnresolvedAttributionConflict(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {

        List<ReferralAttributionConflictEntity> conflicts = new ArrayList<>();
        if (submission.getCandidateEmail() != null) {
            conflicts.addAll(attributionConflictRepository.findByCompanyIdAndCandidateEmail(
                    submission.getCompanyId(), submission.getCandidateEmail()));
        }
        if (submission.getCandidateUserId() != null) {
            conflicts.addAll(attributionConflictRepository.findByCompanyIdAndCandidateUserId(
                    submission.getCompanyId(), submission.getCandidateUserId()));
        }

        boolean hasUnresolved = conflicts.stream().anyMatch(c ->
                c.getStatus() == ConflictStatus.DETECTED || c.getStatus() == ConflictStatus.PENDING_REVIEW);

        if (hasUnresolved) {
            findings.add(ReferralRiskFindingEntity.builder()
                    .ruleCode(rule.getRuleCode())
                    .ruleVersion(rule.getRuleVersion())
                    .findingSeverity(rule.getSeverity())
                    .scoreContribution(rule.getWeight())
                    .reasonCode("UNRESOLVED_ATTRIBUTION_CONFLICT")
                    .title("Unresolved Attribution Dispute")
                    .explanation("The referred candidate or submission currently has one or more competing attribution claims in DETECTED or PENDING_REVIEW state.")
                    .evidenceReference("CandidateEmail:" + submission.getCandidateEmail())
                    .evidenceMetadata("{\"conflictsCount\":" + conflicts.size() + "}")
                    .evidenceTimestamp(LocalDateTime.now())
                    .build());
        }
    }

    private void evaluateOverruledAttributionConflict(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {

        List<ReferralAttributionConflictEntity> conflicts = new ArrayList<>();
        if (submission.getCandidateEmail() != null) {
            conflicts.addAll(attributionConflictRepository.findByCompanyIdAndCandidateEmail(
                    submission.getCompanyId(), submission.getCandidateEmail()));
        }
        if (submission.getCandidateUserId() != null) {
            conflicts.addAll(attributionConflictRepository.findByCompanyIdAndCandidateUserId(
                    submission.getCompanyId(), submission.getCandidateUserId()));
        }

        boolean hasOverruled = conflicts.stream().anyMatch(c ->
                c.getResolutionDecision() == ConflictResolutionDecision.DISMISS_INVALID ||
                c.getResolutionDecision() == ConflictResolutionDecision.SPLIT_CREDIT_DECLINED);

        if (hasOverruled) {
            findings.add(ReferralRiskFindingEntity.builder()
                    .ruleCode(rule.getRuleCode())
                    .ruleVersion(rule.getRuleVersion())
                    .findingSeverity(rule.getSeverity())
                    .scoreContribution(rule.getWeight())
                    .reasonCode("OVERRULED_ATTRIBUTION_CLAIM")
                    .title("Disputed Attribution History")
                    .explanation("Candidate or job referral has prior attribution claims that were formally dismissed as invalid or declined.")
                    .evidenceReference("CandidateEmail:" + submission.getCandidateEmail())
                    .evidenceMetadata("{\"conflictsEvaluated\":" + conflicts.size() + "}")
                    .evidenceTimestamp(LocalDateTime.now())
                    .build());
        }
    }

    private void evaluateCampaignGovernance(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {

        if (submission.getCampaignId() != null) {
            Optional<ReferralCampaignEntity> campaignOpt = referralCampaignRepository.findById(submission.getCampaignId());
            if (campaignOpt.isEmpty() ||
                campaignOpt.get().getStatus() == ReferralCampaignStatus.DRAFT ||
                campaignOpt.get().getStatus() == ReferralCampaignStatus.PENDING_APPROVAL ||
                campaignOpt.get().getStatus() == ReferralCampaignStatus.REJECTED ||
                campaignOpt.get().getStatus() == ReferralCampaignStatus.CANCELLED) {

                String statusName = campaignOpt.map(c -> c.getStatus().name()).orElse("UNKNOWN");
                findings.add(ReferralRiskFindingEntity.builder()
                        .ruleCode(rule.getRuleCode())
                        .ruleVersion(rule.getRuleVersion())
                        .findingSeverity(rule.getSeverity())
                        .scoreContribution(rule.getWeight())
                        .reasonCode("UNAPPROVED_CAMPAIGN_OPERATION")
                        .title("Unapproved Campaign Activity")
                        .explanation("Referral activity originated from campaign #" + submission.getCampaignId() + " which is currently in state '" + statusName + "'.")
                        .evidenceReference("CampaignId:" + submission.getCampaignId())
                        .evidenceMetadata("{\"campaignStatus\":\"" + statusName + "\"}")
                        .evidenceTimestamp(LocalDateTime.now())
                        .build());
            }
        }
    }

    private void evaluateAttributionLineage(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {

        boolean missingLink = (submission.getReferralLinkId() == null);
        boolean missingAttribution = false;

        if (submission.getCandidateEmail() != null) {
            List<ReferralAttributionEntity> attributions = attributionRepository
                    .findByCompanyIdAndCandidateEmail(submission.getCompanyId(), submission.getCandidateEmail());
            missingAttribution = attributions.isEmpty();
        }

        if (missingLink || missingAttribution) {
            findings.add(ReferralRiskFindingEntity.builder()
                    .ruleCode(rule.getRuleCode())
                    .ruleVersion(rule.getRuleVersion())
                    .findingSeverity(rule.getSeverity())
                    .scoreContribution(rule.getWeight())
                    .reasonCode("MISSING_ATTRIBUTION_LINEAGE")
                    .title("Missing Attribution Lineage")
                    .explanation("Submission lacks authoritative referral token link or first-touch attribution ledger record.")
                    .evidenceReference("ReferralSubmissionId:" + submission.getId())
                    .evidenceMetadata("{\"missingLink\":" + missingLink + ",\"missingAttribution\":" + missingAttribution + "}")
                    .evidenceTimestamp(LocalDateTime.now())
                    .build());
        }
    }

    private void evaluateCoolingOffSuspicion(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {

        if (submission.getCandidateEmail() != null && submission.getSubmittedAt() != null) {
            LocalDateTime coolingThreshold = submission.getSubmittedAt().minusDays(180);
            List<ReferralSubmissionEntity> priorSubmissions = referralSubmissionRepository
                    .findByCompanyIdAndCandidateEmail(submission.getCompanyId(), submission.getCandidateEmail())
                    .stream()
                    .filter(s -> !Objects.equals(s.getId(), submission.getId()) &&
                                 s.getSubmittedAt() != null &&
                                 s.getSubmittedAt().isAfter(coolingThreshold) &&
                                 s.getSubmittedAt().isBefore(submission.getSubmittedAt()))
                    .toList();

            if (!priorSubmissions.isEmpty()) {
                findings.add(ReferralRiskFindingEntity.builder()
                        .ruleCode(rule.getRuleCode())
                        .ruleVersion(rule.getRuleVersion())
                        .findingSeverity(rule.getSeverity())
                        .scoreContribution(rule.getWeight())
                        .reasonCode("COOLING_OFF_PROXIMITY")
                        .title("Cooling-Off Window Proximity")
                        .explanation("Candidate was previously submitted " + priorSubmissions.size() + " time(s) for this company within the 180-day cooling-off window.")
                        .evidenceReference("PriorSubmissionCount:" + priorSubmissions.size())
                        .evidenceMetadata("{\"priorSubmissionIds\":" + priorSubmissions.stream().map(ReferralSubmissionEntity::getId).toList() + "}")
                        .evidenceTimestamp(LocalDateTime.now())
                        .build());
            }
        }
    }

    private void evaluateMultiChannelInteractions(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {

        if (submission.getCampaignId() != null) {
            long interactionCount = shareInteractionRepository.countByCompanyIdAndCampaignId(
                    submission.getCompanyId(), submission.getCampaignId());

            if (interactionCount > 15) {
                findings.add(ReferralRiskFindingEntity.builder()
                        .ruleCode(rule.getRuleCode())
                        .ruleVersion(rule.getRuleVersion())
                        .findingSeverity(rule.getSeverity())
                        .scoreContribution(rule.getWeight())
                        .reasonCode("MULTI_CHANNEL_BURST")
                        .title("Multi-Channel Interaction Burst")
                        .explanation("Unusual concentration of " + interactionCount + " share interactions detected on the referral campaign.")
                        .evidenceReference("CampaignId:" + submission.getCampaignId())
                        .evidenceMetadata("{\"interactionCount\":" + interactionCount + "}")
                        .evidenceTimestamp(LocalDateTime.now())
                        .build());
            }
        }
    }

    private void evaluateIdentityDirectSelfReferral(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {

        boolean isDirect = submission.getCandidateUserId() != null && submission.getReferrerUserId().equals(submission.getCandidateUserId());
        if (!isDirect && identityEvaluationRepository != null) {
            Optional<ReferralIdentityEvaluationEntity> eval = identityEvaluationRepository.findFirstByReferralIdOrderByEvaluatedAtDesc(submission.getId());
            if (eval.isPresent() && Boolean.TRUE.equals(eval.get().getIsSelfReferral())) {
                isDirect = true;
            }
        }

        if (isDirect) {
            findings.add(ReferralRiskFindingEntity.builder()
                    .ruleCode(rule.getRuleCode())
                    .ruleVersion(rule.getRuleVersion())
                    .findingSeverity(rule.getSeverity())
                    .scoreContribution(rule.getWeight())
                    .reasonCode("DIRECT_SELF_REFERRAL_DETECTED")
                    .title("Direct Self-Referral Detected")
                    .explanation("Referrer account and candidate submission share identical verified identity records or user identifiers.")
                    .evidenceReference("ReferrerUserId:" + submission.getReferrerUserId())
                    .evidenceMetadata("{\"candidateUserId\":" + submission.getCandidateUserId() + "}")
                    .evidenceTimestamp(LocalDateTime.now())
                    .build());
        }
    }

    private void evaluateIdentityVerifiedContactOverlap(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {

        if (identityEvaluationRepository != null) {
            Optional<ReferralIdentityEvaluationEntity> eval = identityEvaluationRepository.findFirstByReferralIdOrderByEvaluatedAtDesc(submission.getId());
            if (eval.isPresent() && (eval.get().getPrimaryRelationship() == IdentityRelationshipType.SAME_VERIFIED_EMAIL
                    || eval.get().getPrimaryRelationship() == IdentityRelationshipType.SAME_VERIFIED_PHONE)) {
                findings.add(ReferralRiskFindingEntity.builder()
                        .ruleCode(rule.getRuleCode())
                        .ruleVersion(rule.getRuleVersion())
                        .findingSeverity(rule.getSeverity())
                        .scoreContribution(rule.getWeight())
                        .reasonCode("VERIFIED_CONTACT_OVERLAP")
                        .title("Verified Contact Identity Overlap")
                        .explanation("Referrer and candidate share an authoritatively verified communication channel.")
                        .evidenceReference("Relationship:" + eval.get().getPrimaryRelationship())
                        .evidenceMetadata("{\"evaluationRef\":\"" + eval.get().getEvaluationReference() + "\"}")
                        .evidenceTimestamp(LocalDateTime.now())
                        .build());
            }
        }
    }

    private void evaluateIdentityUnverifiedContactOverlap(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {

        if (identityEvaluationRepository != null) {
            Optional<ReferralIdentityEvaluationEntity> eval = identityEvaluationRepository.findFirstByReferralIdOrderByEvaluatedAtDesc(submission.getId());
            if (eval.isPresent() && eval.get().getPrimaryRelationship() == IdentityRelationshipType.POTENTIAL_IDENTITY_OVERLAP) {
                findings.add(ReferralRiskFindingEntity.builder()
                        .ruleCode(rule.getRuleCode())
                        .ruleVersion(rule.getRuleVersion())
                        .findingSeverity(rule.getSeverity())
                        .scoreContribution(rule.getWeight())
                        .reasonCode("UNVERIFIED_CONTACT_OVERLAP")
                        .title("Unverified Contact Overlap")
                        .explanation("Potential identity overlap observed on self-reported contact information.")
                        .evidenceReference("EvaluationId:" + eval.get().getId())
                        .evidenceMetadata("{\"evaluationRef\":\"" + eval.get().getEvaluationReference() + "\"}")
                        .evidenceTimestamp(LocalDateTime.now())
                        .build());
            }
        }
    }

    private void evaluateDuplicateActiveApplication(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (submission.getCandidateUserId() != null && submission.getJobId() != null && jobApplicationRepoProvider != null) {
            var jobAppRepo = jobApplicationRepoProvider.getIfAvailable();
            if (jobAppRepo != null) {
                var existing = jobAppRepo.findByJobIdAndUserIdOrderByCreatedAtDesc(submission.getJobId(), submission.getCandidateUserId());
                boolean hasActive = existing.stream().anyMatch(a -> a.getStatus() != null && a.getStatus().isActive());
                if (hasActive) {
                    findings.add(ReferralRiskFindingEntity.builder()
                            .ruleCode(rule.getRuleCode())
                            .ruleVersion(rule.getRuleVersion())
                            .findingSeverity(rule.getSeverity())
                            .scoreContribution(rule.getWeight())
                            .reasonCode("DUPLICATE_ACTIVE_APPLICATION")
                            .title("Duplicate Active Job Application")
                            .explanation("The referred candidate already has an active, concurrent application for the specified job posting.")
                            .evidenceReference("JobId:" + submission.getJobId() + ",CandidateId:" + submission.getCandidateUserId())
                            .evidenceMetadata("{\"activeApplicationsCount\":1}")
                            .evidenceTimestamp(LocalDateTime.now())
                            .build());
                }
            }
        }
    }

    private void evaluateDuplicateResumeCollision(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (submission.getCandidateUserId() != null && duplicateMatchRepoProvider != null) {
            var matchRepo = duplicateMatchRepoProvider.getIfAvailable();
            if (matchRepo != null) {
                var matches = matchRepo.findBySourceRecordTypeAndSourceRecordId(
                        com.hyrrapp.modules.duplicate.model.DuplicateSubjectType.RESUME, submission.getCandidateUserId());
                boolean hasCollision = matches.stream().anyMatch(m ->
                        m.getMatchCategory() == com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory.EXACT_RESUME_FINGERPRINT
                                || m.getMatchCategory() == com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory.HIGH_RESUME_SIMILARITY);
                if (hasCollision) {
                    findings.add(ReferralRiskFindingEntity.builder()
                            .ruleCode(rule.getRuleCode())
                            .ruleVersion(rule.getRuleVersion())
                            .findingSeverity(rule.getSeverity())
                            .scoreContribution(rule.getWeight())
                            .reasonCode("DUPLICATE_RESUME_COLLISION")
                            .title("Resume Content Collision")
                            .explanation("Identical resume cryptographic fingerprint or high textual similarity detected across distinct candidate accounts.")
                            .evidenceReference("CandidateUserId:" + submission.getCandidateUserId())
                            .evidenceMetadata("{\"matchedResumeSignals\":\"RESUME_CONTENT_COLLISION\"}")
                            .evidenceTimestamp(LocalDateTime.now())
                            .build());
                }
            }
        }
    }

    private void evaluateDuplicateCandidateMatch(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (submission.getCandidateUserId() != null && duplicateMatchRepoProvider != null) {
            var matchRepo = duplicateMatchRepoProvider.getIfAvailable();
            if (matchRepo != null) {
                var matches = matchRepo.findBySourceRecordTypeAndSourceRecordId(
                        com.hyrrapp.modules.duplicate.model.DuplicateSubjectType.CANDIDATE, submission.getCandidateUserId());
                boolean hasCandidateMatch = matches.stream().anyMatch(m ->
                        m.getMatchCategory() == com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory.EXACT_ACCOUNT_MATCH
                                || m.getMatchCategory() == com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory.VERIFIED_CONTACT_MATCH);
                if (hasCandidateMatch) {
                    findings.add(ReferralRiskFindingEntity.builder()
                            .ruleCode(rule.getRuleCode())
                            .ruleVersion(rule.getRuleVersion())
                            .findingSeverity(rule.getSeverity())
                            .scoreContribution(rule.getWeight())
                            .reasonCode("DUPLICATE_CANDIDATE_RECORD_MATCH")
                            .title("Duplicate Candidate Account Match")
                            .explanation("Strong candidate matching signals establish that multiple accounts represent the same individual.")
                            .evidenceReference("CandidateUserId:" + submission.getCandidateUserId())
                            .evidenceMetadata("{\"duplicateMatchesCount\":" + matches.size() + "}")
                            .evidenceTimestamp(LocalDateTime.now())
                            .build());
                }
            }
        }
    }

    private void evaluateDisposableEmailDomain(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        String email = submission.getCandidateEmail();
        if (email != null && domainClassificationRepoProvider != null) {
            var domainRepo = domainClassificationRepoProvider.getIfAvailable();
            if (domainRepo != null) {
                String domain = com.hyrrapp.modules.screening.util.EmailNormalizationUtility.extractDomain(email);
                if (domain != null) {
                    var domainClassOpt = domainRepo.findByDomainIgnoreCase(domain);
                    if (domainClassOpt.isPresent() && domainClassOpt.get().isActive()
                            && domainClassOpt.get().getClassification() == com.hyrrapp.modules.screening.model.DomainClassification.KNOWN_DISPOSABLE) {
                        findings.add(ReferralRiskFindingEntity.builder()
                                .ruleCode(rule.getRuleCode())
                                .ruleVersion(rule.getRuleVersion())
                                .findingSeverity(rule.getSeverity())
                                .scoreContribution(rule.getWeight())
                                .reasonCode("DISPOSABLE_EMAIL_DOMAIN_DETECTED")
                                .title("Disposable Email Domain Detected")
                                .explanation("Referred candidate email uses known disposable or temporary email domain '" + domain + "'.")
                                .evidenceReference("CandidateEmail:" + email)
                                .evidenceMetadata("{\"domain\":\"" + domain + "\",\"classification\":\"KNOWN_DISPOSABLE\"}")
                                .evidenceTimestamp(LocalDateTime.now())
                                .build());
                    }
                }
            }
        }
    }

    private void evaluateSuspiciousUnverifiedAccount(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (submission.getCandidateUserId() != null && userRepoProvider != null) {
            var userRepo = userRepoProvider.getIfAvailable();
            if (userRepo != null) {
                userRepo.findById(submission.getCandidateUserId()).ifPresent(user -> {
                    boolean isVerified = "APPROVED".equalsIgnoreCase(user.getStatus())
                            || (user.getStatus() != null && user.getStatus().contains("VERIFIED"));
                    if (!isVerified) {
                        findings.add(ReferralRiskFindingEntity.builder()
                                .ruleCode(rule.getRuleCode())
                                .ruleVersion(rule.getRuleVersion())
                                .findingSeverity(rule.getSeverity())
                                .scoreContribution(rule.getWeight())
                                .reasonCode("UNVERIFIED_CANDIDATE_ACCOUNT")
                                .title("Unverified Candidate Account")
                                .explanation("Referred candidate account has not completed authoritative identity verification.")
                                .evidenceReference("CandidateUserId:" + user.getId())
                                .evidenceMetadata("{\"status\":\"" + user.getStatus() + "\"}")
                                .evidenceTimestamp(LocalDateTime.now())
                                .build());
                    }
                });
            }
        }
    }

    private void evaluateSuspiciousAccountProfileInconsistency(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (submission.getCandidateUserId() != null && userRepoProvider != null) {
            var userRepo = userRepoProvider.getIfAvailable();
            if (userRepo != null) {
                userRepo.findById(submission.getCandidateUserId()).ifPresent(user -> {
                    if (!user.isEnabled() || !user.isActive() || user.isDeleted()) {
                        findings.add(ReferralRiskFindingEntity.builder()
                                .ruleCode(rule.getRuleCode())
                                .ruleVersion(rule.getRuleVersion())
                                .findingSeverity(rule.getSeverity())
                                .scoreContribution(rule.getWeight())
                                .reasonCode("SUSPENDED_CANDIDATE_ACCOUNT")
                                .title("Suspended Candidate Account")
                                .explanation("Candidate account is inactive, disabled, or suspended.")
                                .evidenceReference("CandidateUserId:" + user.getId())
                                .evidenceMetadata("{\"active\":" + user.isActive() + ",\"deleted\":" + user.isDeleted() + "}")
                                .evidenceTimestamp(LocalDateTime.now())
                                .build());
                    }
                });
            }
        }
    }

    private void evaluateBurstVelocity(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (velocityEventRepoProvider != null) {
            var eventRepo = velocityEventRepoProvider.getIfAvailable();
            if (eventRepo != null && submission.getReferrerUserId() != null) {
                long burstCount = eventRepo.countEventsByKeySince(
                        "ref:vel:referral_submission:act:" + submission.getReferrerUserId(),
                        LocalDateTime.now().minusMinutes(5)
                );
                if (burstCount > 5) {
                    findings.add(ReferralRiskFindingEntity.builder()
                            .ruleCode(rule.getRuleCode())
                            .ruleVersion(rule.getRuleVersion())
                            .findingSeverity(rule.getSeverity())
                            .scoreContribution(rule.getWeight())
                            .reasonCode("REFERRAL_BURST_VELOCITY_EXCEEDED")
                            .title("Referral Burst Velocity Exceeded")
                            .explanation("Referrer has submitted " + burstCount + " referrals within a 5-minute rolling window.")
                            .evidenceReference("ReferrerUserId:" + submission.getReferrerUserId())
                            .evidenceMetadata("{\"observed_count\":" + burstCount + ",\"window_minutes\":5}")
                            .evidenceTimestamp(LocalDateTime.now())
                            .build());
                }
            }
        }
    }

    private void evaluateRapidClaims(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (velocityEventRepoProvider != null) {
            var eventRepo = velocityEventRepoProvider.getIfAvailable();
            if (eventRepo != null && submission.getReferrerUserId() != null) {
                long claimCount = eventRepo.countEventsByKeySince(
                        "ref:vel:referral_claim_create:act:" + submission.getReferrerUserId(),
                        LocalDateTime.now().minusMinutes(5)
                );
                if (claimCount > 3) {
                    findings.add(ReferralRiskFindingEntity.builder()
                            .ruleCode(rule.getRuleCode())
                            .ruleVersion(rule.getRuleVersion())
                            .findingSeverity(rule.getSeverity())
                            .scoreContribution(rule.getWeight())
                            .reasonCode("RAPID_CLAIM_ATTEMPTS_EXCEEDED")
                            .title("Rapid Referral Claim Attempts Exceeded")
                            .explanation("Referrer has attempted " + claimCount + " claims within a 5-minute rolling window.")
                            .evidenceReference("ReferrerUserId:" + submission.getReferrerUserId())
                            .evidenceMetadata("{\"observed_count\":" + claimCount + ",\"window_minutes\":5}")
                            .evidenceTimestamp(LocalDateTime.now())
                            .build());
                }
            }
        }
    }

    private void evaluateFailedOperations(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (velocityEventRepoProvider != null) {
            var eventRepo = velocityEventRepoProvider.getIfAvailable();
            if (eventRepo != null && submission.getReferrerUserId() != null) {
                long failCount = eventRepo.countEventsByKeySince(
                        "ref:vel:referral_operation_failure:act:" + submission.getReferrerUserId(),
                        LocalDateTime.now().minusMinutes(5)
                );
                if (failCount > 5) {
                    findings.add(ReferralRiskFindingEntity.builder()
                            .ruleCode(rule.getRuleCode())
                            .ruleVersion(rule.getRuleVersion())
                            .findingSeverity(rule.getSeverity())
                            .scoreContribution(rule.getWeight())
                            .reasonCode("REPEATED_FAILED_OPERATIONS_EXCEEDED")
                            .title("Repeated Failed Operations Exceeded")
                            .explanation("Actor experienced " + failCount + " failed operations or token errors within a 5-minute rolling window.")
                            .evidenceReference("ReferrerUserId:" + submission.getReferrerUserId())
                            .evidenceMetadata("{\"observed_count\":" + failCount + ",\"window_minutes\":5}")
                            .evidenceTimestamp(LocalDateTime.now())
                            .build());
                }
            }
        }
    }

    private void evaluateDeviceNetworkAnomaly(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (anomalyFindingRepoProvider != null && submission.getReferrerUserId() != null) {
            var findingRepo = anomalyFindingRepoProvider.getIfAvailable();
            if (findingRepo != null) {
                var anomFindings = findingRepo.findBySubjectIdAndDetectedAtAfter(
                        String.valueOf(submission.getReferrerUserId()),
                        LocalDateTime.now().minusDays(1)
                );
                if (!anomFindings.isEmpty()) {
                    findings.add(ReferralRiskFindingEntity.builder()
                            .ruleCode(rule.getRuleCode())
                            .ruleVersion(rule.getRuleVersion())
                            .findingSeverity(rule.getSeverity())
                            .scoreContribution(rule.getWeight())
                            .reasonCode("DEVICE_NETWORK_ANOMALY_DETECTED")
                            .title("Device or Network Anomaly Detected")
                            .explanation("Technical anomaly observed: " + anomFindings.get(0).getExplanation())
                            .evidenceReference("FindingRef:" + anomFindings.get(0).getFindingReference())
                            .evidenceMetadata(anomFindings.get(0).getEvidenceSummary())
                            .evidenceTimestamp(LocalDateTime.now())
                            .build());
                }
            }
        }
    }

    private void evaluateRapidContextSwitching(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (anomalyFindingRepoProvider != null && submission.getReferrerUserId() != null) {
            var findingRepo = anomalyFindingRepoProvider.getIfAvailable();
            if (findingRepo != null) {
                var hoppingOpt = findingRepo.findFirstBySubjectIdAndRuleCodeAndDetectedAtAfter(
                        String.valueOf(submission.getReferrerUserId()),
                        "RULE_NETWORK_CONTEXT_HOPPING",
                        LocalDateTime.now().minusHours(2)
                );
                if (hoppingOpt.isPresent()) {
                    var f = hoppingOpt.get();
                    findings.add(ReferralRiskFindingEntity.builder()
                            .ruleCode(rule.getRuleCode())
                            .ruleVersion(rule.getRuleVersion())
                            .findingSeverity(rule.getSeverity())
                            .scoreContribution(rule.getWeight())
                            .reasonCode("RAPID_CONTEXT_SWITCHING")
                            .title("Rapid Context Switching")
                            .explanation(f.getExplanation())
                            .evidenceReference("FindingRef:" + f.getFindingReference())
                            .evidenceMetadata(f.getEvidenceSummary())
                            .evidenceTimestamp(LocalDateTime.now())
                            .build());
                }
            }
        }
    }

    private void evaluateSharedDeviceSuspicion(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (anomalyFindingRepoProvider != null && submission.getReferrerUserId() != null) {
            var findingRepo = anomalyFindingRepoProvider.getIfAvailable();
            if (findingRepo != null) {
                var sharedOpt = findingRepo.findFirstBySubjectIdAndRuleCodeAndDetectedAtAfter(
                        String.valueOf(submission.getReferrerUserId()),
                        "RULE_SHARED_DEVICE_CONTEXT",
                        LocalDateTime.now().minusDays(1)
                );
                if (sharedOpt.isPresent()) {
                    var f = sharedOpt.get();
                    findings.add(ReferralRiskFindingEntity.builder()
                            .ruleCode(rule.getRuleCode())
                            .ruleVersion(rule.getRuleVersion())
                            .findingSeverity(rule.getSeverity())
                            .scoreContribution(rule.getWeight())
                            .reasonCode("SHARED_DEVICE_SUSPICION")
                            .title("Shared Device Suspicion")
                            .explanation(f.getExplanation())
                            .evidenceReference("FindingRef:" + f.getFindingReference())
                            .evidenceMetadata(f.getEvidenceSummary())
                            .evidenceTimestamp(LocalDateTime.now())
                            .build());
                }
            }
        }
    }

    private void evaluateFraudRingSuspicion(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (fraudRingMemberRepoProvider != null && submission.getReferrerUserId() != null) {
            var memberRepo = fraudRingMemberRepoProvider.getIfAvailable();
            if (memberRepo != null) {
                var members = memberRepo.findByCompanyIdAndEntityTypeAndEntityId(
                        submission.getCompanyId(),
                        com.hyrrapp.modules.fraudring.model.EntityType.ACCOUNT,
                        String.valueOf(submission.getReferrerUserId()));
                if (!members.isEmpty()) {
                    var m = members.get(0);
                    findings.add(ReferralRiskFindingEntity.builder()
                            .ruleCode(rule.getRuleCode())
                            .ruleVersion(rule.getRuleVersion())
                            .findingSeverity(rule.getSeverity())
                            .scoreContribution(rule.getWeight())
                            .reasonCode("FRAUD_RING_SUSPICION")
                            .title("Suspected Coordinated Fraud Ring Member")
                            .explanation("Participant account belongs to an active, flagged coordinated fraud ring cluster.")
                            .evidenceReference("ClusterId:" + m.getCluster().getId())
                            .evidenceMetadata("{\"clusterRef\":\"" + m.getCluster().getClusterReference() + "\",\"role\":\"" + m.getRoleInCluster() + "\"}")
                            .evidenceTimestamp(LocalDateTime.now())
                            .build());
                }
            }
        }
    }

    private void evaluateCoordinatedClusterDetected(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (fraudRingMemberRepoProvider != null && submission.getReferrerUserId() != null && submission.getCandidateUserId() != null) {
            var memberRepo = fraudRingMemberRepoProvider.getIfAvailable();
            if (memberRepo != null) {
                var refMembers = memberRepo.findByCompanyIdAndEntityTypeAndEntityId(
                        submission.getCompanyId(),
                        com.hyrrapp.modules.fraudring.model.EntityType.ACCOUNT,
                        String.valueOf(submission.getReferrerUserId()));
                var candMembers = memberRepo.findByCompanyIdAndEntityTypeAndEntityId(
                        submission.getCompanyId(),
                        com.hyrrapp.modules.fraudring.model.EntityType.ACCOUNT,
                        String.valueOf(submission.getCandidateUserId()));

                boolean sharedCluster = refMembers.stream().anyMatch(rm ->
                        candMembers.stream().anyMatch(cm -> Objects.equals(rm.getCluster().getId(), cm.getCluster().getId())));

                if (sharedCluster) {
                    findings.add(ReferralRiskFindingEntity.builder()
                            .ruleCode(rule.getRuleCode())
                            .ruleVersion(rule.getRuleVersion())
                            .findingSeverity(rule.getSeverity())
                            .scoreContribution(rule.getWeight())
                            .reasonCode("COORDINATED_CLUSTER_DETECTED")
                            .title("Referral Connects Suspicious Cluster Accounts")
                            .explanation("Referral transaction bridges distinct participants belonging to the same flagged fraud ring cluster.")
                            .evidenceReference("ReferrerId:" + submission.getReferrerUserId() + ",CandidateId:" + submission.getCandidateUserId())
                            .evidenceMetadata("{\"sharedCluster\":true}")
                            .evidenceTimestamp(LocalDateTime.now())
                            .build());
                }
            }
        }
    }

    private void evaluateReciprocalReferralLoop(
            ReferralSubmissionEntity submission, ReferralRiskRuleEntity rule, List<ReferralRiskFindingEntity> findings) {
        if (submission.getReferrerUserId() != null && submission.getCandidateUserId() != null) {
            List<ReferralSubmissionEntity> reverseSubmissions = referralSubmissionRepository.findByCompanyId(submission.getCompanyId())
                    .stream()
                    .filter(s -> Objects.equals(s.getReferrerUserId(), submission.getCandidateUserId())
                            && Objects.equals(s.getCandidateUserId(), submission.getReferrerUserId()))
                    .toList();

            if (!reverseSubmissions.isEmpty()) {
                findings.add(ReferralRiskFindingEntity.builder()
                        .ruleCode(rule.getRuleCode())
                        .ruleVersion(rule.getRuleVersion())
                        .findingSeverity(rule.getSeverity())
                        .scoreContribution(rule.getWeight())
                        .reasonCode("RECIPROCAL_REFERRAL_LOOP")
                        .title("Reciprocal Referral Loop Detected")
                        .explanation("Candidate and referrer have submitted reciprocal referral claims for each other.")
                        .evidenceReference("ReverseSubmissionId:" + reverseSubmissions.get(0).getId())
                        .evidenceMetadata("{\"reverseSubmissionId\":" + reverseSubmissions.get(0).getId() + "}")
                        .evidenceTimestamp(LocalDateTime.now())
                        .build());
            }
        }
    }

    // =========================================================================
    // 6. HELPER & CONVERTER METHODS
    // =========================================================================

    private String buildExplanationSummary(
            RiskCategory category, int score, List<ReferralRiskFindingEntity> findings, boolean missingEvidence) {

        if (missingEvidence) {
            return "Assessment could not be conclusively determined due to missing candidate contact information. Human review is recommended.";
        }

        if (findings.isEmpty()) {
            return "No risk indicators matched. All evaluated attribution lineages, governance boundaries, and activity patterns satisfy baseline criteria.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append(category).append(" risk score (").append(score).append("/100) based on ")
          .append(findings.size()).append(" matched risk indicator(s): ");

        for (int i = 0; i < findings.size(); i++) {
            ReferralRiskFindingEntity f = findings.get(i);
            sb.append(f.getTitle()).append(" (+").append(f.getScoreContribution()).append(")");
            if (i < findings.size() - 1) {
                sb.append(", ");
            }
        }
        sb.append(". High risk score represents a signal, not proof of fraud.");
        return sb.toString();
    }

    private double calculateAverageScore(Long companyId, long total) {
        if (total == 0) return 0.0;
        Page<ReferralRiskAssessmentEntity> sample = riskAssessmentRepository
                .findByCompanyIdOrderByAssessedAtDesc(companyId, Pageable.ofSize(100));
        if (sample.isEmpty()) return 0.0;
        double sum = sample.getContent().stream().mapToInt(ReferralRiskAssessmentEntity::getRiskScore).sum();
        return Math.round((sum / sample.getContent().size()) * 10.0) / 10.0;
    }

    private Long resolveAuthorizedCompanyId(Authentication authentication, Long requestedCompanyId, ReferralPermission permission) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;

        Long effectiveCompanyId = requestedCompanyId;
        if (effectiveCompanyId == null && !isPlatformAdmin) {
            TenantContextDescriptor tenantContext = tenantIsolationService.resolveTrustedTenantContext(authentication, null);
            if (tenantContext != null) {
                effectiveCompanyId = tenantContext.getTenantId();
            }
        }

        if (effectiveCompanyId == null) {
            if (isPlatformAdmin) {
                throw new ReferralValidationException("Target companyId is required for platform administrators.");
            }
            throw new ReferralAccessDeniedException(
                    "REF-TENANT-001", ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(), "No active company tenant context found");
        }

        if (!isPlatformAdmin) {
            if (tenantIsolationService != null) {
                tenantIsolationService.resolveTrustedTenantContext(authentication, effectiveCompanyId);
            }
            if (permission != null && authorizationService != null && !authorizationService.hasCompanyPermission(authentication, permission, effectiveCompanyId)) {
                throw new ReferralAccessDeniedException(
                        "REF-AUTH-001", ReferralErrorCode.REFERRAL_TENANT_ACCESS_DENIED.name(),
                        "User lacks permission " + permission.name() + " for company #" + effectiveCompanyId);
            }
        }

        return effectiveCompanyId;
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated user principal required");
        }
        return principal;
    }

    private ReferralRiskPolicyVersionEntity createFallbackPolicy() {
        return ReferralRiskPolicyVersionEntity.builder()
                .policyCode("RISK-POL-V1")
                .versionNumber(1)
                .maxPermittedScore(100)
                .lowThreshold(24)
                .mediumThreshold(49)
                .highThreshold(74)
                .criticalThreshold(100)
                .humanReviewThreshold(50)
                .algorithmVersion("DETERMINISTIC_WEIGHTED_CLAMP_V1")
                .status("PUBLISHED")
                .build();
    }

    private List<ReferralRiskRuleEntity> getBootstrapRules() {
        return List.of(
                ReferralRiskRuleEntity.builder().ruleCode("ATTR_CONFLICT_UNRESOLVED").ruleName("Unresolved Attribution Conflict").category(RiskRuleCategory.ATTRIBUTION_INTEGRITY).weight(30).severity(RiskSeverity.HIGH).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("ATTR_CONFLICT_OVERRULED").ruleName("Disputed Attribution History").category(RiskRuleCategory.ATTRIBUTION_INTEGRITY).weight(20).severity(RiskSeverity.MEDIUM).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("CAMPAIGN_NOT_APPROVED_ACTIVITY").ruleName("Unapproved Campaign Activity").category(RiskRuleCategory.CAMPAIGN_COMPLIANCE).weight(25).severity(RiskSeverity.HIGH).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("UNLINKED_ATTRIBUTION_LINEAGE").ruleName("Missing Attribution Lineage").category(RiskRuleCategory.ATTRIBUTION_INTEGRITY).weight(15).severity(RiskSeverity.LOW).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("COOLING_OFF_SUSPICION").ruleName("Cooling-Off Window Proximity").category(RiskRuleCategory.ACTIVITY_PATTERN).weight(20).severity(RiskSeverity.MEDIUM).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("MULTI_CHANNEL_BURST_CLAIMS").ruleName("Multi-Channel Interaction Burst").category(RiskRuleCategory.ACTIVITY_PATTERN).weight(15).severity(RiskSeverity.LOW).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("DUPLICATE_ACTIVE_APPLICATION").ruleName("Duplicate Active Application").category(RiskRuleCategory.APPLICATION_INTEGRITY).weight(30).severity(RiskSeverity.HIGH).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("DUPLICATE_RESUME_CONTENT_COLLISION").ruleName("Resume Content Collision").category(RiskRuleCategory.CONTENT_SIMILARITY).weight(25).severity(RiskSeverity.MEDIUM).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("DUPLICATE_CANDIDATE_PROFILE_MATCH").ruleName("Duplicate Candidate Profile Match").category(RiskRuleCategory.IDENTITY_BASELINE).weight(20).severity(RiskSeverity.MEDIUM).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("DISPOSABLE_EMAIL_DOMAIN").ruleName("Disposable Email Domain").category(RiskRuleCategory.EMAIL_INTEGRITY).weight(30).severity(RiskSeverity.HIGH).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("SUSPICIOUS_UNVERIFIED_ACCOUNT").ruleName("Unverified Suspicious Account").category(RiskRuleCategory.EMAIL_INTEGRITY).weight(20).severity(RiskSeverity.MEDIUM).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("SUSPICIOUS_ACCOUNT_PROFILE_INCONSISTENCY").ruleName("Suspicious Account Profile Inconsistency").category(RiskRuleCategory.EMAIL_INTEGRITY).weight(25).severity(RiskSeverity.MEDIUM).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("REFERRAL_BURST_VELOCITY_EXCEEDED").ruleName("Referral Burst Velocity Exceeded").category(RiskRuleCategory.ACTIVITY_PATTERN).weight(25).severity(RiskSeverity.HIGH).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("RAPID_CLAIM_ATTEMPTS_EXCEEDED").ruleName("Rapid Referral Claim Attempts Exceeded").category(RiskRuleCategory.ACTIVITY_PATTERN).weight(30).severity(RiskSeverity.HIGH).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("REPEATED_FAILED_OPERATIONS_EXCEEDED").ruleName("Repeated Failed Referral Operations Spike").category(RiskRuleCategory.ACTIVITY_PATTERN).weight(20).severity(RiskSeverity.MEDIUM).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("DEVICE_NETWORK_ANOMALY_DETECTED").ruleName("Device or Network Anomaly Detected").category(RiskRuleCategory.ACTIVITY_PATTERN).weight(20).severity(RiskSeverity.MEDIUM).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("RAPID_CONTEXT_SWITCHING").ruleName("Rapid Network or Device Context Hopping").category(RiskRuleCategory.ACTIVITY_PATTERN).weight(15).severity(RiskSeverity.LOW).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("SHARED_DEVICE_SUSPICION").ruleName("Multiple Accounts Sharing Same Device Context").category(RiskRuleCategory.IDENTITY_BASELINE).weight(25).severity(RiskSeverity.HIGH).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("FRAUD_RING_SUSPICION").ruleName("Suspected Coordinated Fraud Ring Member").category(RiskRuleCategory.IDENTITY_BASELINE).weight(35).severity(RiskSeverity.HIGH).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("COORDINATED_CLUSTER_DETECTED").ruleName("Referral Connects Suspicious Cluster Accounts").category(RiskRuleCategory.ACTIVITY_PATTERN).weight(25).severity(RiskSeverity.MEDIUM).enabled(true).ruleVersion(1).build(),
                ReferralRiskRuleEntity.builder().ruleCode("RECIPROCAL_REFERRAL_LOOP").ruleName("Reciprocal Referral Loop Cycle Detected").category(RiskRuleCategory.ATTRIBUTION_INTEGRITY).weight(30).severity(RiskSeverity.HIGH).enabled(true).ruleVersion(1).build()
        );
    }

    private ReferralRiskAssessmentDto toDto(ReferralRiskAssessmentEntity entity, boolean includeFindings) {
        List<ReferralRiskFindingDto> findingDtos = new ArrayList<>();
        if (includeFindings && entity.getFindings() != null) {
            findingDtos = entity.getFindings().stream()
                    .map(this::toFindingDto)
                    .collect(Collectors.toList());
        }

        return ReferralRiskAssessmentDto.builder()
                .id(entity.getId())
                .assessmentReference(entity.getAssessmentReference())
                .companyId(entity.getCompanyId())
                .referralId(entity.getReferralId())
                .campaignId(entity.getCampaignId())
                .activityType(entity.getActivityType())
                .activityReference(entity.getActivityReference())
                .assessmentStatus(entity.getAssessmentStatus())
                .riskScore(entity.getRiskScore())
                .riskCategory(entity.getRiskCategory())
                .recommendedAction(entity.getRecommendedAction())
                .requiresHumanReview(entity.getRequiresHumanReview())
                .ruleSetVersion(entity.getRuleSetVersion())
                .scoringPolicyVersion(entity.getScoringPolicyVersion())
                .algorithmVersion(entity.getAlgorithmVersion())
                .explanationSummary(entity.getExplanationSummary())
                .idempotencyKey(entity.getIdempotencyKey())
                .assessedByUserId(entity.getAssessedByUserId())
                .assessedAt(entity.getAssessedAt())
                .createdAt(entity.getCreatedAt())
                .findings(findingDtos)
                .build();
    }

    private ReferralRiskFindingDto toFindingDto(ReferralRiskFindingEntity entity) {
        return ReferralRiskFindingDto.builder()
                .id(entity.getId())
                .assessmentId(entity.getAssessment() != null ? entity.getAssessment().getId() : null)
                .ruleCode(entity.getRuleCode())
                .ruleVersion(entity.getRuleVersion())
                .findingSeverity(entity.getFindingSeverity())
                .scoreContribution(entity.getScoreContribution())
                .reasonCode(entity.getReasonCode())
                .title(entity.getTitle())
                .explanation(entity.getExplanation())
                .evidenceReference(entity.getEvidenceReference())
                .evidenceMetadata(entity.getEvidenceMetadata())
                .evidenceTimestamp(entity.getEvidenceTimestamp())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private ReferralRiskRuleDto toRuleDto(ReferralRiskRuleEntity entity) {
        return ReferralRiskRuleDto.builder()
                .id(entity.getId())
                .ruleCode(entity.getRuleCode())
                .ruleName(entity.getRuleName())
                .description(entity.getDescription())
                .category(entity.getCategory())
                .weight(entity.getWeight())
                .severity(entity.getSeverity())
                .evidenceType(entity.getEvidenceType())
                .enabled(entity.getEnabled())
                .ruleVersion(entity.getRuleVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
