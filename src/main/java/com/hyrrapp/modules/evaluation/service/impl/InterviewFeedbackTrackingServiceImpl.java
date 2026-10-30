package com.hyrrapp.modules.evaluation.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.evaluation.dto.*;
import com.hyrrapp.modules.evaluation.entity.EvaluationStatus;
import com.hyrrapp.modules.evaluation.service.InterviewFeedbackTrackingService;
import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class InterviewFeedbackTrackingServiceImpl implements InterviewFeedbackTrackingService {

    private final InterviewRepository interviewRepository;
    private final InterviewEvaluationRepository interviewEvaluationRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final EntitlementEvaluationService entitlementEvaluationService;
    private final ObjectProvider<NotificationService> notificationServiceProvider;
    private final ObjectMapper objectMapper;

    private static final String FEATURE_COMPLETION_TRACKING = "interview.evaluation.completion_tracking";
    private static final String FEATURE_CONSOLIDATED_WORKSPACE = "interview.evaluation.consolidated_workspace";

    @Override
    @Transactional(readOnly = true)
    public RecruiterFeedbackDashboardResponse getFeedbackDashboard(Long companyId, String userEmail) {
        validateCompanyAccess(companyId, userEmail);

        // Enforce subscription capability for completion tracking & SLA dashboards
        enforceFeatureAccess(companyId, FEATURE_COMPLETION_TRACKING, "Evaluation SLA Tracking & Automated Reminders");

        // Fetch all non-cancelled interviews for this company
        List<Interview> interviews = interviewRepository.findAll().stream()
                .filter(i -> i.getCompanyId() != null && i.getCompanyId().equals(companyId))
                .filter(i -> i.getStatus() != InterviewStatus.CANCELLED)
                .toList();

        // Fetch all evaluations for this company
        List<InterviewEvaluation> evaluations = interviewEvaluationRepository.findAll().stream()
                .filter(e -> (e.getCompanyId() != null && e.getCompanyId().equals(companyId)) ||
                        (e.getInterview() != null && e.getInterview().getCompanyId() != null && e.getInterview().getCompanyId().equals(companyId)))
                .toList();

        Map<Long, InterviewEvaluation> evalByInterviewId = evaluations.stream()
                .collect(Collectors.toMap(e -> e.getInterview().getId(), e -> e, (e1, e2) -> e1));

        List<RecruiterFeedbackItemDto> pendingList = new ArrayList<>();
        List<RecruiterFeedbackItemDto> completedList = new ArrayList<>();

        LocalDateTime now = LocalDateTime.now();
        int totalOverdue = 0;
        double scoreSum = 0.0;
        int scoreCount = 0;

        for (Interview interview : interviews) {
            InterviewEvaluation eval = evalByInterviewId.get(interview.getId());
            JobApplication app = interview.getApplication();
            String candidateName = resolveCandidateName(app);
            String candidateEmail = resolveCandidateEmail(app);
            Long appId = app != null ? app.getId() : null;
            String jobTitle = app != null ? app.getJobTitle() : (interview.getInterviewTitle() != null ? interview.getInterviewTitle() : "Interview");
            Long jobId = app != null ? app.getJobId() : null;

            LocalDateTime deadline = interview.getEvaluationDeadlineAt();
            if (deadline == null && interview.getScheduledAt() != null) {
                deadline = interview.getScheduledAt().plusHours(24);
            }

            boolean isOverdue = deadline != null && now.isAfter(deadline) && (eval == null || eval.getStatus() != EvaluationStatus.SUBMITTED);
            long hoursOverdue = (isOverdue && deadline != null) ? Duration.between(deadline, now).toHours() : 0L;

            if (isOverdue) {
                totalOverdue++;
            }

            String roundName = interview.getRound() != null ? interview.getRound().name() : "ROUND";
            InterviewRoundType roundType = mapRoundToRoundType(interview);
            String interviewerName = interview.getInterviewer() != null ? interview.getInterviewer().getName() : (interview.getInterviewerName() != null ? interview.getInterviewerName() : "Interviewer");
            String interviewerEmail = interview.getInterviewer() != null ? interview.getInterviewer().getEmail() : interview.getInterviewerEmail();
            Long interviewerId = interview.getInterviewer() != null ? interview.getInterviewer().getId() : null;

            if (eval != null && eval.getStatus() == EvaluationStatus.SUBMITTED) {
                // Completed
                BigDecimal overall = eval.getOverallScore();
                if (overall != null) {
                    scoreSum += overall.doubleValue();
                    scoreCount++;
                }

                String ratingStr = overall != null ? overall.setScale(1, RoundingMode.HALF_UP) + " / 5.0" : "N/A";
                String recStr = eval.getRecommendation() != null ? formatRecommendation(eval.getRecommendation()) : "Under Review";

                completedList.add(RecruiterFeedbackItemDto.builder()
                        .id("fb-" + interview.getId())
                        .interviewId(interview.getId())
                        .evaluationId(eval.getId())
                        .applicationId(appId)
                        .candidate(candidateName)
                        .candidateEmail(candidateEmail)
                        .jobId(jobId)
                        .jobTitle(jobTitle)
                        .round(roundName)
                        .roundType(roundType)
                        .interviewerId(interviewerId)
                        .interviewer(interviewerName)
                        .interviewerEmail(interviewerEmail)
                        .scheduledAt(interview.getScheduledAt())
                        .completed(interview.getScheduledAt())
                        .evaluationDeadlineAt(deadline)
                        .isOverdue(false)
                        .hoursOverdue(0L)
                        .status("Submitted")
                        .evaluationStatus(eval.getStatus())
                        .rating(ratingStr)
                        .overallScore(overall)
                        .recommendation(recStr)
                        .recommendationEnum(eval.getRecommendation())
                        .submitted(eval.getSubmittedAt())
                        .isConfidential(eval.getIsConfidential())
                        .reminderSentCount(interview.getReminderSentCount() != null ? interview.getReminderSentCount() : 0)
                        .lastRemindedAt(interview.getLastRemindedAt())
                        .build());
            } else {
                // Pending
                pendingList.add(RecruiterFeedbackItemDto.builder()
                        .id("fb-" + interview.getId())
                        .interviewId(interview.getId())
                        .evaluationId(null)
                        .applicationId(appId)
                        .candidate(candidateName)
                        .candidateEmail(candidateEmail)
                        .jobId(jobId)
                        .jobTitle(jobTitle)
                        .round(roundName)
                        .roundType(roundType)
                        .interviewerId(interviewerId)
                        .interviewer(interviewerName)
                        .interviewerEmail(interviewerEmail)
                        .scheduledAt(interview.getScheduledAt())
                        .completed(interview.getScheduledAt())
                        .evaluationDeadlineAt(deadline)
                        .isOverdue(isOverdue)
                        .hoursOverdue(hoursOverdue)
                        .status(eval != null && eval.getStatus() == EvaluationStatus.REOPENED ? "Reopened" : "Pending")
                        .evaluationStatus(eval != null ? eval.getStatus() : EvaluationStatus.DRAFT)
                        .rating("Pending")
                        .overallScore(null)
                        .recommendation("Pending Feedback")
                        .recommendationEnum(null)
                        .submitted(null)
                        .isConfidential(false)
                        .reminderSentCount(interview.getReminderSentCount() != null ? interview.getReminderSentCount() : 0)
                        .lastRemindedAt(interview.getLastRemindedAt())
                        .build());
            }
        }

        double avgScore = scoreCount > 0 ? (scoreSum / scoreCount) : 0.0;
        int total = pendingList.size() + completedList.size();
        double completionRate = total > 0 ? ((double) completedList.size() / total * 100.0) : 100.0;

        return RecruiterFeedbackDashboardResponse.builder()
                .pending(pendingList)
                .completed(completedList)
                .totalPending(pendingList.size())
                .totalCompleted(completedList.size())
                .totalOverdue(totalOverdue)
                .averageScore(BigDecimal.valueOf(avgScore).setScale(2, RoundingMode.HALF_UP).doubleValue())
                .completionRatePercentage(BigDecimal.valueOf(completionRate).setScale(1, RoundingMode.HALF_UP).doubleValue())
                .build();
    }

    @Override
    @Transactional
    public RecruiterFeedbackItemDto sendInterviewerReminder(Long companyId, Long interviewId, String userEmail) {
        validateCompanyAccess(companyId, userEmail);

        // Enforce subscription capability for completion tracking & automated reminders
        enforceFeatureAccess(companyId, FEATURE_COMPLETION_TRACKING, "Evaluation SLA Tracking & Automated Reminders");

        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + interviewId));

        if (!companyId.equals(interview.getCompanyId())) {
            throw new UnauthorizedException("Interview does not belong to company ID: " + companyId);
        }

        // Verify that feedback is indeed pending
        Optional<InterviewEvaluation> evalOpt = interviewEvaluationRepository.findByInterviewId(interviewId).stream().findFirst();
        if (evalOpt.isPresent() && evalOpt.get().getStatus() == EvaluationStatus.SUBMITTED) {
            throw new IllegalStateException("Evaluation is already submitted for this interview");
        }

        int count = interview.getReminderSentCount() != null ? interview.getReminderSentCount() + 1 : 1;
        interview.setReminderSentCount(count);
        interview.setLastRemindedAt(LocalDateTime.now());
        interviewRepository.save(interview);

        log.info("Reminder {} sent for interview ID {} to interviewer {}", count, interviewId, interview.getInterviewerName());

        // Send notification to interviewer if available
        if (interview.getInterviewer() != null && notificationServiceProvider.getIfAvailable() != null) {
            try {
                notificationServiceProvider.getIfAvailable().createNotification(
                        CreateNotificationCommand.builder()
                                .userId(interview.getInterviewer().getId())
                                .type(NotificationType.INTERVIEW_REMINDER)
                                .title("Reminder: Submit Interview Evaluation Scorecard")
                                .message(String.format("Please submit your evaluation scorecard for candidate %s (%s).",
                                        resolveCandidateName(interview.getApplication()),
                                        interview.getRound() != null ? interview.getRound().name() : "Interview"))
                                .relatedResourceType(RelatedResourceType.INTERVIEW)
                                .relatedResourceId(interview.getId())
                                .build()
                );
            } catch (Exception ex) {
                log.warn("Failed to dispatch in-app notification for interview reminder {}: {}", interviewId, ex.getMessage());
            }
        }

        LocalDateTime deadline = interview.getEvaluationDeadlineAt();
        if (deadline == null && interview.getScheduledAt() != null) {
            deadline = interview.getScheduledAt().plusHours(24);
        }
        boolean isOverdue = deadline != null && LocalDateTime.now().isAfter(deadline);

        return RecruiterFeedbackItemDto.builder()
                .id("fb-" + interview.getId())
                .interviewId(interview.getId())
                .applicationId(interview.getApplication() != null ? interview.getApplication().getId() : null)
                .candidate(resolveCandidateName(interview.getApplication()))
                .round(interview.getRound() != null ? interview.getRound().name() : "ROUND")
                .interviewerId(interview.getInterviewer() != null ? interview.getInterviewer().getId() : null)
                .interviewer(interview.getInterviewerName())
                .interviewerEmail(interview.getInterviewerEmail())
                .scheduledAt(interview.getScheduledAt())
                .evaluationDeadlineAt(deadline)
                .isOverdue(isOverdue)
                .status("Reminder Sent (" + count + ")")
                .reminderSentCount(count)
                .lastRemindedAt(interview.getLastRemindedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ConsolidatedApplicationEvaluationDto getConsolidatedEvaluationForApplication(Long companyId, Long applicationId, String userEmail) {
        User user = validateCompanyAccess(companyId, userEmail);

        // Enforce subscription capability for consolidated evaluation workspace
        enforceFeatureAccess(companyId, FEATURE_CONSOLIDATED_WORKSPACE, "Consolidated Evaluation & Consensus Scoring Workspace");

        JobApplication app = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + applicationId));

        if (!companyId.equals(app.getCompanyId())) {
            throw new UnauthorizedException("Application does not belong to company ID: " + companyId);
        }

        List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(applicationId);
        List<Long> interviewIds = interviews.stream().map(Interview::getId).toList();

        List<InterviewEvaluation> evaluations = interviewIds.isEmpty() ?
                Collections.emptyList() :
                interviewEvaluationRepository.findByInterviewIdIn(interviewIds);

        Map<Long, InterviewEvaluation> evalMap = evaluations.stream()
                .collect(Collectors.toMap(e -> e.getInterview().getId(), e -> e, (e1, e2) -> e1));

        boolean canViewConfidential = isCompanyAdminOrOwner(user, companyId);

        List<RoundEvaluationSummaryDto> roundSummaries = new ArrayList<>();
        List<InterviewerScorecardDetailDto> detailedEvaluations = new ArrayList<>();

        double scoreSum = 0.0;
        int completedCount = 0;
        int strongHireCount = 0;
        int hireCount = 0;
        int holdCount = 0;
        int noHireCount = 0;
        LocalDateTime latestSubmission = null;

        for (Interview interview : interviews) {
            InterviewEvaluation eval = evalMap.get(interview.getId());
            boolean isCompleted = eval != null && eval.getStatus() == EvaluationStatus.SUBMITTED;
            LocalDateTime deadline = interview.getEvaluationDeadlineAt() != null ? interview.getEvaluationDeadlineAt() : (interview.getScheduledAt() != null ? interview.getScheduledAt().plusHours(24) : null);
            boolean isOverdue = deadline != null && LocalDateTime.now().isAfter(deadline) && !isCompleted;

            BigDecimal roundScore = isCompleted ? eval.getOverallScore() : null;
            String roundRec = isCompleted && eval.getRecommendation() != null ? eval.getRecommendation().name() : "PENDING";

            if (isCompleted) {
                completedCount++;
                if (roundScore != null) {
                    scoreSum += roundScore.doubleValue();
                }
                if (eval.getRecommendation() == EvaluationRecommendation.STRONG_HIRE) strongHireCount++;
                else if (eval.getRecommendation() == EvaluationRecommendation.HIRE) hireCount++;
                else if (eval.getRecommendation() == EvaluationRecommendation.HOLD) holdCount++;
                else if (eval.getRecommendation() == EvaluationRecommendation.NO_HIRE) noHireCount++;

                if (eval.getSubmittedAt() != null && (latestSubmission == null || eval.getSubmittedAt().isAfter(latestSubmission))) {
                    latestSubmission = eval.getSubmittedAt();
                }

                // Add detailed evaluation with confidentiality protection
                boolean isAuthor = eval.getInterviewer() != null && eval.getInterviewer().getId().equals(user.getId());
                boolean isConfidential = Boolean.TRUE.equals(eval.getIsConfidential());
                boolean shouldMask = isConfidential && !canViewConfidential && !isAuthor;

                List<EvaluationCriterionResponseDto> criteriaResponses = parseCriterionResponses(eval.getCriterionResponsesJson());

                detailedEvaluations.add(InterviewerScorecardDetailDto.builder()
                        .evaluationId(eval.getId())
                        .interviewId(interview.getId())
                        .roundName(interview.getRound() != null ? interview.getRound().name() : "Round")
                        .interviewerId(eval.getInterviewer() != null ? eval.getInterviewer().getId() : null)
                        .interviewerName(eval.getInterviewer() != null ? eval.getInterviewer().getName() : interview.getInterviewerName())
                        .interviewerEmail(eval.getInterviewer() != null ? eval.getInterviewer().getEmail() : interview.getInterviewerEmail())
                        .scorecardId(eval.getScorecardId())
                        .scorecardVersion(eval.getScorecardVersion())
                        .overallScore(eval.getOverallScore())
                        .recommendation(eval.getRecommendation() != null ? eval.getRecommendation().name() : null)
                        .feedback(shouldMask ? "[CONFIDENTIAL FEEDBACK - RESTRICTED ACCESS]" : eval.getFeedback())
                        .strengths(shouldMask ? "[CONFIDENTIAL]" : eval.getStrengths())
                        .weaknessesOrConcerns(shouldMask ? "[CONFIDENTIAL]" : eval.getWeaknessesOrConcerns())
                        .isConfidential(isConfidential)
                        .isMasked(shouldMask)
                        .submittedAt(eval.getSubmittedAt())
                        .criterionResponses(shouldMask ? Collections.emptyList() : criteriaResponses)
                        .build());
            }

            roundSummaries.add(RoundEvaluationSummaryDto.builder()
                    .interviewId(interview.getId())
                    .roundName(interview.getRound() != null ? interview.getRound().name() : "ROUND")
                    .roundType(mapRoundToRoundType(interview))
                    .interviewerName(interview.getInterviewer() != null ? interview.getInterviewer().getName() : interview.getInterviewerName())
                    .interviewerEmail(interview.getInterviewer() != null ? interview.getInterviewer().getEmail() : interview.getInterviewerEmail())
                    .scheduledAt(interview.getScheduledAt())
                    .status(isCompleted ? "COMPLETED" : (isOverdue ? "OVERDUE" : "PENDING_FEEDBACK"))
                    .roundScore(roundScore)
                    .roundRecommendation(roundRec)
                    .isCompleted(isCompleted)
                    .isOverdue(isOverdue)
                    .build());
        }

        int totalRounds = interviews.size();
        int pendingRounds = totalRounds - completedCount;

        // Calculate deterministic consensus score
        BigDecimal consensusScore = completedCount > 0 ?
                BigDecimal.valueOf(scoreSum / completedCount).setScale(2, RoundingMode.HALF_UP) :
                BigDecimal.ZERO;

        // Derive explainable consensus recommendation
        String consensusRec;
        if (completedCount == 0) {
            consensusRec = "PENDING_EVALUATIONS";
        } else if (noHireCount > 0 && noHireCount >= completedCount / 2) {
            consensusRec = "NO_HIRE";
        } else if (strongHireCount + hireCount > (completedCount / 2)) {
            consensusRec = strongHireCount > hireCount ? "STRONG_HIRE" : "HIRE";
        } else if (holdCount > 0 && holdCount >= (completedCount / 2)) {
            consensusRec = "HOLD";
        } else {
            consensusRec = "SPLIT_PANEL";
        }

        // Decision readiness status
        String readinessStatus;
        boolean decisionAllowed;
        if (totalRounds == 0) {
            readinessStatus = "NO_INTERVIEWS_SCHEDULED";
            decisionAllowed = false;
        } else if (pendingRounds > 0) {
            readinessStatus = "PENDING_FEEDBACK";
            decisionAllowed = false;
        } else if ("SPLIT_PANEL".equals(consensusRec)) {
            readinessStatus = "SPLIT_PANEL";
            decisionAllowed = true; // Allowed with consensus review
        } else {
            readinessStatus = "READY_FOR_DECISION";
            decisionAllowed = true;
        }

        return ConsolidatedApplicationEvaluationDto.builder()
                .applicationId(applicationId)
                .candidateName(resolveCandidateName(app))
                .candidateEmail(resolveCandidateEmail(app))
                .jobId(app.getJobId())
                .jobTitle(app.getJobTitle())
                .companyId(companyId)
                .consensusScore(consensusScore)
                .consensusRecommendation(consensusRec)
                .readinessStatus(readinessStatus)
                .decisionAllowed(decisionAllowed)
                .totalRounds(totalRounds)
                .completedRounds(completedCount)
                .pendingRounds(pendingRounds)
                .rounds(roundSummaries)
                .evaluations(detailedEvaluations)
                .latestEvaluationSubmittedAt(latestSubmission)
                .build();
    }

    private void enforceFeatureAccess(Long companyId, String featureCode, String featureName) {
        if (billingAccountRepository != null) {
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

    private String resolveCandidateName(JobApplication app) {
        if (app == null) return "Candidate";
        if (app.getUser() != null && app.getUser().getName() != null && !app.getUser().getName().isBlank()) {
            return app.getUser().getName();
        }
        if (app.getCandidateNameSnapshot() != null && !app.getCandidateNameSnapshot().isBlank()) {
            return app.getCandidateNameSnapshot();
        }
        return "Candidate";
    }

    private String resolveCandidateEmail(JobApplication app) {
        if (app == null) return null;
        if (app.getUser() != null && app.getUser().getEmail() != null) {
            return app.getUser().getEmail();
        }
        return app.getCandidateEmailSnapshot();
    }

    private List<EvaluationCriterionResponseDto> parseCriterionResponses(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<EvaluationCriterionResponseDto>>() {});
        } catch (Exception e) {
            log.warn("Failed to parse criterion responses JSON: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private User validateCompanyAccess(Long companyId, String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new UnauthorizedException("Authentication is required");
        }
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new UnauthorizedException("User not found: " + userEmail));

        if (user.getRole() == Role.USER) {
            throw new UnauthorizedException("Candidates cannot access interview feedback or evaluations");
        }

        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return user;
        }

        boolean hasMembership = companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .anyMatch(m -> m.getCompany() != null && m.getCompany().getId().equals(companyId));

        if (!hasMembership) {
            throw new UnauthorizedException("User " + userEmail + " does not belong to company ID: " + companyId);
        }

        return user;
    }

    private boolean isCompanyAdminOrOwner(User user, Long companyId) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        return companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .filter(m -> m.getCompany() != null && m.getCompany().getId().equals(companyId))
                .anyMatch(m -> m.getRole() == CompanyRole.COMPANY_OWNER || m.getRole() == CompanyRole.COMPANY_ADMIN);
    }

    private InterviewRoundType mapRoundToRoundType(Interview interview) {
        if (interview.getRound() == null) return InterviewRoundType.TECHNICAL;
        return switch (interview.getRound()) {
            case HR -> InterviewRoundType.RECRUITER_SCREEN;
            case TECHNICAL -> InterviewRoundType.TECHNICAL;
            case MANAGERIAL -> InterviewRoundType.BEHAVIORAL;
            case FINAL -> InterviewRoundType.FINAL;
            default -> InterviewRoundType.TECHNICAL;
        };
    }

    private String formatRecommendation(EvaluationRecommendation rec) {
        if (rec == null) return "Pending";
        return switch (rec) {
            case STRONG_HIRE -> "Strong Hire";
            case HIRE -> "Hire";
            case CONSIDER -> "Consider";
            case HOLD -> "Hold";
            case NO_HIRE -> "No Hire";
            default -> rec.name();
        };
    }
}
