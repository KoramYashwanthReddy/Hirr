package com.hyrrapp.modules.referral.fraud.risk;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.fraudqueue.entity.FraudCaseAlertEntity;
import com.hyrrapp.modules.fraudqueue.entity.FraudInvestigationCaseEntity;
import com.hyrrapp.modules.fraudqueue.model.CasePriority;
import com.hyrrapp.modules.fraudqueue.model.CaseStatus;
import com.hyrrapp.modules.fraudqueue.model.SubjectType;
import com.hyrrapp.modules.fraudqueue.repository.FraudCaseAlertRepository;
import com.hyrrapp.modules.fraudqueue.repository.FraudInvestigationCaseRepository;
import com.hyrrapp.modules.referral.entity.ReferralAttributionConflictEntity;
import com.hyrrapp.modules.referral.entity.ReferralQuarantineRecordEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.model.ConflictStatus;
import com.hyrrapp.modules.referral.model.ReferralRemediationStatus;
import com.hyrrapp.modules.referral.repository.ReferralAttributionConflictRepository;
import com.hyrrapp.modules.referral.repository.ReferralQuarantineRecordRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Intelligent, explainable fraud risk evaluation engine for HirrApp referral workflows (Module 100).
 */
@Service
@Slf4j
public class ReferralFraudRiskEvaluationServiceImpl implements ReferralFraudRiskEvaluationService {

    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ObjectProvider<FraudInvestigationCaseRepository> caseRepositoryProvider;
    private final ObjectProvider<FraudCaseAlertRepository> alertRepositoryProvider;
    private final ObjectProvider<ReferralAttributionConflictRepository> attributionConflictRepositoryProvider;
    private final ObjectProvider<ReferralQuarantineRecordRepository> quarantineRecordRepositoryProvider;
    private final ObjectProvider<UserRepository> userRepositoryProvider;

    public ReferralFraudRiskEvaluationServiceImpl(
            ReferralSubmissionRepository referralSubmissionRepository,
            ObjectProvider<FraudInvestigationCaseRepository> caseRepositoryProvider,
            ObjectProvider<FraudCaseAlertRepository> alertRepositoryProvider,
            ObjectProvider<ReferralAttributionConflictRepository> attributionConflictRepositoryProvider,
            ObjectProvider<ReferralQuarantineRecordRepository> quarantineRecordRepositoryProvider,
            ObjectProvider<UserRepository> userRepositoryProvider
    ) {
        this.referralSubmissionRepository = referralSubmissionRepository;
        this.caseRepositoryProvider = caseRepositoryProvider;
        this.alertRepositoryProvider = alertRepositoryProvider;
        this.attributionConflictRepositoryProvider = attributionConflictRepositoryProvider;
        this.quarantineRecordRepositoryProvider = quarantineRecordRepositoryProvider;
        this.userRepositoryProvider = userRepositoryProvider;
    }

