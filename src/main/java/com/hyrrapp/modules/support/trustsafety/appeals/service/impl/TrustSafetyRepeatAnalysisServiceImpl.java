package com.hyrrapp.modules.support.trustsafety.appeals.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.RepeatAnalysisResponse;
import com.hyrrapp.modules.support.trustsafety.appeals.dto.ReviewRepeatAnalysisRequest;
import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyAppealEntity;
import com.hyrrapp.modules.support.trustsafety.appeals.entity.TrustSafetyRepeatAnalysisRecordEntity;
import com.hyrrapp.modules.support.trustsafety.appeals.repository.TrustSafetyAppealRepository;
import com.hyrrapp.modules.support.trustsafety.appeals.repository.TrustSafetyRepeatAnalysisRecordRepository;
import com.hyrrapp.modules.support.trustsafety.appeals.service.TrustSafetyRepeatAnalysisService;
import com.hyrrapp.modules.support.trustsafety.evidence.entity.TrustSafetyEnforcementActionEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.repository.TrustSafetyEnforcementActionRepository;
import com.hyrrapp.modules.support.trustsafety.sanitizer.TrustSafetySecretSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class TrustSafetyRepeatAnalysisServiceImpl implements TrustSafetyRepeatAnalysisService {

    private final TrustSafetyRepeatAnalysisRecordRepository repeatAnalysisRepository;
    private final TrustSafetyEnforcementActionRepository enforcementActionRepository;
    private final TrustSafetyAppealRepository appealRepository;
    private final SupportSecurityEvaluator securityEvaluator;
    private final TrustSafetySecretSanitizer secretSanitizer;

    private static final String HUMAN_REVIEW_NOTICE =
            "HUMAN VERIFICATION REQUIRED: Repeat-offender indicators are review aids and must never be used to automatically apply penalties, reject appeals, or restrict accounts without independent human adjudication.";

    @Override
    @Transactional
    public RepeatAnalysisResponse analyzeTarget(String targetType, Long targetId, UserPrincipal principal) {
        if (!securityEvaluator.canViewRepeatAnalysis()) {
            throw new AccessDeniedException("Access denied: cannot view repeat-offender analysis");
        }

        // Fetch historical enforcement actions for this target
        List<TrustSafetyEnforcementActionEntity> actions = enforcementActionRepository.findByTargetTypeAndTargetId(targetType, targetId);

        int executedCount = 0;
        int overturnedCount = 0;
        int pendingAppealsCount = 0;
        int substantiatedFindingCount = 0;
        Set<String> relatedInvestigations = new LinkedHashSet<>();
        String targetName = null;

        for (TrustSafetyEnforcementActionEntity action : actions) {
            if (targetName == null && action.getTargetName() != null) {
                targetName = action.getTargetName();
            }

            // Check if there are appeals associated with this action
            List<TrustSafetyAppealEntity> appeals = appealRepository.findByEnforcementActionId(action.getId());
            boolean isOverturned = false;
            boolean hasPendingAppeal = false;

            for (TrustSafetyAppealEntity appeal : appeals) {
                if ("OVERTURNED".equalsIgnoreCase(appeal.getFinalOutcome())) {
                    isOverturned = true;
                } else if (!"UPHELD".equalsIgnoreCase(appeal.getFinalOutcome()) && !"CLOSED_WITHOUT_DECISION".equalsIgnoreCase(appeal.getFinalOutcome()) && !"WITHDRAWN".equalsIgnoreCase(appeal.getFinalOutcome())) {
                    hasPendingAppeal = true;
                }
            }

            if (isOverturned) {
                // Strictly exclude overturned decisions from repeat-offender counting
                overturnedCount++;
            } else {
                if (hasPendingAppeal) {
                    pendingAppealsCount++;
                }
                if ("EXECUTED".equalsIgnoreCase(action.getStatus())) {
                    executedCount++;
                    substantiatedFindingCount++;
                    relatedInvestigations.add(action.getInvestigationReference());
                } else if ("APPROVED".equalsIgnoreCase(action.getStatus())) {
                    substantiatedFindingCount++;
                    relatedInvestigations.add(action.getInvestigationReference());
                }
            }
        }

        int qualifyingCount = executedCount;
        String flagReason = (qualifyingCount > 1)
                ? String.format("Target has %d qualifying historical enforcement outcomes across %d investigations (excluding %d overturned appeals)",
                        qualifyingCount, relatedInvestigations.size(), overturnedCount)
                : (qualifyingCount == 1
                        ? "Target has 1 active confirmed enforcement record"
                        : "No confirmed repeat enforcement patterns identified");

        String criteriaSummary = String.format(
                "Filter: Target type %s, ID %d. Qualifying source: confirmed EXECUTED/APPROVED enforcement actions. Excluded: unverified allegations, reports, and %d overturned decisions. Pending appeals distinguished: %d.",
                targetType, targetId, overturnedCount, pendingAppealsCount
        );

        TrustSafetyRepeatAnalysisRecordEntity record = TrustSafetyRepeatAnalysisRecordEntity.builder()
                .targetType(targetType)
                .targetId(targetId)
                .targetName(targetName != null ? targetName : (targetType + " #" + targetId))
                .qualifyingCaseCount(qualifyingCount)
                .substantiatedFindingCount(substantiatedFindingCount)
                .executedEnforcementCount(executedCount)
                .overturnedAppealsExcluded(overturnedCount)
                .pendingAppealsCount(pendingAppealsCount)
                .relatedInvestigationReferences(String.join(",", relatedInvestigations))
                .matchingCriteriaSummary(criteriaSummary)
                .patternFlagReason(flagReason)
                .confidenceAssessment("HUMAN_VERIFICATION_REQUIRED")
                .humanReviewed(false)
                .analyzedAt(LocalDateTime.now())
                .build();

        TrustSafetyRepeatAnalysisRecordEntity saved = repeatAnalysisRepository.save(record);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RepeatAnalysisResponse> getUnreviewedRepeatAnalyses(Pageable pageable) {
        if (!securityEvaluator.canViewRepeatAnalysis()) {
            throw new AccessDeniedException("Access denied: cannot view repeat analyses");
        }
        Page<TrustSafetyRepeatAnalysisRecordEntity> page = repeatAnalysisRepository.findByHumanReviewedFalse(pageable);
        return page.map(this::mapToResponse);
    }

    @Override
    @Transactional
    public RepeatAnalysisResponse recordHumanReview(Long analysisId, ReviewRepeatAnalysisRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canReviewRepeatAnalysis()) {
            throw new AccessDeniedException("Access denied: cannot record repeat-offender review notes");
        }

        TrustSafetyRepeatAnalysisRecordEntity record = repeatAnalysisRepository.findById(analysisId)
                .orElseThrow(() -> new ResourceNotFoundException("Repeat analysis record not found with id: " + analysisId));

        String reviewerId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";

        record.setHumanReviewed(true);
        record.setHumanReviewerId(reviewerId);
        record.setHumanReviewNotes(secretSanitizer.sanitize(request.getReviewNotes()));
        record.setHumanReviewedAt(LocalDateTime.now());

        TrustSafetyRepeatAnalysisRecordEntity saved = repeatAnalysisRepository.save(record);
        return mapToResponse(saved);
    }

    private RepeatAnalysisResponse mapToResponse(TrustSafetyRepeatAnalysisRecordEntity entity) {
        List<String> refs = (entity.getRelatedInvestigationReferences() != null && !entity.getRelatedInvestigationReferences().isBlank())
                ? Arrays.asList(entity.getRelatedInvestigationReferences().split(","))
                : Collections.emptyList();

        return RepeatAnalysisResponse.builder()
                .id(entity.getId())
                .targetType(entity.getTargetType())
                .targetId(entity.getTargetId())
                .targetName(entity.getTargetName())
                .qualifyingCaseCount(entity.getQualifyingCaseCount())
                .substantiatedFindingCount(entity.getSubstantiatedFindingCount())
                .executedEnforcementCount(entity.getExecutedEnforcementCount())
                .overturnedAppealsExcluded(entity.getOverturnedAppealsExcluded())
                .pendingAppealsCount(entity.getPendingAppealsCount())
                .relatedInvestigationReferences(refs)
                .matchingCriteriaSummary(entity.getMatchingCriteriaSummary())
                .patternFlagReason(entity.getPatternFlagReason())
                .confidenceAssessment(entity.getConfidenceAssessment())
                .humanReviewed(entity.getHumanReviewed())
                .humanReviewerId(entity.getHumanReviewerId())
                .humanReviewNotes(entity.getHumanReviewNotes())
                .humanReviewedAt(entity.getHumanReviewedAt())
                .analyzedAt(entity.getAnalyzedAt())
                .humanReviewNotice(HUMAN_REVIEW_NOTICE)
                .build();
    }
}
