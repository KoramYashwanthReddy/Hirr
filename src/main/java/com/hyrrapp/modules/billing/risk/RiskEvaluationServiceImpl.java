package com.hyrrapp.modules.billing.risk;

import com.hyrrapp.modules.billing.risk.dto.RiskAssessmentRequest;
import com.hyrrapp.modules.billing.risk.dto.RiskAssessmentResultDto;
import com.hyrrapp.modules.billing.risk.dto.RiskPolicyDto;
import com.hyrrapp.modules.billing.risk.dto.RiskSignalDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RiskEvaluationServiceImpl implements RiskEvaluationService {

    private final RiskAssessmentRepository riskAssessmentRepository;
    private final RiskSignalRepository riskSignalRepository;
    private final RiskPolicyService riskPolicyService;
    private final RiskSignalCollector riskSignalCollector;
    private final RiskCaseRepository riskCaseRepository;
    private final RiskCaseEventRepository riskCaseEventRepository;

    @Override
    @Transactional
    public RiskAssessmentResultDto evaluateRisk(RiskAssessmentRequest request) {
        long startTime = System.currentTimeMillis();
        String assessmentId = "RISK-" + UUID.randomUUID().toString();

        // 1. Fetch Active Policy
        RiskPolicyDto policy = riskPolicyService.getActivePolicy();

        // 2. Collect Signals
        List<RiskSignalEntity> signals = riskSignalCollector.collectSignals(assessmentId, request);

        // 3. Score Calculation (Bounded 0 - 100)
        int rawScore = signals.stream().mapToInt(RiskSignalEntity::getScoreContribution).sum();
        int boundedScore = Math.max(0, Math.min(100, rawScore));

        // 4. Derive Risk Category
        RiskCategory category;
        if (boundedScore < policy.getLowThreshold()) {
            category = RiskCategory.LOW;
        } else if (boundedScore < policy.getMediumThreshold()) {
            category = RiskCategory.MEDIUM;
        } else if (boundedScore < policy.getHighThreshold()) {
            category = RiskCategory.HIGH;
        } else {
            category = RiskCategory.CRITICAL;
        }

        // 5. Derive Decisions
        RiskDecision decision;
        if (category == RiskCategory.CRITICAL) {
            decision = RiskDecision.BLOCK;
        } else if (category == RiskCategory.HIGH) {
            decision = RiskDecision.MANUAL_REVIEW;
        } else if (category == RiskCategory.MEDIUM) {
            decision = RiskDecision.REQUIRE_ADDITIONAL_VERIFICATION;
        } else {
            decision = RiskDecision.ALLOW;
        }

        long durationMs = System.currentTimeMillis() - startTime;

        String safeSummary = String.format("Score: %d/100, Category: %s, Decision: %s, Signals detected: %d",
                boundedScore, category, decision, signals.size());

        // 6. Persist Assessment
        RiskAssessmentEntity assessmentEntity = RiskAssessmentEntity.builder()
                .assessmentId(assessmentId)
                .assessmentType(request.getAssessmentType() != null ? request.getAssessmentType() : RiskAssessmentType.BILLING_OPERATION)
                .subjectType(request.getSubjectType() != null ? request.getSubjectType() : RiskSubjectType.BILLING_ACCOUNT)
                .subjectId(request.getSubjectId() != null ? request.getSubjectId() : "UNKNOWN")
                .paymentOrderId(request.getPaymentOrderId())
                .paymentTransactionId(request.getPaymentTransactionId())
                .billingAccountId(request.getBillingAccountId())
                .companyId(request.getCompanyId())
                .userId(request.getUserId())
                .riskScore(boundedScore)
                .riskCategory(category)
                .recommendedDecision(decision)
                .appliedDecision(decision)
                .assessmentStatus(RiskAssessmentStatus.COMPLETED)
                .policyId(policy.getPolicyId())
                .policyVersion(policy.getVersion())
                .processingDurationMs(durationMs)
                .correlationId(request.getCorrelationId())
                .clientIp(request.getClientIp())
                .safeSummary(safeSummary)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        riskAssessmentRepository.save(assessmentEntity);

        // 7. Persist Signals
        if (!signals.isEmpty()) {
            riskSignalRepository.saveAll(signals);
        }

        // 8. Open Human Review Case if Elevated Risk (HIGH / CRITICAL / MANUAL_REVIEW / BLOCK)
        if (decision == RiskDecision.MANUAL_REVIEW || decision == RiskDecision.BLOCK || category == RiskCategory.HIGH || category == RiskCategory.CRITICAL) {
            createReviewCaseForAssessment(assessmentEntity, signals, safeSummary);
        }

        log.info("Risk evaluation completed for assessment {}: score={}, decision={}", assessmentId, boundedScore, decision);

        return buildResultDto(assessmentEntity, signals);
    }

    private void createReviewCaseForAssessment(RiskAssessmentEntity assessment, List<RiskSignalEntity> signals, String summary) {
        try {
            String caseId = "CASE-" + UUID.randomUUID().toString();
            RiskCaseEntity riskCase = RiskCaseEntity.builder()
                    .caseId(caseId)
                    .assessmentId(assessment.getAssessmentId())
                    .subjectType(assessment.getSubjectType())
                    .subjectId(assessment.getSubjectId())
                    .billingAccountId(assessment.getBillingAccountId())
                    .companyId(assessment.getCompanyId())
                    .userId(assessment.getUserId())
                    .severity(assessment.getRiskCategory())
                    .status(RiskCaseStatus.OPEN)
                    .reviewReason("Automatic case creation: " + summary)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            riskCaseRepository.save(riskCase);

            RiskCaseEventEntity event = RiskCaseEventEntity.builder()
                    .caseId(caseId)
                    .eventType("CASE_OPENED")
                    .actorEmail("SYSTEM_RISK_ENGINE")
                    .actorRole("SYSTEM")
                    .previousStatus(null)
                    .newStatus(RiskCaseStatus.OPEN.name())
                    .notes("Opened due to risk category " + assessment.getRiskCategory())
                    .createdAt(LocalDateTime.now())
                    .build();

            riskCaseEventRepository.save(event);
            log.info("Opened risk review case {} for assessment {}", caseId, assessment.getAssessmentId());
        } catch (Exception ex) {
            log.error("Failed creating review case for assessment {}: {}", assessment.getAssessmentId(), ex.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public RiskAssessmentResultDto getAssessment(String assessmentId) {
        RiskAssessmentEntity assessment = riskAssessmentRepository.findByAssessmentId(assessmentId)
                .orElseThrow(() -> new IllegalArgumentException("Risk assessment not found: " + assessmentId));
        List<RiskSignalEntity> signals = riskSignalRepository.findByAssessmentIdOrderByScoreContributionDesc(assessmentId);
        return buildResultDto(assessment, signals);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RiskAssessmentResultDto> listAssessments(Pageable pageable, Long billingAccountId, RiskCategory category, RiskDecision decision) {
        Page<RiskAssessmentEntity> page;
        if (billingAccountId != null) {
            page = riskAssessmentRepository.findByBillingAccountId(billingAccountId, pageable);
        } else if (category != null) {
            page = riskAssessmentRepository.findByRiskCategory(category, pageable);
        } else if (decision != null) {
            page = riskAssessmentRepository.findByAppliedDecision(decision, pageable);
        } else {
            page = riskAssessmentRepository.findAll(pageable);
        }

        return page.map(a -> {
            List<RiskSignalEntity> signals = riskSignalRepository.findByAssessmentIdOrderByScoreContributionDesc(a.getAssessmentId());
            return buildResultDto(a, signals);
        });
    }

    private RiskAssessmentResultDto buildResultDto(RiskAssessmentEntity a, List<RiskSignalEntity> signals) {
        List<RiskSignalDto> signalDtos = signals != null ? signals.stream().map(s -> RiskSignalDto.builder()
                .signalId(s.getSignalId())
                .signalType(s.getSignalType())
                .signalCode(s.getSignalCode())
                .severity(s.getSeverity())
                .scoreContribution(s.getScoreContribution())
                .safeExplanation(s.getSafeExplanation())
                .evidenceReference(s.getEvidenceReference())
                .detectionTimestamp(s.getDetectionTimestamp())
                .build()).collect(Collectors.toList()) : new ArrayList<>();

        return RiskAssessmentResultDto.builder()
                .assessmentId(a.getAssessmentId())
                .assessmentType(a.getAssessmentType())
                .subjectType(a.getSubjectType())
                .subjectId(a.getSubjectId())
                .paymentOrderId(a.getPaymentOrderId())
                .paymentTransactionId(a.getPaymentTransactionId())
                .billingAccountId(a.getBillingAccountId())
                .companyId(a.getCompanyId())
                .userId(a.getUserId())
                .riskScore(a.getRiskScore())
                .riskCategory(a.getRiskCategory())
                .recommendedDecision(a.getRecommendedDecision())
                .appliedDecision(a.getAppliedDecision())
                .assessmentStatus(a.getAssessmentStatus())
                .policyId(a.getPolicyId())
                .policyVersion(a.getPolicyVersion())
                .processingDurationMs(a.getProcessingDurationMs())
                .correlationId(a.getCorrelationId())
                .clientIp(a.getClientIp())
                .safeSummary(a.getSafeSummary())
                .signals(signalDtos)
                .createdAt(a.getCreatedAt())
                .build();
    }
}
