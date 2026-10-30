package com.hyrrapp.modules.evaluation.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.metering.UsageMeteringService;
import com.hyrrapp.modules.billing.metering.dto.RecordUsageRequest;
import com.hyrrapp.modules.billing.quota.QuotaExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.evaluation.dto.*;
import com.hyrrapp.modules.evaluation.entity.*;
import com.hyrrapp.modules.evaluation.repository.EvaluationRevisionHistoryRepository;
import com.hyrrapp.modules.evaluation.repository.ScorecardRepository;
import com.hyrrapp.modules.evaluation.service.InterviewEvaluationEngine;
import com.hyrrapp.modules.evaluation.service.ScorecardService;
import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewAssignment;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.entity.InterviewEvaluationDraft;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.enums.AssignmentStatus;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import com.hyrrapp.modules.interview.repository.InterviewAssignmentRepository;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationDraftRepository;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor(onConstructor_ = @Autowired)
@Slf4j
public class InterviewEvaluationEngineImpl implements InterviewEvaluationEngine {

    private final InterviewRepository interviewRepository;
    private final InterviewAssignmentRepository interviewAssignmentRepository;
    private final InterviewEvaluationRepository interviewEvaluationRepository;
    private final InterviewEvaluationDraftRepository interviewEvaluationDraftRepository;
    private final EvaluationRevisionHistoryRepository evaluationRevisionHistoryRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ScorecardService scorecardService;
    private final ScorecardRepository scorecardRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final EntitlementEvaluationService entitlementEvaluationService;
    private final ObjectProvider<UsageMeteringService> usageMeteringServiceProvider;
    private final ObjectMapper objectMapper;

