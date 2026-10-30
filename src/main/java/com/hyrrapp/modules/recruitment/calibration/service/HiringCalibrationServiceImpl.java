package com.hyrrapp.modules.recruitment.calibration.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.evaluation.dto.EvaluationCriterionResponseDto;
import com.hyrrapp.modules.evaluation.entity.Scorecard;
import com.hyrrapp.modules.evaluation.entity.ScorecardCriterion;
import com.hyrrapp.modules.evaluation.repository.ScorecardCriterionRepository;
import com.hyrrapp.modules.evaluation.repository.ScorecardRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationDraftRepository;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.calibration.dto.*;
import com.hyrrapp.modules.recruitment.calibration.entity.*;
import com.hyrrapp.modules.recruitment.calibration.enums.*;
import com.hyrrapp.modules.recruitment.calibration.repository.*;
import com.hyrrapp.modules.recruitment.dto.HiringDecisionDto;
import com.hyrrapp.modules.recruitment.dto.HiringDecisionRequest;
import com.hyrrapp.modules.recruitment.entity.HiringDecision;
import com.hyrrapp.modules.recruitment.fairhiring.service.FairHiringService;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionRepository;
import com.hyrrapp.modules.recruitment.service.HiringDecisionEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class HiringCalibrationServiceImpl implements HiringCalibrationService {

    private final HiringCalibrationWorkspaceRepository workspaceRepository;
    private final CalibrationDiscussionTopicRepository topicRepository;
    private final CalibrationDiscussionCommentRepository commentRepository;
    private final CalibrationActionItemRepository actionItemRepository;
    private final CalibrationConsensusHistoryRepository historyRepository;

    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final InterviewEvaluationRepository interviewEvaluationRepository;
    private final InterviewEvaluationDraftRepository interviewEvaluationDraftRepository;
    private final ScorecardRepository scorecardRepository;
    private final ScorecardCriterionRepository scorecardCriterionRepository;
    private final HiringDecisionRepository hiringDecisionRepository;
    private final HiringDecisionEngine hiringDecisionEngine;

    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final FeatureEntitlementMatrixService featureEntitlementMatrixService;
    private final FairHiringService fairHiringService;
    private final ObjectMapper objectMapper;

    // =========================================================================
    // 1. WORKSPACE LIFECYCLE
    // =========================================================================

    @Override
    @Transactional
    public CalibrationWorkspaceDto getOrCreateWorkspace(Long companyId, Long applicationId, User caller) {
        validateWorkspaceAccess(companyId, caller);

        JobApplication app = jobApplicationRepository.findByIdAndCompanyId(applicationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found for company " + companyId));

        HiringCalibrationWorkspace workspace = workspaceRepository.findByCompanyIdAndApplicationId(companyId, applicationId)
                .orElseGet(() -> {
                    HiringCalibrationWorkspace newWorkspace = HiringCalibrationWorkspace.builder()
                            .companyId(companyId)
                            .applicationId(applicationId)
                            .jobId(app.getJobId() != null ? app.getJobId() : 0L)
                            .consensusStatus(ConsensusStatus.PENDING_REVIEWS)
                            .decisionReadinessStatus(DecisionReadinessStatus.NOT_READY)
                            .build();
                    return workspaceRepository.save(newWorkspace);
                });

        return buildWorkspaceDto(workspace, app, caller);
    }

    @Override
    @Transactional(readOnly = true)
    public CalibrationWorkspaceDto getWorkspaceById(Long companyId, Long workspaceId, User caller) {
        validateWorkspaceAccess(companyId, caller);

        HiringCalibrationWorkspace workspace = workspaceRepository.findByIdAndCompanyId(workspaceId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Calibration workspace not found"));

        JobApplication app = jobApplicationRepository.findByIdAndCompanyId(workspace.getApplicationId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found"));

        return buildWorkspaceDto(workspace, app, caller);
    }

    // =========================================================================
    // 2. REVIEWER PROGRESS & SCORECARD COMPARISON MATRIX
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<ReviewerProgressDto> getReviewerProgress(Long companyId, Long workspaceId, User caller) {
        validateWorkspaceAccess(companyId, caller);

        HiringCalibrationWorkspace workspace = workspaceRepository.findByIdAndCompanyId(workspaceId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Calibration workspace not found"));

        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(workspace.getApplicationId());
        List<CalibrationActionItem> pendingActions = actionItemRepository.findByWorkspaceIdAndStatus(workspaceId, ActionItemStatus.PENDING);

        List<ReviewerProgressDto> progressList = new ArrayList<>();

        for (Interview interview : interviews) {
            User interviewer = interview.getInterviewer();
            Long interviewerId = interviewer != null ? interviewer.getId() : null;
            String interviewerName = interviewer != null ? resolveDisplayName(interviewer) : interview.getInterviewerName();
            String interviewerEmail = interviewer != null ? interviewer.getEmail() : interview.getInterviewerEmail();

            List<InterviewEvaluation> evals = interviewEvaluationRepository.findByInterviewId(interview.getId());
            Optional<InterviewEvaluation> latestEval = evals.stream().findFirst();

            boolean hasSubmitted = latestEval.isPresent() && latestEval.get().getStatus() != null;
            boolean hasDraft = (interviewerId != null) && interviewEvaluationDraftRepository.findByInterviewIdAndInterviewerId(interview.getId(), interviewerId).isPresent();
            boolean hasClarification = (interviewerId != null) && pendingActions.stream().anyMatch(a -> interviewerId.equals(a.getAssignedToUserId()));

            ReviewerProgressState state;
            if (hasSubmitted) {
                state = ReviewerProgressState.COMPLETED;
            } else if (hasClarification) {
                state = ReviewerProgressState.CLARIFICATION_REQUESTED;
            } else if (hasDraft) {
                state = ReviewerProgressState.IN_PROGRESS;
            } else {
                state = ReviewerProgressState.NOT_STARTED;
            }

            ReviewerProgressDto dto = ReviewerProgressDto.builder()
                    .interviewerId(interviewerId)
                    .interviewerName(interviewerName != null ? interviewerName : "Reviewer")
                    .interviewerEmail(interviewerEmail)
                    .roundName(interview.getRound() != null ? interview.getRound().name() : "ROUND_1")
                    .roundType(interview.getInterviewType() != null ? interview.getInterviewType().name() : "GENERAL")
                    .interviewId(interview.getId())
                    .interviewStatus(interview.getStatus() != null ? interview.getStatus().name() : "SCHEDULED")
                    .scheduledAt(interview.getScheduledAt())
                    .state(state.name())
                    .hasSubmittedEvaluation(hasSubmitted)
                    .overallScore(latestEval.map(InterviewEvaluation::getOverallScore).orElse(null))
                    .recommendation(latestEval.map(e -> e.getRecommendation() != null ? e.getRecommendation().name() : null).orElse(null))
                    .submittedAt(latestEval.map(InterviewEvaluation::getSubmittedAt).orElse(null))
                    .build();

            progressList.add(dto);
        }

        return progressList;
    }

    @Override
    @Transactional(readOnly = true)
    public EvaluationComparisonMatrixDto getEvaluationComparisonMatrix(Long companyId, Long workspaceId, User caller) {
        validateWorkspaceAccess(companyId, caller);

        HiringCalibrationWorkspace workspace = workspaceRepository.findByIdAndCompanyId(workspaceId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Calibration workspace not found"));

        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(workspace.getApplicationId());

        // Gather all submitted evaluations across rounds
        List<InterviewEvaluation> submittedEvaluations = new ArrayList<>();
        Map<Long, String> interviewerRoundMap = new HashMap<>();

        for (Interview interview : interviews) {
            List<InterviewEvaluation> evals = interviewEvaluationRepository.findByInterviewId(interview.getId());
            for (InterviewEvaluation eval : evals) {
                submittedEvaluations.add(eval);
                if (eval.getInterviewer() != null) {
                    interviewerRoundMap.put(eval.getInterviewer().getId(), interview.getRound() != null ? interview.getRound().name() : "INTERVIEW");
                }
            }
        }

        Long primaryScorecardId = null;
        for (InterviewEvaluation eval : submittedEvaluations) {
            if (eval.getScorecardId() != null) {
                primaryScorecardId = eval.getScorecardId();
                break;
            }
        }

        String scorecardName = "Standard Structured Scorecard";
        List<ScorecardCriterion> criteriaList = new ArrayList<>();
        if (primaryScorecardId != null) {
            Optional<Scorecard> scOpt = scorecardRepository.findById(primaryScorecardId);
            if (scOpt.isPresent()) {
                scorecardName = scOpt.get().getTitle();
            }
            criteriaList = scorecardCriterionRepository.findByScorecardIdOrderBySequenceOrderAsc(primaryScorecardId);
        }

        List<ScorecardCriterionComparisonDto> comparisonDtos = new ArrayList<>();
        int agreements = 0;
        int minorVariances = 0;
        int materialDisagreements = 0;
        int missingCount = 0;

        for (ScorecardCriterion criterion : criteriaList) {
            List<ReviewerAssessmentItemDto> assessments = new ArrayList<>();
            List<Integer> ratings = new ArrayList<>();

            for (InterviewEvaluation eval : submittedEvaluations) {
                User interviewer = eval.getInterviewer();
                Long interviewerId = interviewer != null ? interviewer.getId() : null;
                String interviewerName = interviewer != null ? resolveDisplayName(interviewer) : "Reviewer";
                String roundName = interviewerId != null ? interviewerRoundMap.getOrDefault(interviewerId, "ROUND") : "ROUND";

                Integer rating = null;
                String evidence = null;

                // Parse criterion responses JSON
                List<EvaluationCriterionResponseDto> parsed = parseCriterionResponses(eval.getCriterionResponsesJson());
                for (EvaluationCriterionResponseDto resp : parsed) {
                    if (resp.getCriterionId() != null && resp.getCriterionId().equals(criterion.getId())) {
                        rating = resp.getScore();
                        evidence = resp.getEvidence();
                        break;
                    }
                }

                if (rating == null) {
                    // Fallback to overall score or technical score
                    rating = eval.getTechnicalScore();
                }

                if (rating != null) {
                    ratings.add(rating);
                }

                boolean sufficient = !criterion.getRequiresWrittenEvidence() || (evidence != null && evidence.trim().length() >= 10);

                assessments.add(ReviewerAssessmentItemDto.builder()
                        .interviewerId(interviewerId)
                        .interviewerName(interviewerName)
                        .roundName(roundName)
                        .rating(rating)
                        .writtenEvidence(evidence != null ? evidence : eval.getFeedback())
                        .evidenceSufficient(sufficient)
                        .build());
            }

            // Determine verdict strictly rule-based (Zero AI)
            CriterionComparisonVerdict verdict;
            String disparityDetails = null;

            if (ratings.isEmpty()) {
                verdict = CriterionComparisonVerdict.MISSING_EVALUATION;
                disparityDetails = "No ratings submitted yet for this criterion";
                missingCount++;
            } else {
                int minRating = ratings.stream().min(Integer::compare).orElse(0);
                int maxRating = ratings.stream().max(Integer::compare).orElse(0);
                int variance = maxRating - minRating;

                if (variance == 0) {
                    verdict = CriterionComparisonVerdict.AGREEMENT;
                    disparityDetails = "Unanimous rating of " + minRating + "/" + criterion.getRatingScaleMax();
                    agreements++;
                } else if (variance == 1) {
                    verdict = CriterionComparisonVerdict.MINOR_VARIANCE;
                    disparityDetails = "Minor variance (Ratings range: " + minRating + " to " + maxRating + ")";
                    minorVariances++;
                } else {
                    verdict = CriterionComparisonVerdict.MATERIAL_DISAGREEMENT;
                    disparityDetails = "Material disparity of " + variance + " scale points (" + minRating + " vs " + maxRating + "). Recommended for calibration discussion.";
                    materialDisagreements++;
                }
            }

            comparisonDtos.add(ScorecardCriterionComparisonDto.builder()
                    .criterionId(criterion.getId())
                    .criterionName(criterion.getName())
                    .category(criterion.getCategory() != null ? criterion.getCategory().name() : "GENERAL")
                    .description(criterion.getDescription())
                    .scaleMin(criterion.getRatingScaleMin())
                    .scaleMax(criterion.getRatingScaleMax())
                    .requiresWrittenEvidence(Boolean.TRUE.equals(criterion.getRequiresWrittenEvidence()))
                    .verdict(verdict.name())
                    .disparityDetails(disparityDetails)
                    .reviewerAssessments(assessments)
                    .build());
        }

        return EvaluationComparisonMatrixDto.builder()
                .applicationId(workspace.getApplicationId())
                .scorecardId(primaryScorecardId)
                .scorecardName(scorecardName)
                .totalCriteriaCount(criteriaList.size())
                .agreementsCount(agreements)
                .minorVariancesCount(minorVariances)
                .materialDisagreementsCount(materialDisagreements)
                .missingEvaluationsCount(missingCount)
                .criteria(comparisonDtos)
                .build();
    }

    // =========================================================================
    // 3. DISCUSSION TOPICS & COMMENTS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<DiscussionTopicDto> getDiscussionTopics(Long companyId, Long workspaceId, User caller) {
        validateWorkspaceAccess(companyId, caller);

        workspaceRepository.findByIdAndCompanyId(workspaceId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Calibration workspace not found"));

        List<CalibrationDiscussionTopic> topics = topicRepository.findByWorkspaceIdOrderByCreatedAtAsc(workspaceId);

        return topics.stream().map(t -> {
            List<DiscussionCommentDto> comments = commentRepository.findByTopicIdOrderByCreatedAtAsc(t.getId())
                    .stream()
                    .map(c -> DiscussionCommentDto.builder()
                            .id(c.getId())
                            .topicId(t.getId())
                            .authorUserId(c.getAuthorUserId())
                            .authorName(resolveUserName(c.getAuthorUserId()))
                            .commentText(c.getCommentText())
                            .agreementFlag(c.getAgreementFlag() != null ? c.getAgreementFlag().name() : "NONE")
                            .createdAt(c.getCreatedAt())
                            .build())
                    .collect(Collectors.toList());

            return DiscussionTopicDto.builder()
                    .id(t.getId())
                    .workspaceId(workspaceId)
                    .criterionId(t.getCriterionId())
                    .criterionName(t.getCriterionName())
                    .topicType(t.getTopicType() != null ? t.getTopicType().name() : "GENERAL")
                    .title(t.getTitle())
                    .description(t.getDescription())
                    .status(t.getStatus() != null ? t.getStatus().name() : "OPEN")
                    .resolutionRationale(t.getResolutionRationale())
                    .resolvedByUserId(t.getResolvedByUserId())
                    .resolvedByName(resolveUserName(t.getResolvedByUserId()))
                    .resolvedAt(t.getResolvedAt())
                    .createdByUserId(t.getCreatedByUserId())
                    .createdByName(resolveUserName(t.getCreatedByUserId()))
                    .createdAt(t.getCreatedAt())
                    .commentsCount(comments.size())
                    .comments(comments)
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public DiscussionTopicDto createDiscussionTopic(Long companyId, Long workspaceId, CreateTopicRequest request, User caller) {
        validateWorkspaceAccess(companyId, caller);

        if (request == null || request.getTitle() == null || request.getTitle().trim().isBlank()) {
            throw new BadRequestException("Topic title is required");
        }

        HiringCalibrationWorkspace workspace = workspaceRepository.findByIdAndCompanyId(workspaceId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Calibration workspace not found"));

        CalibrationDiscussionTopic topic = CalibrationDiscussionTopic.builder()
                .workspace(workspace)
                .companyId(companyId)
                .criterionId(request.getCriterionId())
                .criterionName(request.getCriterionName())
                .topicType(request.getTopicType() != null ? request.getTopicType() : DiscussionTopicType.GENERAL)
                .title(request.getTitle().trim())
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .status(DiscussionTopicStatus.OPEN)
                .createdByUserId(caller.getId())
                .build();

        CalibrationDiscussionTopic saved = topicRepository.save(topic);

        if (workspace.getConsensusStatus() == ConsensusStatus.PENDING_REVIEWS) {
            workspace.setConsensusStatus(ConsensusStatus.IN_DISCUSSION);
            workspaceRepository.save(workspace);
        }

        return DiscussionTopicDto.builder()
                .id(saved.getId())
                .workspaceId(workspaceId)
                .criterionId(saved.getCriterionId())
                .criterionName(saved.getCriterionName())
                .topicType(saved.getTopicType().name())
                .title(saved.getTitle())
                .description(saved.getDescription())
                .status(saved.getStatus().name())
                .createdByUserId(caller.getId())
                .createdByName(resolveDisplayName(caller))
                .createdAt(saved.getCreatedAt())
                .commentsCount(0)
                .comments(Collections.emptyList())
                .build();
    }

    @Override
    @Transactional
    public DiscussionTopicDto resolveDiscussionTopic(Long companyId, Long topicId, ResolveTopicRequest request, User caller) {
        validateRecruiterOrManagerAccess(companyId, caller);

        if (request == null || request.getResolutionRationale() == null || request.getResolutionRationale().trim().isBlank()) {
            throw new BadRequestException("Resolution rationale is required to resolve discussion topic");
        }

        CalibrationDiscussionTopic topic = topicRepository.findByIdAndCompanyId(topicId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discussion topic not found"));

        topic.setStatus(DiscussionTopicStatus.RESOLVED);
        topic.setResolutionRationale(request.getResolutionRationale().trim());
        topic.setResolvedByUserId(caller.getId());
        topic.setResolvedAt(LocalDateTime.now());
        topicRepository.save(topic);

        return DiscussionTopicDto.builder()
                .id(topic.getId())
                .workspaceId(topic.getWorkspace().getId())
                .criterionId(topic.getCriterionId())
                .criterionName(topic.getCriterionName())
                .topicType(topic.getTopicType().name())
                .title(topic.getTitle())
                .description(topic.getDescription())
                .status(topic.getStatus().name())
                .resolutionRationale(topic.getResolutionRationale())
                .resolvedByUserId(caller.getId())
                .resolvedByName(resolveDisplayName(caller))
                .resolvedAt(topic.getResolvedAt())
                .createdByUserId(topic.getCreatedByUserId())
                .createdByName(resolveUserName(topic.getCreatedByUserId()))
                .createdAt(topic.getCreatedAt())
                .build();
    }

    @Override
    @Transactional
    public DiscussionCommentDto addComment(Long companyId, Long topicId, AddCommentRequest request, User caller) {
        validateWorkspaceAccess(companyId, caller);

        if (request == null || request.getCommentText() == null || request.getCommentText().trim().isBlank()) {
            throw new BadRequestException("Comment text cannot be blank");
        }

        CalibrationDiscussionTopic topic = topicRepository.findByIdAndCompanyId(topicId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Discussion topic not found"));

        CalibrationDiscussionComment comment = CalibrationDiscussionComment.builder()
                .topic(topic)
                .companyId(companyId)
                .authorUserId(caller.getId())
                .commentText(request.getCommentText().trim())
                .agreementFlag(request.getAgreementFlag() != null ? request.getAgreementFlag() : CommentAgreement.NONE)
                .build();

        CalibrationDiscussionComment saved = commentRepository.save(comment);

        return DiscussionCommentDto.builder()
                .id(saved.getId())
                .topicId(topicId)
                .authorUserId(caller.getId())
                .authorName(resolveDisplayName(caller))
                .commentText(saved.getCommentText())
                .agreementFlag(saved.getAgreementFlag().name())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    // =========================================================================
    // 4. ACTION ITEMS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<ActionItemDto> getActionItems(Long companyId, Long workspaceId, User caller) {
        validateWorkspaceAccess(companyId, caller);

        workspaceRepository.findByIdAndCompanyId(workspaceId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Calibration workspace not found"));

        return actionItemRepository.findByWorkspaceIdOrderByCreatedAtAsc(workspaceId).stream()
                .map(a -> ActionItemDto.builder()
                        .id(a.getId())
                        .workspaceId(workspaceId)
                        .topicId(a.getTopicId())
                        .title(a.getTitle())
                        .assignedToUserId(a.getAssignedToUserId())
                        .assignedToName(resolveUserName(a.getAssignedToUserId()))
                        .dueDate(a.getDueDate())
                        .status(a.getStatus() != null ? a.getStatus().name() : "PENDING")
                        .resolutionNotes(a.getResolutionNotes())
                        .resolvedAt(a.getResolvedAt())
                        .createdByUserId(a.getCreatedByUserId())
                        .createdByName(resolveUserName(a.getCreatedByUserId()))
                        .createdAt(a.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ActionItemDto createActionItem(Long companyId, Long workspaceId, CreateActionItemRequest request, User caller) {
        validateWorkspaceAccess(companyId, caller);

        if (request == null || request.getTitle() == null || request.getTitle().trim().isBlank()) {
            throw new BadRequestException("Action item title is required");
        }
        if (request.getAssignedToUserId() == null) {
            throw new BadRequestException("Assigned user ID is required");
        }

        HiringCalibrationWorkspace workspace = workspaceRepository.findByIdAndCompanyId(workspaceId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Calibration workspace not found"));

        CalibrationActionItem item = CalibrationActionItem.builder()
                .workspace(workspace)
                .companyId(companyId)
                .topicId(request.getTopicId())
                .title(request.getTitle().trim())
                .assignedToUserId(request.getAssignedToUserId())
                .dueDate(request.getDueDate())
                .status(ActionItemStatus.PENDING)
                .createdByUserId(caller.getId())
                .build();

        CalibrationActionItem saved = actionItemRepository.save(item);

        return ActionItemDto.builder()
                .id(saved.getId())
                .workspaceId(workspaceId)
                .topicId(saved.getTopicId())
                .title(saved.getTitle())
                .assignedToUserId(saved.getAssignedToUserId())
                .assignedToName(resolveUserName(saved.getAssignedToUserId()))
                .dueDate(saved.getDueDate())
                .status(saved.getStatus().name())
                .createdByUserId(caller.getId())
                .createdByName(resolveDisplayName(caller))
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    @Transactional
    public ActionItemDto resolveActionItem(Long companyId, Long actionItemId, ResolveActionItemRequest request, User caller) {
        validateWorkspaceAccess(companyId, caller);

        CalibrationActionItem item = actionItemRepository.findByIdAndCompanyId(actionItemId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Action item not found"));

        item.setStatus(ActionItemStatus.RESOLVED);
        item.setResolutionNotes(request != null && request.getResolutionNotes() != null ? request.getResolutionNotes().trim() : null);
        item.setResolvedAt(LocalDateTime.now());
        actionItemRepository.save(item);

        return ActionItemDto.builder()
                .id(item.getId())
                .workspaceId(item.getWorkspace().getId())
                .topicId(item.getTopicId())
                .title(item.getTitle())
                .assignedToUserId(item.getAssignedToUserId())
                .assignedToName(resolveUserName(item.getAssignedToUserId()))
                .dueDate(item.getDueDate())
                .status(item.getStatus().name())
                .resolutionNotes(item.getResolutionNotes())
                .resolvedAt(item.getResolvedAt())
                .createdByUserId(item.getCreatedByUserId())
                .createdByName(resolveUserName(item.getCreatedByUserId()))
                .createdAt(item.getCreatedAt())
                .build();
    }

    // =========================================================================
    // 5. CONSENSUS LIFECYCLE & IMMUTABLE HISTORY
    // =========================================================================

    @Override
    @Transactional
    public CalibrationWorkspaceDto recordConsensus(Long companyId, Long workspaceId, RecordConsensusRequest request, User caller) {
        validateRecruiterOrManagerAccess(companyId, caller);

        if (request == null || request.getConsensusStatus() == null) {
            throw new BadRequestException("Consensus status is required");
        }
        if (request.getRationale() == null || request.getRationale().trim().isBlank()) {
            throw new BadRequestException("Consensus rationale is required");
        }

        HiringCalibrationWorkspace workspace = workspaceRepository.findByIdAndCompanyId(workspaceId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Calibration workspace not found"));

        // Feature Entitlement Check
        FeatureAccessEvaluationDto eval = featureEntitlementMatrixService.evaluateAccess(
                caller, "HIRING_CALIBRATION_ADVANCED", companyId, null, null
        );
        if (!eval.isOverallAllowed()) {
            throw new BadRequestException(eval.getDenialReason() != null ? eval.getDenialReason() : "Consensus recording requires a Pro or Enterprise subscription");
        }

        String prevStatus = workspace.getConsensusStatus() != null ? workspace.getConsensusStatus().name() : null;

        workspace.setConsensusStatus(request.getConsensusStatus());
        workspace.setConsensusOutcome(request.getConsensusOutcome());
        workspace.setConsensusRationale(request.getRationale().trim());
        workspace.setConsensusRecordedByUserId(caller.getId());
        workspace.setConsensusRecordedAt(LocalDateTime.now());

        // Snapshot participating and outstanding reviewers
        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(workspace.getApplicationId());
        List<String> participating = new ArrayList<>();
        List<String> outstanding = new ArrayList<>();

        for (Interview interview : interviews) {
            User reviewer = interview.getInterviewer();
            String name = reviewer != null ? resolveDisplayName(reviewer) : (interview.getInterviewerName() != null ? interview.getInterviewerName() : "Reviewer");
            boolean hasEval = !interviewEvaluationRepository.findByInterviewId(interview.getId()).isEmpty();
            if (hasEval) {
                participating.add(name);
            } else {
                outstanding.add(name);
            }
        }

        // Save immutable history
        CalibrationConsensusHistory history = CalibrationConsensusHistory.builder()
                .workspaceId(workspaceId)
                .companyId(companyId)
                .actorUserId(caller.getId())
                .previousStatus(prevStatus)
                .newStatus(request.getConsensusStatus().name())
                .consensusOutcome(request.getConsensusOutcome() != null ? request.getConsensusOutcome().name() : null)
                .rationale(request.getRationale().trim())
                .participatingReviewersJson(toJsonString(participating))
                .outstandingReviewersJson(toJsonString(outstanding))
                .build();
        historyRepository.save(history);

        // Update Decision Readiness
        DecisionReadinessDto readiness = computeReadiness(workspace, companyId);
        workspace.setDecisionReadinessStatus(readiness.isReadyForDecision() ? DecisionReadinessStatus.READY : DecisionReadinessStatus.NOT_READY);
        workspace.setDecisionBlockersJson(toJsonString(readiness.getBlockers()));

        HiringCalibrationWorkspace saved = workspaceRepository.save(workspace);

        JobApplication app = jobApplicationRepository.findByIdAndCompanyId(workspace.getApplicationId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found"));

        return buildWorkspaceDto(saved, app, caller);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConsensusHistoryDto> getConsensusHistory(Long companyId, Long workspaceId, User caller) {
        validateWorkspaceAccess(companyId, caller);

        workspaceRepository.findByIdAndCompanyId(workspaceId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Calibration workspace not found"));

        return historyRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId).stream()
                .map(h -> ConsensusHistoryDto.builder()
                        .id(h.getId())
                        .workspaceId(workspaceId)
                        .actorUserId(h.getActorUserId())
                        .actorName(resolveUserName(h.getActorUserId()))
                        .previousStatus(h.getPreviousStatus())
                        .newStatus(h.getNewStatus())
                        .consensusOutcome(h.getConsensusOutcome())
                        .rationale(h.getRationale())
                        .participatingReviewers(fromJsonList(h.getParticipatingReviewersJson()))
                        .outstandingReviewers(fromJsonList(h.getOutstandingReviewersJson()))
                        .createdAt(h.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    // =========================================================================
    // 6. DECISION READINESS & MODULE 24 INTEGRATION
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public DecisionReadinessDto validateDecisionReadiness(Long companyId, Long workspaceId, User caller) {
        validateWorkspaceAccess(companyId, caller);

        HiringCalibrationWorkspace workspace = workspaceRepository.findByIdAndCompanyId(workspaceId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Calibration workspace not found"));

        return computeReadiness(workspace, companyId);
    }

    @Override
    @Transactional
    public HiringDecisionDto initiateOfficialDecision(Long companyId, Long workspaceId, HiringDecisionRequest request, User caller) {
        validateRecruiterOrManagerAccess(companyId, caller);

        HiringCalibrationWorkspace workspace = workspaceRepository.findByIdAndCompanyId(workspaceId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Calibration workspace not found"));

        DecisionReadinessDto readiness = computeReadiness(workspace, companyId);
        if (!readiness.isReadyForDecision()) {
            throw new BadRequestException("Workspace is not ready for formal decision: " + String.join(", ", readiness.getBlockers()));
        }

        // Delegate official decision creation strictly to Module 24 HiringDecisionEngine
        HiringDecisionDto decision = hiringDecisionEngine.submitDecision(companyId, request, caller.getEmail());

        workspace.setHiringDecisionId(decision.getId());
        workspace.setDecisionReadinessStatus(DecisionReadinessStatus.DECIDED);
        workspaceRepository.save(workspace);

        return decision;
    }

    // =========================================================================
    // INTERNAL HELPERS
    // =========================================================================

    private DecisionReadinessDto computeReadiness(HiringCalibrationWorkspace workspace, Long companyId) {
        List<String> blockers = new ArrayList<>();

        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(workspace.getApplicationId());
        int totalReviewers = interviews.size();
        int completedCount = 0;

        for (Interview interview : interviews) {
            boolean hasEval = !interviewEvaluationRepository.findByInterviewId(interview.getId()).isEmpty();
            if (hasEval) {
                completedCount++;
            } else {
                String roundName = interview.getRound() != null ? interview.getRound().name() : "Round";
                blockers.add("Missing evaluation for " + roundName + " (" + (interview.getInterviewerName() != null ? interview.getInterviewerName() : "Assigned Reviewer") + ")");
            }
        }

        long pendingActions = actionItemRepository.countByWorkspaceIdAndStatus(workspace.getId(), ActionItemStatus.PENDING);
        if (pendingActions > 0) {
            blockers.add(pendingActions + " unresolved action items remain pending");
        }

        long openTopics = topicRepository.countByWorkspaceIdAndStatus(workspace.getId(), DiscussionTopicStatus.OPEN);
        if (openTopics > 0) {
            blockers.add(openTopics + " discussion topics remain open");
        }

        boolean consensusRecorded = workspace.getConsensusStatus() == ConsensusStatus.CONSENSUS_REACHED ||
                                    workspace.getConsensusStatus() == ConsensusStatus.CONSENSUS_NOT_REACHED ||
                                    workspace.getConsensusStatus() == ConsensusStatus.READY_FOR_DECISION;

        if (!consensusRecorded) {
            blockers.add("Team consensus has not been recorded");
        }

        // Check official decision status from Module 24
        Optional<HiringDecision> hdOpt = hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(workspace.getApplicationId());
        boolean decisionExists = hdOpt.isPresent();
        String decisionStatus = hdOpt.map(d -> d.getDecision() != null ? d.getDecision().name() : null).orElse(null);

        boolean ready = blockers.isEmpty();

        return DecisionReadinessDto.builder()
                .workspaceId(workspace.getId())
                .applicationId(workspace.getApplicationId())
                .isReadyForDecision(ready)
                .status(ready ? "READY" : "NOT_READY")
                .blockers(blockers)
                .totalAssignedReviewers(totalReviewers)
                .completedReviewers(completedCount)
                .completedReviewsRatio(completedCount + "/" + totalReviewers)
                .unresolvedActionItemsCount((int) pendingActions)
                .openDiscussionTopicsCount((int) openTopics)
                .consensusRecorded(consensusRecorded)
                .consensusOutcome(workspace.getConsensusOutcome() != null ? workspace.getConsensusOutcome().name() : null)
                .officialDecisionExists(decisionExists)
                .officialDecisionStatus(decisionStatus)
                .build();
    }

    private CalibrationWorkspaceDto buildWorkspaceDto(HiringCalibrationWorkspace workspace, JobApplication app, User caller) {
        boolean anonymized = fairHiringService.isBlindScreeningActive(app, caller.getEmail());

        String candName;
        if (anonymized) {
            candName = "Candidate #" + app.getId() + " [Blind Screening Active]";
        } else if (app.getUser() != null) {
            candName = resolveDisplayName(app.getUser());
        } else if (app.getCandidateNameSnapshot() != null) {
            candName = app.getCandidateNameSnapshot();
        } else {
            candName = "Candidate #" + app.getId();
        }

        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(app.getId());
        int totalReviewers = interviews.size();
        int completed = 0;
        for (Interview i : interviews) {
            if (!interviewEvaluationRepository.findByInterviewId(i.getId()).isEmpty()) {
                completed++;
            }
        }

        // Fetch official decision from Module 24 if exists
        Optional<HiringDecision> hdOpt = hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(app.getId());

        List<String> blockers = fromJsonList(workspace.getDecisionBlockersJson());

        return CalibrationWorkspaceDto.builder()
                .id(workspace.getId())
                .companyId(workspace.getCompanyId())
                .applicationId(workspace.getApplicationId())
                .jobId(workspace.getJobId())
                .jobTitle(app.getJobTitle() != null ? app.getJobTitle() : "Requisition")
                .candidateId(app.getUser() != null ? app.getUser().getId() : null)
                .candidateName(candName)
                .candidateAnonymized(anonymized)
                .consensusStatus(workspace.getConsensusStatus() != null ? workspace.getConsensusStatus().name() : "PENDING_REVIEWS")
                .consensusOutcome(workspace.getConsensusOutcome() != null ? workspace.getConsensusOutcome().name() : null)
                .consensusRationale(workspace.getConsensusRationale())
                .consensusRecordedByUserId(workspace.getConsensusRecordedByUserId())
                .consensusRecordedByName(resolveUserName(workspace.getConsensusRecordedByUserId()))
                .consensusRecordedAt(workspace.getConsensusRecordedAt())
                .decisionReadinessStatus(workspace.getDecisionReadinessStatus() != null ? workspace.getDecisionReadinessStatus().name() : "NOT_READY")
                .decisionBlockers(blockers)
                .hiringDecisionId(workspace.getHiringDecisionId() != null ? workspace.getHiringDecisionId() : hdOpt.map(HiringDecision::getId).orElse(null))
                .officialDecision(hdOpt.map(d -> d.getDecision() != null ? d.getDecision().name() : null).orElse(null))
                .officialApprovalStatus(hdOpt.map(d -> d.getApprovalStatus() != null ? d.getApprovalStatus().name() : null).orElse(null))
                .roundsCount(interviews.size())
                .reviewersCount(totalReviewers)
                .completedReviewersCount(completed)
                .version(workspace.getVersion())
                .createdAt(workspace.getCreatedAt())
                .updatedAt(workspace.getUpdatedAt())
                .build();
    }

    private void validateWorkspaceAccess(Long companyId, User caller) {
        if (caller == null) {
            throw new UnauthorizedException("Authentication required");
        }
        if (caller.getRole() == Role.ADMIN || caller.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        CompanyMember member = companyMemberRepository.findByUserIdAndCompanyId(caller.getId(), companyId)
                .orElseThrow(() -> new UnauthorizedException("User is not a member of company " + companyId));

        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new UnauthorizedException("User membership in company is not active");
        }
    }

    private void validateRecruiterOrManagerAccess(Long companyId, User caller) {
        validateWorkspaceAccess(companyId, caller);
        if (caller.getRole() == Role.ADMIN || caller.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        CompanyMember member = companyMemberRepository.findByUserIdAndCompanyId(caller.getId(), companyId)
                .orElseThrow(() -> new UnauthorizedException("User membership not found"));

        CompanyRole role = member.getRole();
        if (role != CompanyRole.COMPANY_OWNER && role != CompanyRole.COMPANY_ADMIN &&
            role != CompanyRole.RECRUITER && role != CompanyRole.HIRING_MANAGER) {
            throw new UnauthorizedException("Action requires Recruiter or Hiring Manager privileges");
        }
    }

    private List<EvaluationCriterionResponseDto> parseCriterionResponses(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<EvaluationCriterionResponseDto>>() {});
        } catch (Exception e) {
            log.debug("Could not parse criterion responses: {}", json);
            return Collections.emptyList();
        }
    }

    private String resolveDisplayName(User user) {
        if (user == null) return "Unknown";
        if (user.getName() != null && !user.getName().isBlank()) {
            return user.getName().trim();
        }
        if (user.getFirstName() != null && !user.getFirstName().isBlank()) {
            return (user.getFirstName() + " " + (user.getLastName() != null ? user.getLastName() : "")).trim();
        }
        return user.getEmail();
    }

    private String resolveUserName(Long userId) {
        if (userId == null) return "System";
        return userRepository.findById(userId)
                .map(this::resolveDisplayName)
                .orElse("User #" + userId);
    }

    private String toJsonString(Object obj) {
        if (obj == null) return "[]";
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> fromJsonList(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