    @Override
    @Transactional
    public ReferralRiskAssessmentResult evaluateReferralRisk(ReferralSubmissionEntity submission) {
        if (submission == null) {
            return ReferralRiskAssessmentResult.builder()
                    .totalRiskScore(0)
                    .riskTier(RiskTier.LOW)
                    .recommendation(RiskRecommendation.APPROVE)
                    .triggeredRules(Collections.emptyList())
                    .summaryRationale("No referral submission provided for evaluation.")
                    .evaluatedAt(LocalDateTime.now())
                    .build();
        }

        List<RiskRuleEvaluationResult> ruleResults = new ArrayList<>();

        // 1. Rule: Anti-Self-Referral Violation (Score: 100)
        ruleResults.add(evaluateSelfReferralRule(submission));

        // 2. Rule: Circular Referral Ring (Score: 90)
        ruleResults.add(evaluateCircularReferralRingRule(submission));

        // 3. Rule: Referral Velocity Burst (Score: 40 - 75)
        ruleResults.add(evaluateVelocityBurstRule(submission));

        // 4. Rule: Reward Concentration Anomaly (Score: 35)
        ruleResults.add(evaluateRewardConcentrationRule(submission));

        // 5. Rule: Attribution Conflict (Score: 60)
        ruleResults.add(evaluateAttributionConflictRule(submission));

        // 6. Rule: Existing Fraud Case Record (Score: 85)
        ruleResults.add(evaluateExistingFraudRecordRule(submission));

        // 7. Rule: Quarantined Data Integrity Defect (Score: 65)
        ruleResults.add(evaluateQuarantineDefectRule(submission));

        // Filter triggered rules
        List<RiskRuleEvaluationResult> triggered = ruleResults.stream()
                .filter(RiskRuleEvaluationResult::isTriggered)
                .toList();

        // Calculate aggregate risk score
        int highestScore = 0;
        int secondarySum = 0;
        for (RiskRuleEvaluationResult r : triggered) {
            if (r.getScore() > highestScore) {
                secondarySum += (highestScore / 2);
                highestScore = r.getScore();
            } else {
                secondarySum += (r.getScore() / 2);
            }
        }
        int totalScore = Math.min(100, highestScore + secondarySum);

        // Map Risk Tier & Recommendation
        RiskTier tier;
        RiskRecommendation recommendation;
        if (totalScore >= 90) {
            tier = RiskTier.CRITICAL;
            recommendation = RiskRecommendation.REJECT_DISQUALIFIED;
        } else if (totalScore >= 70) {
            tier = RiskTier.HIGH;
            recommendation = RiskRecommendation.HOLD_FOR_INVESTIGATION;
        } else if (totalScore >= 30) {
            tier = RiskTier.MEDIUM;
            recommendation = RiskRecommendation.FLAG_FOR_REVIEW;
        } else {
            tier = RiskTier.LOW;
            recommendation = RiskRecommendation.APPROVE;
        }

        String summaryRationale = buildSummaryRationale(tier, recommendation, triggered);

        String caseReference = null;
        if (tier == RiskTier.HIGH || tier == RiskTier.CRITICAL) {
            caseReference = recordAutomatedFraudCaseIfAbsent(submission, tier, totalScore, triggered, summaryRationale);
        }

        log.info("Referral #{} evaluated for fraud risk: score={}, tier={}, recommendation={}, triggeredRules={}",
                submission.getId(), totalScore, tier, recommendation, triggered.size());

        return ReferralRiskAssessmentResult.builder()
                .referralId(submission.getId())
                .companyId(submission.getCompanyId())
                .referrerUserId(submission.getReferrerUserId())
                .totalRiskScore(totalScore)
                .riskTier(tier)
                .recommendation(recommendation)
                .triggeredRules(triggered)
                .summaryRationale(summaryRationale)
                .evaluatedAt(LocalDateTime.now())
                .associatedCaseReference(caseReference)
                .build();
    }

