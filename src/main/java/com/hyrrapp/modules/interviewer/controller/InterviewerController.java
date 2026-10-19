package com.hyrrapp.modules.interviewer.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationRequest;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationResponse;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recommendation.dto.InterviewPreparationDossierDto;
import com.hyrrapp.modules.recommendation.dto.request.UpdatePrepChecklistRequest;
import com.hyrrapp.modules.recommendation.service.InterviewPrepRecommendationService;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/interviewer")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
public class InterviewerController {

    private final InterviewRepository interviewRepository;
    private final InterviewEvaluationRepository interviewEvaluationRepository;
    private final UserRepository userRepository;
    private final com.hyrrapp.config.redis.CacheInvalidationService cacheInvalidationService;
    private final InterviewPrepRecommendationService interviewPrepRecommendationService;

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    @org.springframework.cache.annotation.Cacheable(value = "hirr_dashboard", key = "'interviewer:' + (#userPrincipal != null ? #userPrincipal.id : 0)")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getInterviewerDashboard(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<Interview> assignedInterviews = interviewRepository.findAll().stream()
                .filter(i -> i.getInterviewer() != null && i.getInterviewer().getId().equals(currentUser.getId()))
                .sorted(Comparator.comparing(Interview::getScheduledAt))
                .toList();

        long myInterviewsCount = assignedInterviews.size();

        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        java.time.LocalDateTime endOfToday = now.toLocalDate().atTime(23, 59, 59);

        List<Interview> todayInterviews = assignedInterviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.SCHEDULED &&
                        !i.getScheduledAt().isBefore(now.minusHours(1)) &&
                        !i.getScheduledAt().isAfter(endOfToday))
                .toList();

