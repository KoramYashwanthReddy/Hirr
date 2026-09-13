package com.hyrrapp.modules.recruiter.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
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

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/recruiter")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
public class RecruiterController {

    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final UserRepository userRepository;

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getRecruiterDashboard(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        long totalJobs = jobPostingRepository.count();
        long activeJobs = jobPostingRepository.countByStatus("ACTIVE");
        long totalApplications = jobApplicationRepository.count();
        long scheduledInterviews = interviewRepository.countByStatus(InterviewStatus.SCHEDULED);

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalJobs", totalJobs);
        stats.put("activeJobs", activeJobs);
        stats.put("totalApplications", totalApplications);
        stats.put("scheduledInterviews", scheduledInterviews);

        return ResponseEntity.ok(ApiResponse.success("Recruiter dashboard stats retrieved successfully", stats));
    }

    @GetMapping("/jobs")
    public ResponseEntity<ApiResponse<PageResponse<JobPosting>>> getJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<JobPosting> jobPage = jobPostingRepository.searchJobs(query, status, null, null, null, pageable);
        return ResponseEntity.ok(ApiResponse.success("Jobs retrieved successfully", PageResponse.of(jobPage)));
    }

    @PostMapping("/jobs")
    public ResponseEntity<ApiResponse<JobPosting>> createJob(@RequestBody JobPosting job) {
        if (job.getStatus() == null || job.getStatus().isBlank()) {
            job.setStatus("ACTIVE");
        }
        JobPosting saved = jobPostingRepository.save(job);
        return ResponseEntity.ok(ApiResponse.success("Job posting created successfully", saved));
    }

    @PutMapping("/jobs/{id}")
    public ResponseEntity<ApiResponse<JobPosting>> updateJob(@PathVariable Long id, @RequestBody JobPosting jobDetails) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        job.setTitle(jobDetails.getTitle());
        job.setCompany(jobDetails.getCompany());
        job.setLocation(jobDetails.getLocation());
        job.setEmploymentType(jobDetails.getEmploymentType());
        job.setDepartment(jobDetails.getDepartment());
        job.setExperienceLevel(jobDetails.getExperienceLevel());
        job.setStatus(jobDetails.getStatus());
        job.setDescription(jobDetails.getDescription());
        job.setSkills(jobDetails.getSkills());

        JobPosting updated = jobPostingRepository.save(job);
        return ResponseEntity.ok(ApiResponse.success("Job posting updated successfully", updated));
    }

    @GetMapping("/applications")
    public ResponseEntity<ApiResponse<PageResponse<JobApplication>>> getApplications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String status) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<JobApplication> apps = jobApplicationRepository.findAll(pageable);
        return ResponseEntity.ok(ApiResponse.success("Applications retrieved successfully", PageResponse.of(apps)));
    }

    @PutMapping("/applications/{id}/status")
    public ResponseEntity<ApiResponse<JobApplication>> updateApplicationStatus(
            @PathVariable Long id,
            @RequestParam ApplicationStatus status) {

        JobApplication application = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + id));

        application.setStatus(status);
        JobApplication updated = jobApplicationRepository.save(application);
        return ResponseEntity.ok(ApiResponse.success("Application status updated successfully", updated));
    }

    @GetMapping("/pipeline")
    public ResponseEntity<ApiResponse<Map<String, Long>>> getPipelineStats() {
        Map<String, Long> pipeline = new LinkedHashMap<>();
        for (ApplicationStatus status : ApplicationStatus.values()) {
            pipeline.put(status.name(), jobApplicationRepository.countByStatus(status));
        }
        return ResponseEntity.ok(ApiResponse.success("Pipeline summary retrieved successfully", pipeline));
    }

    @GetMapping("/interviews")
    public ResponseEntity<ApiResponse<PageResponse<Interview>>> getInterviews(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "scheduledAt"));
        Page<Interview> pageResult = interviewRepository.findAll(pageable);
        return ResponseEntity.ok(ApiResponse.success("Interviews retrieved successfully", PageResponse.of(pageResult)));
    }

    @Data
    public static class ScheduleInterviewRequest {
        private Long applicationId;
        private Long interviewerUserId;
        private String interviewerName;
        private String interviewerEmail;
        private String round;
        private String interviewType;
        private LocalDateTime scheduledAt;
        private Integer durationMinutes;
        private String location;
        private String meetingLink;
        private String notes;
    }

    @PostMapping("/interviews")
    public ResponseEntity<ApiResponse<Interview>> scheduleInterview(@RequestBody ScheduleInterviewRequest req) {
        JobApplication app = jobApplicationRepository.findById(req.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Job Application not found with id: " + req.getApplicationId()));

        User interviewer = null;
        if (req.getInterviewerUserId() != null) {
            interviewer = userRepository.findById(req.getInterviewerUserId()).orElse(null);
        }

        Interview interview = Interview.builder()
                .application(app)
                .interviewer(interviewer)
                .interviewerName(req.getInterviewerName() != null ? req.getInterviewerName() : (interviewer != null ? interviewer.getName() : null))
                .interviewerEmail(req.getInterviewerEmail() != null ? req.getInterviewerEmail() : (interviewer != null ? interviewer.getEmail() : null))
                .round(parseInterviewRound(req.getRound()))
                .interviewType(parseInterviewType(req.getInterviewType()))
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(req.getScheduledAt() != null ? req.getScheduledAt() : LocalDateTime.now().plusDays(1))
                .durationMinutes(req.getDurationMinutes() != null ? req.getDurationMinutes() : 60)
                .location(req.getLocation())
                .meetingLink(req.getMeetingLink())
                .notes(req.getNotes())
                .build();

        Interview saved = interviewRepository.save(interview);

        // Transition application to INTERVIEW stage if not already
        if (app.getStatus() != ApplicationStatus.INTERVIEW && app.getStatus() != ApplicationStatus.OFFER) {
            app.setStatus(ApplicationStatus.INTERVIEW);
            jobApplicationRepository.save(app);
        }

        return ResponseEntity.ok(ApiResponse.success("Interview scheduled successfully", saved));
    }

    private InterviewRound parseInterviewRound(String val) {
        if (val == null) return InterviewRound.TECHNICAL;
        try {
            return InterviewRound.valueOf(val.toUpperCase());
        } catch (Exception e) {
            return InterviewRound.TECHNICAL;
        }
    }

    private InterviewType parseInterviewType(String val) {
        if (val == null) return InterviewType.VIDEO;
        try {
            return InterviewType.valueOf(val.toUpperCase());
        } catch (Exception e) {
            return InterviewType.VIDEO;
        }
    }
}