    @Override
    @Transactional
    public ReferralRiskAssessmentResult evaluateReferralRisk(Long referralId) {
        if (referralId == null) {
            throw new IllegalArgumentException("referralId cannot be null");
        }
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(referralId)
                .orElse(null);
        return evaluateReferralRisk(submission);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isIssuanceBlocked(Long referralId) {
        if (referralId == null) {
            return false;
        }
        FraudInvestigationCaseRepository caseRepo = caseRepositoryProvider.getIfAvailable();
        if (caseRepo != null) {
            boolean activeCaseExists = caseRepo.existsByReferralIdAndStatusNotIn(
                    referralId,
                    List.of(CaseStatus.RESOLVED, CaseStatus.DISMISSED)
            );
            if (activeCaseExists) {
                return true;
            }
        }
        ReferralRiskAssessmentResult assessment = evaluateReferralRisk(referralId);
        return assessment.getRecommendation() == RiskRecommendation.REJECT_DISQUALIFIED ||
                assessment.getRecommendation() == RiskRecommendation.HOLD_FOR_INVESTIGATION;
    }

    // =========================================================================
    // RISK RULES
    // =========================================================================

    private RiskRuleEvaluationResult evaluateSelfReferralRule(ReferralSubmissionEntity sub) {
        boolean triggered = false;
        String reason = null;

        // Direct user ID match
        if (sub.getReferrerUserId() != null && sub.getReferrerUserId().equals(sub.getCandidateUserId())) {
            triggered = true;
            reason = "Self-referral violation: Referrer user ID matches candidate user ID.";
        }

        // Email match check
        if (!triggered && sub.getCandidateEmail() != null && sub.getReferrerUserId() != null) {
            UserRepository userRepo = userRepositoryProvider.getIfAvailable();
            if (userRepo != null) {
                Optional<User> referrerUser = userRepo.findById(sub.getReferrerUserId());
                if (referrerUser.isPresent() && referrerUser.get().getEmail() != null) {
                    if (referrerUser.get().getEmail().trim().equalsIgnoreCase(sub.getCandidateEmail().trim())) {
                        triggered = true;
                        reason = "Self-referral violation: Candidate email matches referrer user account email.";
                    }
                }
            }
        }

        return RiskRuleEvaluationResult.builder()
                .ruleId("RULE_SELF_REFERRAL")
                .ruleName("Anti-Self-Referral Enforcement")
                .triggered(triggered)
                .score(triggered ? 100 : 0)
                .reason(reason)
                .metadata(Map.of("referrerUserId", String.valueOf(sub.getReferrerUserId()), "candidateEmail", String.valueOf(sub.getCandidateEmail())))
                .build();
    }

    private RiskRuleEvaluationResult evaluateCircularReferralRingRule(ReferralSubmissionEntity sub) {
        boolean triggered = false;
        String reason = null;

        if (sub.getCandidateUserId() != null && sub.getReferrerUserId() != null) {
            // Check if candidate has referred the current referrer in any other submission
            List<ReferralSubmissionEntity> reciprocalSubmissions =
                    referralSubmissionRepository.findByReferrerUserId(sub.getCandidateUserId());

            for (ReferralSubmissionEntity r : reciprocalSubmissions) {
                if (sub.getReferrerUserId().equals(r.getCandidateUserId())) {
                    triggered = true;
                    reason = String.format("Circular referral ring detected: User #%d referred candidate #%d, who reciprocally referred user #%d in submission #%d.",
                            sub.getReferrerUserId(), sub.getCandidateUserId(), sub.getReferrerUserId(), r.getId());
                    break;
                }
            }
        }

        return RiskRuleEvaluationResult.builder()
                .ruleId("RULE_CIRCULAR_REFERRAL_RING")
                .ruleName("Circular Referral Ring Detection")
                .triggered(triggered)
                .score(triggered ? 90 : 0)
                .reason(reason)
                .build();
    }

    private RiskRuleEvaluationResult evaluateVelocityBurstRule(ReferralSubmissionEntity sub) {
        boolean triggered = false;
        int score = 0;
        String reason = null;

        if (sub.getReferrerUserId() != null) {
            List<ReferralSubmissionEntity> allUserReferrals =
                    referralSubmissionRepository.findByReferrerUserId(sub.getReferrerUserId());

            LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
            long recentCount = allUserReferrals.stream()
                    .filter(r -> r.getSubmittedAt() != null && r.getSubmittedAt().isAfter(oneHourAgo))
                    .count();

            if (recentCount >= 20) {
                triggered = true;
                score = 75;
                reason = String.format("High referral velocity burst: %d submissions created within 1 hour.", recentCount);
            } else if (recentCount >= 5) {
                triggered = true;
                score = 40;
                reason = String.format("Elevated referral velocity: %d submissions created within 1 hour.", recentCount);
            }
        }

        return RiskRuleEvaluationResult.builder()
                .ruleId("RULE_VELOCITY_BURST")
                .ruleName("Referral Submission Velocity Burst Check")
                .triggered(triggered)
                .score(score)
                .reason(reason)
                .build();
    }

    private RiskRuleEvaluationResult evaluateRewardConcentrationRule(ReferralSubmissionEntity sub) {
        boolean triggered = false;
        int score = 0;
        String reason = null;

        if (sub.getCompanyId() != null && sub.getReferrerUserId() != null) {
            long totalCompanyReferrals = referralSubmissionRepository.countByCompanyId(sub.getCompanyId());
            if (totalCompanyReferrals >= 10) {
                List<ReferralSubmissionEntity> userCompanyReferrals =
                        referralSubmissionRepository.findByCompanyIdAndReferrerUserId(sub.getCompanyId(), sub.getReferrerUserId());

                long userCount = userCompanyReferrals.size();
                double percentage = ((double) userCount / totalCompanyReferrals) * 100.0;

                if (percentage >= 50.0) {
                    triggered = true;
                    score = 35;
                    reason = String.format("Abnormal reward concentration: User #%d accounts for %.1f%% of all company referrals (%d/%d).",
                            sub.getReferrerUserId(), percentage, userCount, totalCompanyReferrals);
                }
            }
        }

        return RiskRuleEvaluationResult.builder()
                .ruleId("RULE_REWARD_CONCENTRATION")
                .ruleName("Reward Volume Concentration Anomaly")
                .triggered(triggered)
                .score(score)
                .reason(reason)
                .build();
    }

    private RiskRuleEvaluationResult evaluateAttributionConflictRule(ReferralSubmissionEntity sub) {
        boolean triggered = false;
        int score = 0;
        String reason = null;

        ReferralAttributionConflictRepository conflictRepo = attributionConflictRepositoryProvider.getIfAvailable();
        if (conflictRepo != null && sub.getId() != null) {
            List<ReferralAttributionConflictEntity> conflicts =
                    conflictRepo.findByAttributionIdOrderByCreatedAtDesc(sub.getId());

            boolean hasPendingConflict = conflicts.stream()
                    .anyMatch(c -> c.getStatus() == ConflictStatus.PENDING_REVIEW);

            if (hasPendingConflict) {
                triggered = true;
                score = 60;
                reason = "Active unresolved candidate attribution conflict exists for this referral.";
            }
        }

        return RiskRuleEvaluationResult.builder()
                .ruleId("RULE_ATTRIBUTION_CONFLICT")
                .ruleName("Candidate Attribution Conflict Present")
                .triggered(triggered)
                .score(score)
                .reason(reason)
                .build();
    }

    private RiskRuleEvaluationResult evaluateExistingFraudRecordRule(ReferralSubmissionEntity sub) {
        boolean triggered = false;
        int score = 0;
        String reason = null;

        FraudInvestigationCaseRepository caseRepo = caseRepositoryProvider.getIfAvailable();
        if (caseRepo != null && sub.getReferrerUserId() != null) {
            List<FraudInvestigationCaseEntity> existingCases =
                    caseRepo.findByCompanyIdAndReferralId(sub.getCompanyId(), sub.getId());

            boolean openCase = existingCases.stream()
                    .anyMatch(c -> c.getStatus() != CaseStatus.RESOLVED && c.getStatus() != CaseStatus.DISMISSED);

            if (openCase) {
                triggered = true;
                score = 85;
                reason = "Referral is currently subject to an active open fraud investigation case.";
            }
        }

        return RiskRuleEvaluationResult.builder()
                .ruleId("RULE_EXISTING_FRAUD_RECORD")
                .ruleName("Active Fraud Investigation Case History")
                .triggered(triggered)
                .score(score)
                .reason(reason)
                .build();
    }

    private RiskRuleEvaluationResult evaluateQuarantineDefectRule(ReferralSubmissionEntity sub) {
        boolean triggered = false;
        int score = 0;
        String reason = null;

        ReferralQuarantineRecordRepository quarantineRepo = quarantineRecordRepositoryProvider.getIfAvailable();
        if (quarantineRepo != null && sub.getId() != null) {
            List<ReferralQuarantineRecordEntity> quarantines =
                    quarantineRepo.findByEntityTypeAndRecordId("REFERRAL_SUBMISSION", sub.getId());

            boolean activeQuarantine = quarantines.stream()
                    .anyMatch(q -> q.getRemediationStatus() == ReferralRemediationStatus.UNRESOLVED);

            if (activeQuarantine) {
                triggered = true;
                score = 65;
                reason = "Unresolved data integrity quarantine record is attached to this referral submission.";
            }
        }

        return RiskRuleEvaluationResult.builder()
                .ruleId("RULE_QUARANTINED_DEFECT")
                .ruleName("Quarantined Data Integrity Defect Present")
                .triggered(triggered)
                .score(score)
                .reason(reason)
                .build();
    }

    // =========================================================================
    // CASE AUTOMATION & HELPERS
    // =========================================================================

    private String buildSummaryRationale(RiskTier tier, RiskRecommendation rec, List<RiskRuleEvaluationResult> triggered) {
        if (triggered.isEmpty()) {
            return "No suspicious signals detected. Referral evaluated as low risk.";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Risk Tier: %s, Recommendation: %s. Triggered rules: ", tier, rec));
        for (int i = 0; i < triggered.size(); i++) {
            RiskRuleEvaluationResult r = triggered.get(i);
            sb.append(String.format("[%s (score: %d): %s]", r.getRuleId(), r.getScore(), r.getReason()));
            if (i < triggered.size() - 1) {
                sb.append(", ");
            }
        }
        return sb.toString();
    }

    private String recordAutomatedFraudCaseIfAbsent(
            ReferralSubmissionEntity sub,
            RiskTier tier,
            int score,
            List<RiskRuleEvaluationResult> triggered,
            String rationale
    ) {
        FraudInvestigationCaseRepository caseRepo = caseRepositoryProvider.getIfAvailable();
        if (caseRepo == null || sub.getId() == null) {
            return null;
        }

        boolean caseExists = caseRepo.existsByReferralIdAndStatusNotIn(
                sub.getId(),
                List.of(CaseStatus.RESOLVED, CaseStatus.DISMISSED)
        );

        if (caseExists) {
            return caseRepo.findTopByReferralIdOrderByCreatedAtDesc(sub.getId())
                    .map(FraudInvestigationCaseEntity::getCaseReference)
                    .orElse(null);
        }

        String caseRef = "FRC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CasePriority priority = (tier == RiskTier.CRITICAL) ? CasePriority.CRITICAL : CasePriority.HIGH;
        String primarySignal = triggered.isEmpty() ? "SUSPICIOUS_ACTIVITY" : triggered.getFirst().getRuleId();

        FraudInvestigationCaseEntity caseEntity = FraudInvestigationCaseEntity.builder()
                .caseReference(caseRef)
                .companyId(sub.getCompanyId() != null ? sub.getCompanyId() : 0L)
                .subjectType(SubjectType.REFERRAL_SUBMISSION)
                .subjectId("REF-" + sub.getId())
                .referralId(sub.getId())
                .priority(priority)
                .status(CaseStatus.NEW)
                .investigationObjective("Automated Risk Detection: " + rationale)
                .riskScore(score)
                .riskCategory(tier.name())
                .primarySignalType(primarySignal)
                .build();

        FraudInvestigationCaseEntity saved = caseRepo.save(caseEntity);

        FraudCaseAlertRepository alertRepo = alertRepositoryProvider.getIfAvailable();
        if (alertRepo != null) {
            FraudCaseAlertEntity alert = FraudCaseAlertEntity.builder()
                    .investigationCase(saved)
                    .alertReference("FCA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .sourceModule("MODULE_100_RISK_ENGINE")
                    .alertType(primarySignal)
                    .severity(priority.name())
                    .title("Automated Referral Fraud Risk Detection")
                    .description(rationale)
                    .signalSourceRef("REF-" + sub.getId())
                    .build();
            alertRepo.save(alert);
        }

        log.info("Created automated fraud case ref={} for referral #{} with priority={}", caseRef, sub.getId(), priority);
        return caseRef;
    }
}