    public InterviewEvaluationEngineImpl(
            InterviewRepository interviewRepository,
            InterviewAssignmentRepository interviewAssignmentRepository,
            InterviewEvaluationRepository interviewEvaluationRepository,
            InterviewEvaluationDraftRepository interviewEvaluationDraftRepository,
            EvaluationRevisionHistoryRepository evaluationRevisionHistoryRepository,
            UserRepository userRepository,
            CompanyMemberRepository companyMemberRepository,
            ScorecardService scorecardService,
            ScorecardRepository scorecardRepository,
            ObjectMapper objectMapper
    ) {
        this(
                interviewRepository,
                interviewAssignmentRepository,
                interviewEvaluationRepository,
                interviewEvaluationDraftRepository,
                evaluationRevisionHistoryRepository,
                userRepository,
                companyMemberRepository,
                scorecardService,
                scorecardRepository,
                null,
                null,
                null,
                objectMapper
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ScorecardResponse getScorecardForInterview(Long interviewId, Long currentUserId) {
        User user = findUserById(currentUserId);
        Interview interview = findInterviewById(interviewId);
        validateTenantAccess(interview, user);

        Scorecard scorecard = scorecardService.getApplicableScorecardForInterview(interview);
        return scorecardService.getScorecardById(scorecard.getId(), interview.getCompanyId());
    }

    @Override
    @Transactional(readOnly = true)
    public StructuredEvaluationResponse getMyEvaluation(Long interviewId, Long currentUserId) {
        User user = findUserById(currentUserId);
        Interview interview = findInterviewById(interviewId);
        validateInterviewerAssignment(interview, user);

        // 1. Check submitted evaluation
        Optional<InterviewEvaluation> evalOpt = interviewEvaluationRepository
                .findByInterviewIdAndInterviewerId(interviewId, user.getId());
        if (evalOpt.isPresent()) {
            return mapEvaluationToResponse(evalOpt.get());
        }

        // 2. Check draft
        Optional<InterviewEvaluationDraft> draftOpt = interviewEvaluationDraftRepository
                .findByInterviewIdAndInterviewerId(interviewId, user.getId());
        if (draftOpt.isPresent()) {
            return mapDraftToResponse(draftOpt.get(), interview, user);
        }

        // 3. Not started
        Scorecard scorecard = scorecardService.getApplicableScorecardForInterview(interview);
        return StructuredEvaluationResponse.builder()
                .interviewId(interviewId)
                .interviewerId(user.getId())
                .interviewerName(user.getName())
                .interviewerEmail(user.getEmail())
                .scorecardId(scorecard.getId())
                .scorecardTitle(scorecard.getTitle())
                .scorecardVersion(scorecard.getVersion())
                .status(EvaluationStatus.NOT_STARTED)
                .isLocked(false)
                .build();
    }

    @Override
    @Transactional
    public StructuredEvaluationResponse saveDraft(Long interviewId, EvaluationDraftRequest request, Long currentUserId) {
        User user = findUserById(currentUserId);
        Interview interview = findInterviewById(interviewId);
        validateInterviewerAssignment(interview, user);

        Long companyId = interview.getCompanyId();
        if (companyId != null) {
            enforceFeatureAccess(companyId, "interview.evaluation.structured_scorecards", "Structured Rubrics & Scorecards");
        }

        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot evaluate a cancelled interview");
        }

        // Cannot overwrite a locked/submitted evaluation
        Optional<InterviewEvaluation> existing = interviewEvaluationRepository
                .findByInterviewIdAndInterviewerId(interviewId, user.getId());
        if (existing.isPresent() && Boolean.TRUE.equals(existing.get().getIsLocked())) {
            throw new IllegalStateException("Evaluation has already been submitted and is locked");
        }

        try {
            String json = objectMapper.writeValueAsString(request);
            InterviewEvaluationDraft draft = interviewEvaluationDraftRepository
                    .findByInterviewIdAndInterviewerId(interviewId, user.getId())
                    .orElse(InterviewEvaluationDraft.builder()
                            .interview(interview)
                            .interviewer(user)
                            .build());

            draft.setDraftDataJson(json);
            InterviewEvaluationDraft saved = interviewEvaluationDraftRepository.save(draft);
            log.info("Saved evaluation draft for interview ID {} by interviewer ID {}", interviewId, user.getId());
            return mapDraftToResponse(saved, interview, user);
        } catch (Exception ex) {
            throw new RuntimeException("Failed to serialize evaluation draft", ex);
        }
    }

    @Override
    @Transactional
    public StructuredEvaluationResponse submitEvaluation(Long interviewId, EvaluationSubmitRequest request, Long currentUserId) {
        User user = findUserById(currentUserId);
        Interview interview = findInterviewById(interviewId);
        validateInterviewerAssignment(interview, user);

        Long companyId = interview.getCompanyId();
        if (companyId != null) {
            enforceFeatureAccess(companyId, "interview.evaluation.structured_scorecards", "Structured Rubrics & Scorecards");
            enforceEvaluationLimit(companyId);
        }

        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot evaluate a cancelled interview");
        }

        // Prevent duplicate submissions if already locked
        Optional<InterviewEvaluation> existingEvalOpt = interviewEvaluationRepository
                .findByInterviewIdAndInterviewerId(interviewId, user.getId());

        if (existingEvalOpt.isPresent() && Boolean.TRUE.equals(existingEvalOpt.get().getIsLocked()) && existingEvalOpt.get().getStatus() == EvaluationStatus.SUBMITTED) {
            throw new DuplicateResourceException("You have already submitted an evaluation for this interview");
        }

        // Resolve applicable scorecard
        Scorecard scorecard = request.getScorecardId() != null
                ? scorecardRepository.findById(request.getScorecardId()).orElse(scorecardService.getApplicableScorecardForInterview(interview))
                : scorecardService.getApplicableScorecardForInterview(interview);

        // Validate Criteria Responses
        List<EvaluationCriterionResponseDto> responses = request.getCriterionResponses() != null
                ? request.getCriterionResponses()
                : new ArrayList<>();

        Map<Long, EvaluationCriterionResponseDto> responseMap = responses.stream()
                .filter(r -> r.getCriterionId() != null)
                .collect(Collectors.toMap(EvaluationCriterionResponseDto::getCriterionId, r -> r, (a, b) -> a));

        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal totalWeight = BigDecimal.ZERO;

        for (ScorecardCriterion criterion : scorecard.getCriteria()) {
            EvaluationCriterionResponseDto r = responseMap.get(criterion.getId());
            if (Boolean.TRUE.equals(criterion.getIsRequired())) {
                if (r == null || r.getScore() == null) {
                    throw new IllegalArgumentException("Criterion '" + criterion.getName() + "' is required and must be scored");
                }
            }
            if (r != null && r.getScore() != null) {
                if (r.getScore() < criterion.getRatingScaleMin() || r.getScore() > criterion.getRatingScaleMax()) {
                    throw new IllegalArgumentException("Score for '" + criterion.getName() + "' must be between "
                            + criterion.getRatingScaleMin() + " and " + criterion.getRatingScaleMax());
                }
                if (Boolean.TRUE.equals(criterion.getRequiresWrittenEvidence())) {
                    int minLen = criterion.getMinEvidenceLength() != null ? criterion.getMinEvidenceLength() : 20;
                    if (r.getEvidence() == null || r.getEvidence().trim().length() < minLen) {
                        throw new IllegalArgumentException("Criterion '" + criterion.getName() + "' requires written evidence of at least " + minLen + " characters");
                    }
                }
                BigDecimal weight = criterion.getWeight() != null ? criterion.getWeight() : BigDecimal.ONE;
                weightedSum = weightedSum.add(BigDecimal.valueOf(r.getScore()).multiply(weight));
                totalWeight = totalWeight.add(weight);
            }
        }

        // Calculate overall score
        BigDecimal calculatedOverallScore;
        if (totalWeight.compareTo(BigDecimal.ZERO) > 0) {
            calculatedOverallScore = weightedSum.divide(totalWeight, 1, RoundingMode.HALF_UP);
        } else {
            // Fallback for legacy request scores
            int tech = request.getTechnicalScore() != null ? request.getTechnicalScore() : 4;
            int comm = request.getCommunicationScore() != null ? request.getCommunicationScore() : 4;
            int prob = request.getProblemSolvingScore() != null ? request.getProblemSolvingScore() : 4;
            int sys = request.getSystemDesignScore() != null ? request.getSystemDesignScore() : 4;
            double avg = (tech + comm + prob + sys) / 4.0;
            calculatedOverallScore = BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP);
        }

