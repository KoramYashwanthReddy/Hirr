package com.hyrrapp.interview.service.impl;

import com.hyrrapp.interview.dto.*;
import com.hyrrapp.interview.entity.*;
import com.hyrrapp.interview.repository.*;
import com.hyrrapp.interview.security.InterviewAccessGuard;
import com.hyrrapp.interview.security.InterviewPrincipal;
import com.hyrrapp.interview.service.InterviewEventPublisher;
import com.hyrrapp.interview.service.InterviewLifecycleValidator;
import com.hyrrapp.interview.service.InterviewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewServiceImpl implements InterviewService {

    private final InterviewRepository interviewRepository;
    private final InterviewParticipantRepository participantRepository;
    private final InterviewEvaluationRepository evaluationRepository;
    private final InterviewStatusHistoryRepository statusHistoryRepository;
    private final InterviewLifecycleValidator lifecycleValidator;
    private final InterviewAccessGuard accessGuard;
    private final InterviewEventPublisher eventPublisher;

    @Override
    @Transactional
    public InterviewResponse createInterview(InterviewCreateRequest request, InterviewPrincipal principal) {
        Long companyId = principal.getCompanyId() != null ? principal.getCompanyId() : 1L;
        accessGuard.checkInterviewCreateAccess(companyId, principal);

        if (request.getScheduledAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Interview cannot be scheduled in the past");
        }

        String meetingLink = generateMeetingLink(request.getMeetingPlatform());

        Interview interview = Interview.builder()
                .companyId(companyId)
                .workspaceId(request.getWorkspaceId() != null ? request.getWorkspaceId() : principal.getWorkspaceId())
                .applicationId(request.getApplicationId())
                .jobId(request.getJobId())
                .candidateId(request.getCandidateId())
                .round(request.getRound())
                .interviewType(request.getInterviewType())
                .status(InterviewStatus.SCHEDULED)
                .interviewTitle(request.getInterviewTitle())
                .description(request.getDescription())
                .scheduledAt(request.getScheduledAt())
                .durationMinutes(request.getDurationMinutes())
                .timezone(request.getTimezone() != null && !request.getTimezone().isBlank() ? request.getTimezone() : "UTC")
                .location(request.getLocation())
                .meetingLink(meetingLink)
                .meetingPlatform(request.getMeetingPlatform() != null ? request.getMeetingPlatform() : "Google Meet")
                .keyFocusAreas(request.getKeyFocusAreas())
                .notes(request.getNotes())
                .build();

        Interview saved = interviewRepository.save(interview);

        // Add initial status history
        recordStatusHistory(saved, null, InterviewStatus.SCHEDULED, principal.getUserId(), "Initial schedule");

        // Add initial participants if provided
        if (request.getParticipants() != null && !request.getParticipants().isEmpty()) {
            for (InterviewParticipantRequest pReq : request.getParticipants()) {
                InterviewParticipant participant = InterviewParticipant.builder()
                        .interview(saved)
                        .userId(pReq.getUserId())
                        .name(pReq.getName())
                        .email(pReq.getEmail())
                        .role(pReq.getRole() != null ? pReq.getRole() : ParticipantRole.LEAD_INTERVIEWER)
                        .status(ParticipantStatus.INVITED)
                        .assignedAt(LocalDateTime.now())
                        .build();
                participantRepository.save(participant);
                saved.getParticipants().add(participant);
            }
        }

        // Publish domain event
        eventPublisher.publishEvent("interview.scheduled.v1", String.valueOf(saved.getId()), Map.of(
                "interviewId", saved.getId(),
                "companyId", saved.getCompanyId(),
                "applicationId", saved.getApplicationId(),
                "candidateId", saved.getCandidateId(),
                "scheduledAt", saved.getScheduledAt().toString(),
                "round", saved.getRound().name(),
                "status", saved.getStatus().name()
        ), UUID.randomUUID().toString());

        log.info("Successfully scheduled interview id={} for application={}", saved.getId(), saved.getApplicationId());
        return toInterviewResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewResponse getInterviewById(Long id, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(id);
        accessGuard.checkInterviewReadAccess(interview, principal);
        return toInterviewResponse(interview);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<InterviewResponse> searchInterviews(InterviewFilterRequest filter, InterviewPrincipal principal) {
        Sort sort = Sort.by(
                "DESC".equalsIgnoreCase(filter.getSortDirection()) ? Sort.Direction.DESC : Sort.Direction.ASC,
                filter.getSortBy() != null ? filter.getSortBy() : "scheduledAt"
        );
        Pageable pageable = PageRequest.of(filter.getPage(), filter.getSize(), sort);

        Page<Interview> page;
        if ("INTERVIEWER".equals(principal.getRole())) {
            page = interviewRepository.findInterviewsForInterviewer(
                    principal.getUserId(), filter.getStatus(), filter.getFrom(), filter.getTo(), pageable
            );
        } else {
            Long companyId = principal.getCompanyId() != null ? principal.getCompanyId() : 1L;
            page = interviewRepository.searchInterviews(
                    companyId, filter.getStatus(), filter.getCandidateId(), filter.getApplicationId(),
                    filter.getFrom(), filter.getTo(), pageable
            );
        }

        return page.map(this::toInterviewResponse);
    }

    @Override
    @Transactional
    public InterviewResponse updateInterview(Long id, InterviewUpdateRequest request, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(id);
        accessGuard.checkInterviewManageAccess(interview, principal);

        if (interview.getStatus() == InterviewStatus.COMPLETED || interview.getStatus() == InterviewStatus.CANCELLED) {
            throw new IllegalStateException("Cannot modify details of an interview in terminal status: " + interview.getStatus());
        }

        if (request.getInterviewTitle() != null) interview.setInterviewTitle(request.getInterviewTitle());
        if (request.getDescription() != null) interview.setDescription(request.getDescription());
        if (request.getRound() != null) interview.setRound(request.getRound());
        if (request.getInterviewType() != null) interview.setInterviewType(request.getInterviewType());
        if (request.getDurationMinutes() != null) interview.setDurationMinutes(request.getDurationMinutes());
        if (request.getTimezone() != null) interview.setTimezone(request.getTimezone());
        if (request.getLocation() != null) interview.setLocation(request.getLocation());
        if (request.getMeetingLink() != null) interview.setMeetingLink(request.getMeetingLink());
        if (request.getMeetingPlatform() != null) interview.setMeetingPlatform(request.getMeetingPlatform());
        if (request.getKeyFocusAreas() != null) interview.setKeyFocusAreas(request.getKeyFocusAreas());
        if (request.getNotes() != null) interview.setNotes(request.getNotes());

        Interview saved = interviewRepository.save(interview);
        return toInterviewResponse(saved);
    }

    @Override
    @Transactional
    public InterviewResponse rescheduleInterview(Long id, InterviewRescheduleRequest request, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(id);
        accessGuard.checkInterviewManageAccess(interview, principal);

        lifecycleValidator.validateTransition(interview.getStatus(), InterviewStatus.RESCHEDULED);

        if (request.getNewScheduledAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("New interview time must be in the future");
        }

        InterviewStatus previousStatus = interview.getStatus();
        interview.setStatus(InterviewStatus.RESCHEDULED);
        interview.setScheduledAt(request.getNewScheduledAt());
        if (request.getDurationMinutes() != null) {
            interview.setDurationMinutes(request.getDurationMinutes());
        }
        if (request.getTimezone() != null) {
            interview.setTimezone(request.getTimezone());
        }

        Interview saved = interviewRepository.save(interview);
        recordStatusHistory(saved, previousStatus, InterviewStatus.RESCHEDULED, principal.getUserId(), request.getReason());

        eventPublisher.publishEvent("interview.rescheduled.v1", String.valueOf(saved.getId()), Map.of(
                "interviewId", saved.getId(),
                "companyId", saved.getCompanyId(),
                "applicationId", saved.getApplicationId(),
                "newScheduledAt", saved.getScheduledAt().toString(),
                "reason", request.getReason() != null ? request.getReason() : ""
        ), UUID.randomUUID().toString());

        log.info("Interview id={} successfully rescheduled to {}", saved.getId(), saved.getScheduledAt());
        return toInterviewResponse(saved);
    }

    @Override
    @Transactional
    public InterviewResponse confirmInterview(Long id, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(id);
        accessGuard.checkInterviewManageAccess(interview, principal);

        lifecycleValidator.validateTransition(interview.getStatus(), InterviewStatus.CONFIRMED);

        InterviewStatus prev = interview.getStatus();
        interview.setStatus(InterviewStatus.CONFIRMED);
        Interview saved = interviewRepository.save(interview);

        recordStatusHistory(saved, prev, InterviewStatus.CONFIRMED, principal.getUserId(), "Interview confirmed");
        return toInterviewResponse(saved);
    }

    @Override
    @Transactional
    public InterviewResponse startInterview(Long id, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(id);
        accessGuard.checkInterviewManageAccess(interview, principal);

        lifecycleValidator.validateTransition(interview.getStatus(), InterviewStatus.IN_PROGRESS);

        InterviewStatus prev = interview.getStatus();
        interview.setStatus(InterviewStatus.IN_PROGRESS);
        Interview saved = interviewRepository.save(interview);

        recordStatusHistory(saved, prev, InterviewStatus.IN_PROGRESS, principal.getUserId(), "Interview started");

        eventPublisher.publishEvent("interview.started.v1", String.valueOf(saved.getId()), Map.of(
                "interviewId", saved.getId(),
                "companyId", saved.getCompanyId(),
                "startedAt", LocalDateTime.now().toString()
        ), UUID.randomUUID().toString());

        return toInterviewResponse(saved);
    }

    @Override
    @Transactional
    public InterviewResponse completeInterview(Long id, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(id);
        accessGuard.checkInterviewManageAccess(interview, principal);

        lifecycleValidator.validateTransition(interview.getStatus(), InterviewStatus.COMPLETED);

        InterviewStatus prev = interview.getStatus();
        interview.setStatus(InterviewStatus.COMPLETED);
        Interview saved = interviewRepository.save(interview);

        recordStatusHistory(saved, prev, InterviewStatus.COMPLETED, principal.getUserId(), "Interview completed successfully");

        eventPublisher.publishEvent("interview.completed.v1", String.valueOf(saved.getId()), Map.of(
                "interviewId", saved.getId(),
                "companyId", saved.getCompanyId(),
                "completedAt", LocalDateTime.now().toString()
        ), UUID.randomUUID().toString());

        return toInterviewResponse(saved);
    }

    @Override
    @Transactional
    public InterviewResponse cancelInterview(Long id, InterviewCancelRequest request, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(id);
        accessGuard.checkInterviewManageAccess(interview, principal);

        lifecycleValidator.validateTransition(interview.getStatus(), InterviewStatus.CANCELLED);

        InterviewStatus prev = interview.getStatus();
        interview.setStatus(InterviewStatus.CANCELLED);
        Interview saved = interviewRepository.save(interview);

        recordStatusHistory(saved, prev, InterviewStatus.CANCELLED, principal.getUserId(), request.getReason());

        eventPublisher.publishEvent("interview.cancelled.v1", String.valueOf(saved.getId()), Map.of(
                "interviewId", saved.getId(),
                "companyId", saved.getCompanyId(),
                "reason", request.getReason() != null ? request.getReason() : "",
                "cancelledAt", LocalDateTime.now().toString()
        ), UUID.randomUUID().toString());

        log.info("Interview id={} cancelled by user={}", saved.getId(), principal.getUserId());
        return toInterviewResponse(saved);
    }

    @Override
    @Transactional
    public InterviewResponse markNoShow(Long id, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(id);
        accessGuard.checkInterviewManageAccess(interview, principal);

        lifecycleValidator.validateTransition(interview.getStatus(), InterviewStatus.NO_SHOW);

        InterviewStatus prev = interview.getStatus();
        interview.setStatus(InterviewStatus.NO_SHOW);
        Interview saved = interviewRepository.save(interview);

        recordStatusHistory(saved, prev, InterviewStatus.NO_SHOW, principal.getUserId(), "Candidate marked as no-show");
        return toInterviewResponse(saved);
    }

    @Override
    @Transactional
    public InterviewParticipantResponse assignParticipant(Long interviewId, InterviewParticipantRequest request, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(interviewId);
        accessGuard.checkInterviewManageAccess(interview, principal);

        Optional<InterviewParticipant> existing = participantRepository.findByInterviewIdAndUserId(interviewId, request.getUserId());
        if (existing.isPresent()) {
            throw new IllegalArgumentException("User " + request.getUserId() + " is already assigned to this interview");
        }

        InterviewParticipant participant = InterviewParticipant.builder()
                .interview(interview)
                .userId(request.getUserId())
                .name(request.getName())
                .email(request.getEmail())
                .role(request.getRole() != null ? request.getRole() : ParticipantRole.LEAD_INTERVIEWER)
                .status(ParticipantStatus.INVITED)
                .assignedAt(LocalDateTime.now())
                .build();

        InterviewParticipant saved = participantRepository.save(participant);
        return toParticipantResponse(saved);
    }

    @Override
    @Transactional
    public void removeParticipant(Long interviewId, Long userId, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(interviewId);
        accessGuard.checkInterviewManageAccess(interview, principal);

        participantRepository.deleteByInterviewIdAndUserId(interviewId, userId);
        log.info("Removed participant userId={} from interviewId={}", userId, interviewId);
    }

    @Override
    @Transactional
    public InterviewEvaluationResponse submitEvaluation(Long interviewId, InterviewEvaluationRequest request, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(interviewId);
        accessGuard.checkEvaluatorAccess(interview, principal);

        Optional<InterviewEvaluation> existingOpt = evaluationRepository.findByInterviewIdAndInterviewerId(interviewId, principal.getUserId());
        if (existingOpt.isPresent()) {
            InterviewEvaluation existing = existingOpt.get();
            if (existing.getEvaluationStatus() == EvaluationStatus.SUBMITTED && !request.isDraft()) {
                throw new IllegalStateException("Submitted interview evaluations are locked and cannot be overwritten");
            }
        }

        // Calculate weighted/averaged overall score
        int count = request.getSystemDesignScore() != null ? 4 : 3;
        double sum = request.getTechnicalScore() + request.getCommunicationScore() + request.getProblemSolvingScore()
                + (request.getSystemDesignScore() != null ? request.getSystemDesignScore() : 0);
        BigDecimal overallScore = BigDecimal.valueOf(sum / count).setScale(1, RoundingMode.HALF_UP);

        EvaluationStatus evalStatus = request.isDraft() ? EvaluationStatus.DRAFT : EvaluationStatus.SUBMITTED;

        InterviewEvaluation evaluation = existingOpt.orElseGet(() -> InterviewEvaluation.builder()
                .interview(interview)
                .interviewerId(principal.getUserId())
                .interviewerName(principal.getUsername())
                .interviewerEmail(principal.getEmail())
                .build());

        evaluation.setEvaluationStatus(evalStatus);
        evaluation.setTechnicalScore(request.getTechnicalScore());
        evaluation.setCommunicationScore(request.getCommunicationScore());
        evaluation.setProblemSolvingScore(request.getProblemSolvingScore());
        evaluation.setSystemDesignScore(request.getSystemDesignScore());
        evaluation.setOverallScore(overallScore);
        evaluation.setRecommendation(request.getRecommendation());
        evaluation.setFeedback(request.getFeedback());
        evaluation.setStrengths(request.getStrengths());
        evaluation.setAreasOfImprovement(request.getAreasOfImprovement());

        InterviewEvaluation saved = evaluationRepository.save(evaluation);

        if (evalStatus == EvaluationStatus.SUBMITTED) {
            eventPublisher.publishEvent("interview.feedback_submitted.v1", String.valueOf(interview.getId()), Map.of(
                    "interviewId", interview.getId(),
                    "evaluationId", saved.getId(),
                    "interviewerId", principal.getUserId(),
                    "recommendation", saved.getRecommendation().name(),
                    "overallScore", saved.getOverallScore().toString()
            ), UUID.randomUUID().toString());
        }

        log.info("Evaluation submitted for interviewId={} by interviewerId={} status={}", interviewId, principal.getUserId(), evalStatus);
        return toEvaluationResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewEvaluationResponse> getEvaluations(Long interviewId, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(interviewId);
        accessGuard.checkEvaluationReadAccess(interview, principal);

        return evaluationRepository.findByInterviewId(interviewId).stream()
                .map(this::toEvaluationResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewEvaluationResponse getEvaluationById(Long interviewId, Long evaluationId, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(interviewId);
        accessGuard.checkEvaluationReadAccess(interview, principal);

        InterviewEvaluation eval = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new NoSuchElementException("Evaluation not found with id: " + evaluationId));

        if (!eval.getInterview().getId().equals(interviewId)) {
            throw new IllegalArgumentException("Evaluation does not belong to interview: " + interviewId);
        }

        return toEvaluationResponse(eval);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewStatusHistoryResponse> getStatusHistory(Long interviewId, InterviewPrincipal principal) {
        Interview interview = findInterviewOrThrow(interviewId);
        accessGuard.checkInterviewReadAccess(interview, principal);

        return statusHistoryRepository.findByInterviewIdOrderByChangedAtAsc(interviewId).stream()
                .map(this::toStatusHistoryResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewSummaryResponse getSummaryMetrics(InterviewPrincipal principal) {
        Long companyId = principal.getCompanyId() != null ? principal.getCompanyId() : 1L;

        long scheduled = interviewRepository.countByCompanyIdAndStatus(companyId, InterviewStatus.SCHEDULED);
        long completed = interviewRepository.countByCompanyIdAndStatus(companyId, InterviewStatus.COMPLETED);
        long cancelled = interviewRepository.countByCompanyIdAndStatus(companyId, InterviewStatus.CANCELLED);
        long noShow = interviewRepository.countByCompanyIdAndStatus(companyId, InterviewStatus.NO_SHOW);
        long confirmed = interviewRepository.countByCompanyIdAndStatus(companyId, InterviewStatus.CONFIRMED);

        return InterviewSummaryResponse.builder()
                .totalScheduled(scheduled)
                .totalCompleted(completed)
                .totalCancelled(cancelled)
                .totalNoShow(noShow)
                .totalUpcoming(scheduled + confirmed)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewResponse getInterviewInternal(Long id) {
        Interview interview = findInterviewOrThrow(id);
        return toInterviewResponse(interview);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewResponse> getInterviewsForApplicationInternal(Long applicationId) {
        return interviewRepository.findByApplicationId(applicationId).stream()
                .map(this::toInterviewResponse)
                .collect(Collectors.toList());
    }

    private Interview findInterviewOrThrow(Long id) {
        return interviewRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Interview not found with id: " + id));
    }

    private void recordStatusHistory(Interview interview, InterviewStatus prev, InterviewStatus next, Long changedBy, String reason) {
        InterviewStatusHistory history = InterviewStatusHistory.builder()
                .interview(interview)
                .previousStatus(prev)
                .newStatus(next)
                .changedByUserId(changedBy)
                .reason(reason)
                .changedAt(LocalDateTime.now())
                .build();
        statusHistoryRepository.save(history);
    }

    private String generateMeetingLink(String platform) {
        if ("Microsoft Teams".equalsIgnoreCase(platform)) {
            return "https://teams.microsoft.com/l/meetup-join/" + UUID.randomUUID();
        } else if ("Zoom".equalsIgnoreCase(platform)) {
            return "https://zoom.us/j/" + (1000000000L + new Random().nextInt(900000000));
        }
        // Default Google Meet
        return "https://meet.google.com/" + UUID.randomUUID().toString().substring(0, 10);
    }

    private InterviewResponse toInterviewResponse(Interview interview) {
        List<InterviewParticipantResponse> pList = interview.getParticipants() != null
                ? interview.getParticipants().stream().map(this::toParticipantResponse).collect(Collectors.toList())
                : List.of();

        List<InterviewEvaluationResponse> eList = interview.getEvaluations() != null
                ? interview.getEvaluations().stream().map(this::toEvaluationResponse).collect(Collectors.toList())
                : List.of();

        return InterviewResponse.builder()
                .id(interview.getId())
                .companyId(interview.getCompanyId())
                .workspaceId(interview.getWorkspaceId())
                .applicationId(interview.getApplicationId())
                .jobId(interview.getJobId())
                .candidateId(interview.getCandidateId())
                .round(interview.getRound())
                .interviewType(interview.getInterviewType())
                .status(interview.getStatus())
                .interviewTitle(interview.getInterviewTitle())
                .description(interview.getDescription())
                .scheduledAt(interview.getScheduledAt())
                .durationMinutes(interview.getDurationMinutes())
                .timezone(interview.getTimezone())
                .location(interview.getLocation())
                .meetingLink(interview.getMeetingLink())
                .meetingPlatform(interview.getMeetingPlatform())
                .keyFocusAreas(interview.getKeyFocusAreas())
                .notes(interview.getNotes())
                .version(interview.getVersion())
                .createdAt(interview.getCreatedAt())
                .updatedAt(interview.getUpdatedAt())
                .participants(pList)
                .evaluations(eList)
                .build();
    }

    private InterviewParticipantResponse toParticipantResponse(InterviewParticipant p) {
        return InterviewParticipantResponse.builder()
                .id(p.getId())
                .interviewId(p.getInterview().getId())
                .userId(p.getUserId())
                .name(p.getName())
                .email(p.getEmail())
                .role(p.getRole())
                .status(p.getStatus())
                .assignedAt(p.getAssignedAt())
                .build();
    }

    private InterviewEvaluationResponse toEvaluationResponse(InterviewEvaluation e) {
        return InterviewEvaluationResponse.builder()
                .id(e.getId())
                .interviewId(e.getInterview().getId())
                .interviewerId(e.getInterviewerId())
                .interviewerName(e.getInterviewerName())
                .interviewerEmail(e.getInterviewerEmail())
                .evaluationStatus(e.getEvaluationStatus())
                .technicalScore(e.getTechnicalScore())
                .communicationScore(e.getCommunicationScore())
                .problemSolvingScore(e.getProblemSolvingScore())
                .systemDesignScore(e.getSystemDesignScore())
                .overallScore(e.getOverallScore())
                .recommendation(e.getRecommendation())
                .feedback(e.getFeedback())
                .strengths(e.getStrengths())
                .areasOfImprovement(e.getAreasOfImprovement())
                .submittedAt(e.getSubmittedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private InterviewStatusHistoryResponse toStatusHistoryResponse(InterviewStatusHistory h) {
        return InterviewStatusHistoryResponse.builder()
                .id(h.getId())
                .interviewId(h.getInterview().getId())
                .previousStatus(h.getPreviousStatus())
                .newStatus(h.getNewStatus())
                .changedByUserId(h.getChangedByUserId())
                .reason(h.getReason())
                .changedAt(h.getChangedAt())
                .build();
    }
}
