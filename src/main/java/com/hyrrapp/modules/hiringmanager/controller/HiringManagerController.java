package com.hyrrapp.modules.hiringmanager.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/hiring-manager")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")
public class HiringManagerController {

    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final InterviewEvaluationRepository interviewEvaluationRepository;
    private final com.hyrrapp.config.redis.CacheInvalidationService cacheInvalidationService;

    @GetMapping("/dashboard")
    @org.springframework.cache.annotation.Cacheable(value = "hirr_dashboard", key = "'hiringmanager:' + (#userPrincipal != null ? #userPrincipal.id : 0)")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDashboard(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        long openPositions = jobPostingRepository.countByStatus("ACTIVE");
        long pendingReviews = jobApplicationRepository.countByStatus(ApplicationStatus.SCREENING);
        long totalInterviews = interviewRepository.count();
        long totalCandidates = jobApplicationRepository.count();

        Map<String, Long> pipeline = new HashMap<>();
        pipeline.put("APPLIED", jobApplicationRepository.countByStatus(ApplicationStatus.APPLIED));
        pipeline.put("SCREENING", pendingReviews);
        pipeline.put("INTERVIEW", jobApplicationRepository.countByStatus(ApplicationStatus.INTERVIEW));
        pipeline.put("OFFER", jobApplicationRepository.countByStatus(ApplicationStatus.OFFER));
        pipeline.put("REJECTED", jobApplicationRepository.countByStatus(ApplicationStatus.REJECTED));
        pipeline.put("WITHDRAWN", jobApplicationRepository.countByStatus(ApplicationStatus.WITHDRAWN));

        Map<String, Object> stats = new HashMap<>();
        stats.put("openPositions", openPositions);
        stats.put("pendingReviews", pendingReviews);
        stats.put("totalInterviews", totalInterviews);
        stats.put("totalCandidates", totalCandidates);
        stats.put("pipeline", pipeline);

        return ResponseEntity.ok(ApiResponse.success("Hiring Manager dashboard stats retrieved successfully", stats));
    }

    @GetMapping("/positions")
    public ResponseEntity<ApiResponse<PageResponse<JobPosting>>> getOpenPositions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<JobPosting> jobs = jobPostingRepository.searchJobs(null, "ACTIVE", null, null, null, pageable);
        return ResponseEntity.ok(ApiResponse.success("Open positions retrieved successfully", PageResponse.of(jobs)));
    }

    @GetMapping("/applications")
    public ResponseEntity<ApiResponse<PageResponse<JobApplication>>> getApplications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) ApplicationStatus status) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<JobApplication> apps;
        if (status != null) {
            apps = jobApplicationRepository.findAll(
                    (root, query, cb) -> cb.equal(root.get("status"), status),
                    pageable
            );
        } else {
            apps = jobApplicationRepository.findAll(pageable);
        }
        return ResponseEntity.ok(ApiResponse.success("Applications for review retrieved successfully", PageResponse.of(apps)));
    }

    @Data
    public static class DecisionRequest {
        private ApplicationStatus status;
        private String feedback;
    }

    @PutMapping("/applications/{id}/decision")
    public ResponseEntity<ApiResponse<JobApplication>> makeHiringDecision(
            @PathVariable Long id,
            @RequestBody DecisionRequest request) {

        JobApplication application = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + id));

        application.setStatus(request.getStatus());
        if (request.getFeedback() != null && !request.getFeedback().isBlank()) {
            String updatedNotes = (application.getNotes() != null ? application.getNotes() + "\n" : "") +
                    "[Hiring Manager Decision - " + request.getStatus() + "]: " + request.getFeedback();
            application.setNotes(updatedNotes);
        }

        JobApplication saved = jobApplicationRepository.save(application);
        cacheInvalidationService.invalidateInterviewPrep(null, null);
        return ResponseEntity.ok(ApiResponse.success("Hiring decision submitted successfully", saved));
    }

    @GetMapping("/applications/{id}/evaluations")
    public ResponseEntity<ApiResponse<List<InterviewEvaluation>>> getApplicationEvaluations(@PathVariable Long id) {
        JobApplication application = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + id));

        List<InterviewEvaluation> evaluations = interviewEvaluationRepository.findAll().stream()
                .filter(eval -> eval.getInterview() != null && eval.getInterview().getApplication().getId().equals(id))
                .toList();

        return ResponseEntity.ok(ApiResponse.success("Interview evaluations retrieved successfully", evaluations));
    }
}