        List<Interview> upcomingInterviews = assignedInterviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.SCHEDULED && i.getScheduledAt().isAfter(now))
                .toList();

        List<Interview> pendingEvaluations = assignedInterviews.stream()
                .filter(i -> (i.getStatus() == InterviewStatus.COMPLETED || i.getScheduledAt().isBefore(now)) &&
                        !interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(i.getId(), currentUser.getId()))
                .toList();

        long completedInterviews = assignedInterviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.COMPLETED &&
                        interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(i.getId(), currentUser.getId()))
                .count();

        long totalHandled = completedInterviews + pendingEvaluations.size();
        int completionRate = totalHandled > 0 ? (int) Math.round(((double) completedInterviews / totalHandled) * 100.0) : 100;

        Map<String, Object> kpis = new HashMap<>();
        kpis.put("todayInterviews", todayInterviews.size());
        kpis.put("upcomingInterviews", upcomingInterviews.size());
        kpis.put("pendingEvaluations", pendingEvaluations.size());
        kpis.put("completedInterviews", completedInterviews);
        kpis.put("interviewCompletionRate", completionRate);
        kpis.put("thisWeekCount", assignedInterviews.size());
        kpis.put("feedbackPendingCount", pendingEvaluations.size());

        Map<String, Object> nextInterview = null;
        if (!upcomingInterviews.isEmpty()) {
            Interview next = upcomingInterviews.get(0);
            com.hyrrapp.modules.application.entity.JobApplication app = next.getApplication();
            nextInterview = new HashMap<>();
            nextInterview.put("id", next.getId());
            nextInterview.put("time", next.getScheduledAt().format(java.time.format.DateTimeFormatter.ofPattern("hh:mm a")));
            nextInterview.put("candidateName", app != null && app.getUser() != null ? app.getUser().getName() : "Candidate");
            nextInterview.put("candidateId", app != null && app.getUser() != null ? app.getUser().getId() : 0);
            nextInterview.put("position", app != null && app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer");
            nextInterview.put("round", next.getRound() != null ? next.getRound().name() : "Technical Interview");
            nextInterview.put("duration", (next.getDurationMinutes() != null ? next.getDurationMinutes() : 45) + " minutes");
            nextInterview.put("meetingUrl", next.getMeetingLink() != null ? next.getMeetingLink() : "/app/interviewer/interview-details/?id=" + next.getId());
        }

        List<Map<String, Object>> todayList = todayInterviews.stream().map(iv -> {
            com.hyrrapp.modules.application.entity.JobApplication app = iv.getApplication();
            Map<String, Object> map = new HashMap<>();
            map.put("id", iv.getId());
            map.put("time", iv.getScheduledAt().format(java.time.format.DateTimeFormatter.ofPattern("hh:mm a")));
            map.put("candidateName", app != null && app.getUser() != null ? app.getUser().getName() : "Candidate");
            map.put("candidateId", app != null && app.getUser() != null ? app.getUser().getId() : 0);
            map.put("position", app != null && app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer");
            map.put("round", iv.getRound() != null ? iv.getRound().name() : "Technical");
            map.put("status", iv.getStatus() != null ? iv.getStatus().name() : "Scheduled");
            map.put("meetingUrl", iv.getMeetingLink() != null ? iv.getMeetingLink() : "/app/interviewer/interview-details/?id=" + iv.getId());
            return map;
        }).toList();

        List<Map<String, Object>> pendingEvalList = pendingEvaluations.stream().map(iv -> {
            com.hyrrapp.modules.application.entity.JobApplication app = iv.getApplication();
            Map<String, Object> map = new HashMap<>();
            map.put("id", iv.getId());
            map.put("candidateId", app != null && app.getUser() != null ? app.getUser().getId() : 0);
            map.put("candidateName", app != null && app.getUser() != null ? app.getUser().getName() : "Candidate");
            map.put("position", app != null && app.getJobTitle() != null ? app.getJobTitle() : "Software Engineer");
            map.put("round", iv.getRound() != null ? iv.getRound().name() : "Technical");
            map.put("date", iv.getScheduledAt().format(java.time.format.DateTimeFormatter.ofPattern("MMM dd, yyyy")));
            return map;
        }).toList();

        Map<String, Object> stats = new HashMap<>();
        stats.put("assignedInterviews", myInterviewsCount);
        stats.put("pendingEvaluations", pendingEvaluations.size());
        stats.put("kpis", kpis);
        stats.put("nextInterview", nextInterview);
        stats.put("todayInterviewsList", todayList);
        stats.put("pendingEvaluationsList", pendingEvalList);

        return ResponseEntity.ok(ApiResponse.success("Interviewer dashboard stats retrieved successfully", stats));
    }

    @GetMapping("/interviews")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PageResponse<InterviewResponse>>> getMyInterviews(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String filter,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false, name = "query") String queryParam,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "scheduledAt"));

        String keyword = (search != null && !search.isBlank()) ? search : queryParam;

        Specification<Interview> spec = (root, jpaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // If user is INTERVIEWER role, enforce that they only see interviews assigned to them
            if (currentUser.getRole() == Role.INTERVIEWER) {
                predicates.add(cb.equal(root.get("interviewer").get("id"), currentUser.getId()));
            }

            // Filter parameter (e.g. upcoming, today, completed)
            String effectiveFilter = (filter != null && !filter.isBlank()) ? filter.trim().toLowerCase() : "";
            java.time.LocalDateTime now = java.time.LocalDateTime.now();
            java.time.LocalDateTime endOfToday = now.toLocalDate().atTime(23, 59, 59);

            if ("today".equals(effectiveFilter)) {
                predicates.add(cb.equal(root.get("status"), InterviewStatus.SCHEDULED));
                predicates.add(cb.greaterThanOrEqualTo(root.get("scheduledAt"), now.minusHours(1)));
                predicates.add(cb.lessThanOrEqualTo(root.get("scheduledAt"), endOfToday));
            } else if ("upcoming".equals(effectiveFilter)) {
                predicates.add(cb.equal(root.get("status"), InterviewStatus.SCHEDULED));
                predicates.add(cb.greaterThanOrEqualTo(root.get("scheduledAt"), now));
            } else if ("completed".equals(effectiveFilter)) {
                predicates.add(cb.equal(root.get("status"), InterviewStatus.COMPLETED));
            } else if (status != null && !status.isBlank()) {
                try {
                    InterviewStatus st = InterviewStatus.valueOf(status.trim().toUpperCase());
                    predicates.add(cb.equal(root.get("status"), st));
                } catch (IllegalArgumentException ignored) {}
            }

            if (keyword != null && !keyword.isBlank()) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                Predicate candMatch = cb.like(cb.lower(root.get("application").get("user").get("name")), pattern);
                Predicate jobMatch = cb.like(cb.lower(root.get("application").get("jobTitle")), pattern);
                predicates.add(cb.or(candMatch, jobMatch));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Interview> interviews = interviewRepository.findAll(spec, pageable);
        List<InterviewResponse> dtoList = interviews.getContent().stream()
                .map(InterviewResponse::fromEntity)
                .toList();
        Page<InterviewResponse> dtoPage = new PageImpl<>(dtoList, pageable, interviews.getTotalElements());
        return ResponseEntity.ok(ApiResponse.success("Assigned interviews retrieved successfully", PageResponse.of(dtoPage)));
    }

    @GetMapping("/interviews/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<InterviewResponse>> getInterviewDetails(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + id));

        verifyInterviewerAccess(interview, currentUser);
        return ResponseEntity.ok(ApiResponse.success("Interview details retrieved successfully", InterviewResponse.fromEntity(interview)));
    }

    @PostMapping("/interviews/{id}/evaluation")
    @Transactional
    public ResponseEntity<ApiResponse<InterviewEvaluationResponse>> submitEvaluation(
            @PathVariable Long id,
            @Valid @RequestBody InterviewEvaluationRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + id));

        verifyInterviewerAccess(interview, currentUser);

        if (interviewEvaluationRepository.existsByInterviewIdAndInterviewerId(id, currentUser.getId())) {
            throw new DuplicateResourceException("You have already submitted an evaluation for this interview");
        }

        int sysScore = request.getSystemDesignScore() != null ? request.getSystemDesignScore() : 4;
        double avgScore = (request.getTechnicalScore() + request.getCommunicationScore() + request.getProblemSolvingScore() + sysScore) / 4.0;
        BigDecimal overallScore = BigDecimal.valueOf(avgScore).setScale(1, RoundingMode.HALF_UP);

        InterviewEvaluation evaluation = InterviewEvaluation.builder()
                .interview(interview)
                .interviewer(currentUser)
                .technicalScore(request.getTechnicalScore())
                .communicationScore(request.getCommunicationScore())
                .problemSolvingScore(request.getProblemSolvingScore())
                .systemDesignScore(sysScore)
                .overallScore(overallScore)
                .recommendation(request.getRecommendation())
                .feedback(request.getFeedback())
                .build();

        InterviewEvaluation saved = interviewEvaluationRepository.save(evaluation);

        interview.setStatus(InterviewStatus.COMPLETED);
        interviewRepository.save(interview);

        cacheInvalidationService.invalidateInterviewPrep(currentUser.getId(), null);
        cacheInvalidationService.invalidateInterviewDossier(interview.getId());

        InterviewEvaluationResponse response = InterviewEvaluationResponse.builder()
                .id(saved.getId())
                .interviewId(interview.getId())
                .interviewerId(currentUser.getId())
                .interviewerName(currentUser.getName())
                .technicalScore(saved.getTechnicalScore())
                .communicationScore(saved.getCommunicationScore())
                .problemSolvingScore(saved.getProblemSolvingScore())
                .systemDesignScore(saved.getSystemDesignScore())
                .overallScore(saved.getOverallScore())
                .recommendation(saved.getRecommendation())
                .feedback(saved.getFeedback())
                .submittedAt(saved.getSubmittedAt())
                .updatedAt(saved.getUpdatedAt())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Interview evaluation submitted successfully", response));
    }

    @GetMapping("/interviews/{id}/evaluation")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<InterviewEvaluationResponse>> getEvaluation(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        User currentUser = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + id));

        verifyInterviewerAccess(interview, currentUser);

        InterviewEvaluation evaluation = interviewEvaluationRepository.findByInterviewIdAndInterviewerId(id, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Evaluation not found for interview id: " + id));

        InterviewEvaluationResponse response = InterviewEvaluationResponse.builder()
                .id(evaluation.getId())
                .interviewId(interview.getId())
                .interviewerId(evaluation.getInterviewer().getId())
                .interviewerName(evaluation.getInterviewer().getName())
                .technicalScore(evaluation.getTechnicalScore())
                .communicationScore(evaluation.getCommunicationScore())
                .problemSolvingScore(evaluation.getProblemSolvingScore())
                .systemDesignScore(evaluation.getSystemDesignScore())
                .overallScore(evaluation.getOverallScore())
                .recommendation(evaluation.getRecommendation())
                .feedback(evaluation.getFeedback())
                .submittedAt(evaluation.getSubmittedAt())
                .updatedAt(evaluation.getUpdatedAt())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Interview evaluation retrieved successfully", response));
    }

    @GetMapping("/interviews/{id}/prep-dossier")
    public ResponseEntity<ApiResponse<InterviewPreparationDossierDto>> getInterviewPreparationDossier(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewPreparationDossierDto dossier = interviewPrepRecommendationService
                .getInterviewPreparationDossier(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Interview preparation dossier retrieved successfully", dossier));
    }

    @PatchMapping("/interviews/{id}/checklist")
    public ResponseEntity<ApiResponse<InterviewPreparationDossierDto>> updatePrepChecklist(
            @PathVariable Long id,
            @RequestBody UpdatePrepChecklistRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        InterviewPreparationDossierDto updated = interviewPrepRecommendationService
                .updatePrepChecklist(userPrincipal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Interview preparation checklist updated successfully", updated));
    }

    @PostMapping("/evaluations/{id}/submit")
    @Transactional
    public ResponseEntity<ApiResponse<InterviewEvaluationResponse>> submitEvaluationLegacy(
            @PathVariable Long id,
            @Valid @RequestBody InterviewEvaluationRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        return submitEvaluation(id, request, userPrincipal);
    }

    @GetMapping("/evaluations/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<InterviewEvaluationResponse>> getEvaluationLegacy(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        return getEvaluation(id, userPrincipal);
    }

    private void verifyInterviewerAccess(Interview interview, User currentUser) {
        if (currentUser.getRole() == Role.ADMIN || currentUser.getRole() == Role.SUPER_ADMIN ||
            currentUser.getRole() == Role.COMPANY_OWNER || currentUser.getRole() == Role.COMPANY_ADMIN ||
            currentUser.getRole() == Role.RECRUITER) {
            return;
        }

        if (interview.getInterviewer() == null || !interview.getInterviewer().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Access denied: You are not assigned as the interviewer for interview ID " + interview.getId());
        }
    }
}