        // Map subscores for legacy compatibility
        int techScore = request.getTechnicalScore() != null ? request.getTechnicalScore() : calculatedOverallScore.setScale(0, RoundingMode.HALF_UP).intValue();
        int commScore = request.getCommunicationScore() != null ? request.getCommunicationScore() : calculatedOverallScore.setScale(0, RoundingMode.HALF_UP).intValue();
        int probScore = request.getProblemSolvingScore() != null ? request.getProblemSolvingScore() : calculatedOverallScore.setScale(0, RoundingMode.HALF_UP).intValue();
        Integer sysScore = request.getSystemDesignScore() != null ? request.getSystemDesignScore() : calculatedOverallScore.setScale(0, RoundingMode.HALF_UP).intValue();

        String criterionJson = "[]";
        try {
            criterionJson = objectMapper.writeValueAsString(responses);
        } catch (Exception ex) {
            log.warn("Failed to serialize criterion responses: {}", ex.getMessage());
        }

        InterviewEvaluation evaluation;
        if (existingEvalOpt.isPresent()) {
            evaluation = existingEvalOpt.get();
            // Record historical revision if it was previously submitted
            if (evaluation.getStatus() == EvaluationStatus.REOPENED) {
                archiveHistory(evaluation, user.getId(), "Resubmission after audited reopening");
                evaluation.setVersion(evaluation.getVersion() != null ? evaluation.getVersion() + 1 : 2L);
            }
        } else {
            evaluation = new InterviewEvaluation();
            evaluation.setInterview(interview);
            evaluation.setInterviewer(user);
            evaluation.setVersion(1L);
        }

        evaluation.setScorecardId(scorecard.getId());
        evaluation.setScorecardVersion(scorecard.getVersion());
        evaluation.setCompanyId(companyId);
        evaluation.setIsConfidential(Boolean.TRUE.equals(request.getIsConfidential()));
        evaluation.setStatus(EvaluationStatus.SUBMITTED);
        evaluation.setIsLocked(true);
        evaluation.setTechnicalScore(techScore);
        evaluation.setCommunicationScore(commScore);
        evaluation.setProblemSolvingScore(probScore);
        evaluation.setSystemDesignScore(sysScore);
        evaluation.setOverallScore(calculatedOverallScore);
        evaluation.setRecommendation(request.getRecommendation());
        evaluation.setFeedback(request.getFeedback());
        evaluation.setStrengths(request.getStrengths());
        evaluation.setWeaknessesOrConcerns(request.getWeaknessesOrConcerns());
        evaluation.setCriterionResponsesJson(criterionJson);
        evaluation.setSubmittedAt(LocalDateTime.now());
        evaluation.setUpdatedAt(LocalDateTime.now());

        InterviewEvaluation saved = interviewEvaluationRepository.save(evaluation);

        // Delete any existing draft
        interviewEvaluationDraftRepository.deleteByInterviewIdAndInterviewerId(interviewId, user.getId());

        if (companyId != null && usageMeteringServiceProvider != null && usageMeteringServiceProvider.getIfAvailable() != null) {
            try {
                Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findByCompanyId(companyId);
                if (accountOpt.isPresent()) {
                    RecordUsageRequest usageReq = RecordUsageRequest.builder()
                            .billingAccountId(accountOpt.get().getId())
                            .companyId(companyId)
                            .userId(user.getId())
                            .metricKey("company.evaluations.submitted")
                            .quantity(BigDecimal.ONE)
                            .measurementUnit("evaluations")
                            .sourceType("API")
                            .idempotencyKey(UUID.randomUUID().toString())
                            .resourceId(String.valueOf(saved.getId()))
                            .build();
                    usageMeteringServiceProvider.getIfAvailable().recordUsage(usageReq);
                }
            } catch (Exception ex) {
                log.warn("Failed to record evaluation usage metric: {}", ex.getMessage());
            }
        }

        // Update interview status to COMPLETED if all assigned evaluators have submitted
        checkAndUpdateInterviewCompletion(interview);

        log.info("Successfully submitted structured evaluation ID {} for interview ID {} by interviewer ID {}",
                saved.getId(), interviewId, user.getId());
        return mapEvaluationToResponse(saved);
    }

    @Override
    @Transactional
    public StructuredEvaluationResponse reopenEvaluation(Long interviewId, Long interviewerId, EvaluationReopenRequest request, Long currentUserId) {
        User user = findUserById(currentUserId);
        Interview interview = findInterviewById(interviewId);
        validateRecruiterOrAdminAccess(interview, user);

        InterviewEvaluation evaluation = interviewEvaluationRepository
                .findByInterviewIdAndInterviewerId(interviewId, interviewerId)
                .orElseThrow(() -> new ResourceNotFoundException("Evaluation not found for interviewer ID: " + interviewerId));

        if (request.getReason() == null || request.getReason().trim().length() < 5) {
            throw new IllegalArgumentException("A valid justification reason is mandatory to reopen an evaluation");
        }

        // Archive previous submitted version
        archiveHistory(evaluation, user.getId(), request.getReason());

        evaluation.setStatus(EvaluationStatus.REOPENED);
        evaluation.setIsLocked(false);
        evaluation.setReopenedAt(LocalDateTime.now());
        evaluation.setReopenedByUserId(user.getId());
        evaluation.setReopenReason(request.getReason());
        evaluation.setUpdatedAt(LocalDateTime.now());

        InterviewEvaluation saved = interviewEvaluationRepository.save(evaluation);
        log.info("Reopened evaluation ID {} for interview ID {} by user ID {}. Reason: {}",
                saved.getId(), interviewId, user.getId(), request.getReason());
        return mapEvaluationToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EvaluationCompletenessResponse getEvaluationCompleteness(Long interviewId, Long currentUserId) {
        User user = findUserById(currentUserId);
        Interview interview = findInterviewById(interviewId);
        validateTenantAccess(interview, user);

        List<InterviewAssignment> assignments = interviewAssignmentRepository.findByInterviewId(interviewId);
        List<InterviewEvaluation> evaluations = interviewEvaluationRepository.findByInterviewId(interviewId);

        Set<Long> submittedInterviewerIds = evaluations.stream()
                .filter(e -> e.getStatus() == EvaluationStatus.SUBMITTED)
                .map(e -> e.getInterviewer().getId())
                .collect(Collectors.toSet());

        List<InterviewAssignment> activePanel = assignments.stream()
                .filter(a -> a.getStatus() == AssignmentStatus.ASSIGNED)
                .collect(Collectors.toList());

        int assignedCount = activePanel.size();
        if (assignedCount == 0 && interview.getInterviewer() != null) {
            assignedCount = 1;
        }

        List<Long> outstandingIds = new ArrayList<>();
        List<String> outstandingNames = new ArrayList<>();

        if (!activePanel.isEmpty()) {
            for (InterviewAssignment a : activePanel) {
                if (!submittedInterviewerIds.contains(a.getInterviewerId())) {
                    outstandingIds.add(a.getInterviewerId());
                    outstandingNames.add(a.getInterviewer().getName());
                }
            }
        } else if (interview.getInterviewer() != null && !submittedInterviewerIds.contains(interview.getInterviewer().getId())) {
            outstandingIds.add(interview.getInterviewer().getId());
            outstandingNames.add(interview.getInterviewer().getName());
        }

        int submittedCount = submittedInterviewerIds.size();
        EvaluationCompletenessStatus status;
        if (submittedCount == 0) {
            status = EvaluationCompletenessStatus.NOT_EVALUATED;
        } else if (submittedCount < assignedCount) {
            status = EvaluationCompletenessStatus.PARTIALLY_EVALUATED;
        } else {
            status = EvaluationCompletenessStatus.FULLY_EVALUATED;
        }

        return EvaluationCompletenessResponse.builder()
                .interviewId(interviewId)
                .companyId(interview.getCompanyId())
                .roundName(interview.getRound() != null ? interview.getRound().name() : "Round")
                .completenessStatus(status)
                .isComplete(status == EvaluationCompletenessStatus.FULLY_EVALUATED)
                .assignedCount(assignedCount)
                .requiredCount(assignedCount)
                .submittedCount(submittedCount)
                .outstandingInterviewerIds(outstandingIds)
                .outstandingInterviewerNames(outstandingNames)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public EvaluationSummaryContract getEvaluationSummaryForHiringDecision(Long interviewId, Long currentUserId) {
        User user = findUserById(currentUserId);
        Interview interview = findInterviewById(interviewId);
        validateTenantAccess(interview, user);

        // Blind review check for interviewers (REC-006)
        boolean isInterviewer = user.getRole() == Role.INTERVIEWER;
        if (isInterviewer) {
            Optional<InterviewEvaluation> myEval = interviewEvaluationRepository
                    .findByInterviewIdAndInterviewerId(interviewId, user.getId());
            if (myEval.isEmpty() || myEval.get().getStatus() != EvaluationStatus.SUBMITTED) {
                // Return masked summary
                return EvaluationSummaryContract.builder()
                        .interviewId(interviewId)
                        .applicationId(interview.getApplicationId())
                        .companyId(interview.getCompanyId())
                        .roundName(interview.getRound() != null ? interview.getRound().name() : "Round")
                        .completenessStatus(EvaluationCompletenessStatus.NOT_EVALUATED)
                        .isComplete(false)
                        .submittedEvaluations(Collections.emptyList())
                        .isLockedForHiringDecision(false)
                        .build();
            }
        }

        EvaluationCompletenessResponse completeness = getEvaluationCompleteness(interviewId, currentUserId);
        List<InterviewEvaluation> submittedEvals = interviewEvaluationRepository.findByInterviewId(interviewId).stream()
                .filter(e -> e.getStatus() == EvaluationStatus.SUBMITTED)
                .collect(Collectors.toList());

        BigDecimal totalScore = BigDecimal.ZERO;
        Map<EvaluationRecommendation, Integer> recommendationCounts = new EnumMap<>(EvaluationRecommendation.class);

        List<StructuredEvaluationResponse> evalResponses = new ArrayList<>();
        for (InterviewEvaluation eval : submittedEvals) {
            evalResponses.add(mapEvaluationToResponse(eval));
            if (eval.getOverallScore() != null) {
                totalScore = totalScore.add(eval.getOverallScore());
            }
            if (eval.getRecommendation() != null) {
                recommendationCounts.put(eval.getRecommendation(), recommendationCounts.getOrDefault(eval.getRecommendation(), 0) + 1);
            }
        }

        BigDecimal aggregateScore = null;
        if (!submittedEvals.isEmpty()) {
            aggregateScore = totalScore.divide(BigDecimal.valueOf(submittedEvals.size()), 1, RoundingMode.HALF_UP);
        }

        EvaluationRecommendation consensusRecommendation = calculateConsensus(recommendationCounts);

        InterviewRoundType roundType = interview.getRound() != null ? mapInterviewRoundToType(interview.getRound()) : InterviewRoundType.TECHNICAL;

        return EvaluationSummaryContract.builder()
                .interviewId(interviewId)
                .applicationId(interview.getApplicationId())
                .companyId(interview.getCompanyId())
                .roundName(interview.getRound() != null ? interview.getRound().name() : "Interview")
                .roundType(roundType)
                .completenessStatus(completeness.getCompletenessStatus())
                .isComplete(completeness.getIsComplete())
                .assignedInterviewerCount(completeness.getAssignedCount())
                .requiredEvaluationCount(completeness.getRequiredCount())
                .submittedEvaluationCount(completeness.getSubmittedCount())
                .aggregateScore(aggregateScore)
                .consensusRecommendation(consensusRecommendation)
                .submittedEvaluations(evalResponses)
                .outstandingInterviewerNames(completeness.getOutstandingInterviewerNames())
                .isLockedForHiringDecision(completeness.getIsComplete())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StructuredEvaluationResponse> getEvaluationsForInterview(Long interviewId, Long currentUserId) {
        User user = findUserById(currentUserId);
        Interview interview = findInterviewById(interviewId);
        validateTenantAccess(interview, user);

        // Blind review check for interviewers (REC-006)
        if (user.getRole() == Role.INTERVIEWER) {
            Optional<InterviewEvaluation> myEval = interviewEvaluationRepository
                    .findByInterviewIdAndInterviewerId(interviewId, user.getId());
            if (myEval.isEmpty() || myEval.get().getStatus() != EvaluationStatus.SUBMITTED) {
                // If interviewer hasn't submitted, only their own draft/evaluation is visible; peer evaluations are blind
                return myEval.map(e -> List.of(mapEvaluationToResponse(e))).orElse(Collections.emptyList());
            }
        }

        List<InterviewEvaluation> list = interviewEvaluationRepository.findByInterviewId(interviewId);
        return list.stream()
                .filter(e -> e.getStatus() == EvaluationStatus.SUBMITTED || e.getStatus() == EvaluationStatus.REOPENED)
                .map(this::mapEvaluationToResponse)
                .collect(Collectors.toList());
    }

    private void archiveHistory(InterviewEvaluation eval, Long actorUserId, String reason) {
        EvaluationRevisionHistory history = EvaluationRevisionHistory.builder()
                .evaluationId(eval.getId())
                .interviewId(eval.getInterview().getId())
                .interviewerId(eval.getInterviewer().getId())
                .version(eval.getVersion() != null ? eval.getVersion().intValue() : 1)
                .technicalScore(eval.getTechnicalScore())
                .communicationScore(eval.getCommunicationScore())
                .problemSolvingScore(eval.getProblemSolvingScore())
                .systemDesignScore(eval.getSystemDesignScore())
                .overallScore(eval.getOverallScore())
                .recommendation(eval.getRecommendation())
                .feedback(eval.getFeedback())
                .strengths(eval.getStrengths())
                .weaknessesOrConcerns(eval.getWeaknessesOrConcerns())
                .criterionResponsesJson(eval.getCriterionResponsesJson())
                .submittedAt(eval.getSubmittedAt() != null ? eval.getSubmittedAt() : LocalDateTime.now())
                .supersededAt(LocalDateTime.now())
                .supersededByUserId(actorUserId)
                .reopenReason(reason)
                .build();

        evaluationRevisionHistoryRepository.save(history);
        log.info("Archived evaluation revision history version {} for evaluation ID {}", history.getVersion(), eval.getId());
    }

    private void checkAndUpdateInterviewCompletion(Interview interview) {
        List<InterviewAssignment> assignments = interviewAssignmentRepository.findByInterviewId(interview.getId());
        List<InterviewEvaluation> evals = interviewEvaluationRepository.findByInterviewId(interview.getId());

        long activePanelCount = assignments.stream()
                .filter(a -> a.getStatus() == AssignmentStatus.ASSIGNED)
                .count();

        long submittedCount = evals.stream()
                .filter(e -> e.getStatus() == EvaluationStatus.SUBMITTED)
                .count();

        if (activePanelCount == 0 && interview.getInterviewer() != null) {
            activePanelCount = 1;
        }

        if (submittedCount >= activePanelCount && activePanelCount > 0) {
            interview.setStatus(InterviewStatus.COMPLETED);
            interviewRepository.save(interview);
            log.info("All {} evaluations submitted. Interview ID {} updated to COMPLETED", submittedCount, interview.getId());
        }
    }

    private EvaluationRecommendation calculateConsensus(Map<EvaluationRecommendation, Integer> counts) {
        if (counts.isEmpty()) {
            return null;
        }
        if (counts.getOrDefault(EvaluationRecommendation.NO_HIRE, 0) > 0) {
            return EvaluationRecommendation.NO_HIRE;
        }
        if (counts.getOrDefault(EvaluationRecommendation.HOLD, 0) > 0) {
            return EvaluationRecommendation.HOLD;
        }
        if (counts.getOrDefault(EvaluationRecommendation.STRONG_HIRE, 0) > 0 && counts.size() == 1) {
            return EvaluationRecommendation.STRONG_HIRE;
        }
        if (counts.getOrDefault(EvaluationRecommendation.HIRE, 0) > 0 || counts.getOrDefault(EvaluationRecommendation.STRONG_HIRE, 0) > 0) {
            return EvaluationRecommendation.HIRE;
        }
        return EvaluationRecommendation.CONSIDER;
    }

    private User findUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
    }

    private Interview findInterviewById(Long interviewId) {
        return interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + interviewId));
    }

    private void validateInterviewerAssignment(Interview interview, User user) {
        if (user.getRole() == Role.USER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Candidates cannot access evaluation features");
        }

        // Assigned in interview_assignments
        boolean isAssigned = interviewAssignmentRepository.existsByInterviewIdAndInterviewerId(interview.getId(), user.getId());
        // Assigned directly as interviewer_id on interview
        boolean isDirectInterviewer = interview.getInterviewer() != null && interview.getInterviewer().getId().equals(user.getId());

        if (!isAssigned && !isDirectInterviewer) {
            // Also allow Company Admin / Owner / Super Admin
            boolean isAdmin = user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN
                    || user.getRole() == Role.COMPANY_ADMIN || user.getRole() == Role.COMPANY_OWNER;
            if (!isAdmin) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User is not an assigned interviewer for this interview");
            }
        }
    }

    private void validateTenantAccess(Interview interview, User user) {
        if (user.getRole() == Role.USER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Candidates cannot access internal interview evaluations");
        }
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (interview.getCompanyId() != null) {
            boolean belongsToCompany = user.getCompanyMembers().stream()
                    .anyMatch(m -> m.getCompany() != null && interview.getCompanyId().equals(m.getCompany().getId()));
            boolean isAssigned = interviewAssignmentRepository.existsByInterviewIdAndInterviewerId(interview.getId(), user.getId())
                    || (interview.getInterviewer() != null && interview.getInterviewer().getId().equals(user.getId()));
            if (!belongsToCompany && !isAssigned) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized to access interview evaluations for this company");
            }
        }
    }

    private void validateRecruiterOrAdminAccess(Interview interview, User user) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        boolean isPrivileged = user.getRole() == Role.RECRUITER || user.getRole() == Role.COMPANY_ADMIN || user.getRole() == Role.COMPANY_OWNER;
        if (!isPrivileged) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only recruiters or company admins may reopen an evaluation");
        }
        validateTenantAccess(interview, user);
    }

    private StructuredEvaluationResponse mapEvaluationToResponse(InterviewEvaluation eval) {
        List<EvaluationCriterionResponseDto> criteriaResponses = new ArrayList<>();
        if (eval.getCriterionResponsesJson() != null && !eval.getCriterionResponsesJson().isBlank()) {
            try {
                criteriaResponses = objectMapper.readValue(eval.getCriterionResponsesJson(), new TypeReference<List<EvaluationCriterionResponseDto>>() {});
            } catch (Exception ignored) {}
        }

        String scorecardTitle = null;
        if (eval.getScorecardId() != null) {
            scorecardTitle = scorecardRepository.findById(eval.getScorecardId()).map(Scorecard::getTitle).orElse(null);
        }

        return StructuredEvaluationResponse.builder()
                .id(eval.getId())
                .interviewId(eval.getInterview().getId())
                .interviewerId(eval.getInterviewer().getId())
                .interviewerName(eval.getInterviewer().getName())
                .interviewerEmail(eval.getInterviewer().getEmail())
                .scorecardId(eval.getScorecardId())
                .scorecardTitle(scorecardTitle)
                .scorecardVersion(eval.getScorecardVersion())
                .status(eval.getStatus())
                .isLocked(eval.getIsLocked())
                .technicalScore(eval.getTechnicalScore())
                .communicationScore(eval.getCommunicationScore())
                .problemSolvingScore(eval.getProblemSolvingScore())
                .systemDesignScore(eval.getSystemDesignScore())
                .overallScore(eval.getOverallScore())
                .recommendation(eval.getRecommendation())
                .feedback(eval.getFeedback())
                .strengths(eval.getStrengths())
                .weaknessesOrConcerns(eval.getWeaknessesOrConcerns())
                .isConfidential(eval.getIsConfidential())
                .criterionResponses(criteriaResponses)
                .version(eval.getVersion())
                .submittedAt(eval.getSubmittedAt())
                .updatedAt(eval.getUpdatedAt())
                .reopenedAt(eval.getReopenedAt())
                .reopenReason(eval.getReopenReason())
                .build();
    }

    private StructuredEvaluationResponse mapDraftToResponse(InterviewEvaluationDraft draft, Interview interview, User user) {
        EvaluationDraftRequest draftData = null;
        if (draft.getDraftDataJson() != null && !draft.getDraftDataJson().isBlank()) {
            try {
                draftData = objectMapper.readValue(draft.getDraftDataJson(), EvaluationDraftRequest.class);
            } catch (Exception ignored) {}
        }

        return StructuredEvaluationResponse.builder()
                .interviewId(interview.getId())
                .interviewerId(user.getId())
                .interviewerName(user.getName())
                .interviewerEmail(user.getEmail())
                .scorecardId(draftData != null ? draftData.getScorecardId() : null)
                .scorecardVersion(draftData != null && draftData.getScorecardVersion() != null ? draftData.getScorecardVersion() : 1)
                .status(EvaluationStatus.DRAFT)
                .isLocked(false)
                .recommendation(draftData != null ? draftData.getRecommendation() : null)
                .feedback(draftData != null ? draftData.getFeedback() : null)
                .strengths(draftData != null ? draftData.getStrengths() : null)
                .weaknessesOrConcerns(draftData != null ? draftData.getWeaknessesOrConcerns() : null)
                .criterionResponses(draftData != null ? draftData.getCriterionResponses() : Collections.emptyList())
                .technicalScore(draftData != null ? draftData.getTechnicalScore() : null)
                .communicationScore(draftData != null ? draftData.getCommunicationScore() : null)
                .problemSolvingScore(draftData != null ? draftData.getProblemSolvingScore() : null)
                .systemDesignScore(draftData != null ? draftData.getSystemDesignScore() : null)
                .updatedAt(draft.getUpdatedAt())
                .build();
    }

    private InterviewRoundType mapInterviewRoundToType(com.hyrrapp.modules.interview.entity.InterviewRound round) {
        return switch (round) {
            case HR -> InterviewRoundType.RECRUITER_SCREEN;
            case TECHNICAL -> InterviewRoundType.TECHNICAL;
            case MANAGERIAL -> InterviewRoundType.HIRING_MANAGER;
            case FINAL -> InterviewRoundType.FINAL;
            default -> InterviewRoundType.TECHNICAL;
        };
    }

    private void enforceFeatureAccess(Long companyId, String featureCode, String featureName) {
        if (billingAccountRepository != null && companyId != null) {
            Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findByCompanyId(companyId);
            if (accountOpt.isPresent()) {
                Long billingAccountId = accountOpt.get().getId();
                if (!entitlementEvaluationService.hasCapability(billingAccountId, featureCode)) {
                    throw new FeatureNotEntitledException(featureCode, billingAccountId,
                            "Company subscription is not entitled to " + featureName + " [" + featureCode + "]");
                }
            }
        }
    }

    private void enforceEvaluationLimit(Long companyId) {
        if (billingAccountRepository != null && companyId != null) {
            Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findByCompanyId(companyId);
            if (accountOpt.isPresent()) {
                Long billingAccountId = accountOpt.get().getId();
                long limit = entitlementEvaluationService.getNumericLimit(billingAccountId, "interview.evaluation.monthly_evaluation_limit");
                if (limit > 0) {
                    long currentCount = interviewEvaluationRepository.countByCompanyId(companyId);
                    if (currentCount >= limit) {
                        throw new QuotaExceededException("company.evaluations.submitted",
                                BigDecimal.valueOf(currentCount),
                                BigDecimal.valueOf(limit),
                                BigDecimal.ONE);
                    }
                }
            }
        }
    }
}
