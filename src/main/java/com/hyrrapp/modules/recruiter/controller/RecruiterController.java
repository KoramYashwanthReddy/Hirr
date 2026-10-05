package com.hyrrapp.modules.recruiter.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;

@RestController
@RequestMapping("/api/recruiter")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')")
public class RecruiterController {

    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final com.hyrrapp.config.redis.CacheInvalidationService cacheInvalidationService;

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    @org.springframework.cache.annotation.Cacheable(value = "hirr_dashboard", key = "'recruiter:' + (#userPrincipal != null ? #userPrincipal.username : 'anon')")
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
    @Transactional(readOnly = true)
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
    @Transactional
    public ResponseEntity<ApiResponse<JobPosting>> createJob(@RequestBody JobPosting job) {
        if (job.getStatus() == null || job.getStatus().isBlank()) {
            job.getStatus();
            job.setStatus("ACTIVE");
        }
        JobPosting saved = jobPostingRepository.save(job);
        cacheInvalidationService.invalidateJobCache(saved.getCompanyId(), saved.getId());
        return ResponseEntity.ok(ApiResponse.success("Job posting created successfully", saved));
    }

    @PutMapping("/jobs/{id}")
    @Transactional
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
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PageResponse<JobApplicationResponse>>> getApplications(
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) String status,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Long targetCompanyId = companyId;
        String companyName = null;

        if (targetCompanyId == null && userPrincipal != null) {
            User user = userRepository.findByEmail(userPrincipal.getUsername()).orElse(null);
            if (user != null && companyMemberRepository != null) {
                List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
                if (memberships != null && !memberships.isEmpty() && memberships.get(0).getCompany() != null) {
                    targetCompanyId = memberships.get(0).getCompany().getId();
                    companyName = memberships.get(0).getCompany().getName();
                } else if (user.getCompanyName() != null && !user.getCompanyName().isBlank()) {
                    companyName = user.getCompanyName();
                }
            }
        }

        if (targetCompanyId != null) {
            Optional<Company> compOpt = companyRepository.findById(targetCompanyId);
            if (compOpt.isPresent() && compOpt.get().getName() != null) {
                companyName = compOpt.get().getName();
            }
        }

        if (companyName == null || companyName.isBlank()) {
            return ResponseEntity.ok(ApiResponse.success("Applications retrieved successfully", PageResponse.of(Page.empty(pageable))));
        }

        Page<JobApplication> apps;
        if (status != null && !status.isBlank() && !status.equalsIgnoreCase("ALL")) {
            try {
                ApplicationStatus appStatus = ApplicationStatus.valueOf(status.toUpperCase());
                apps = jobApplicationRepository.findByCompanyNameIgnoreCaseAndStatus(companyName, appStatus, pageable);
            } catch (Exception e) {
                apps = jobApplicationRepository.findByCompanyNameIgnoreCase(companyName, pageable);
            }
        } else {
            apps = jobApplicationRepository.findByCompanyNameIgnoreCase(companyName, pageable);
        }

        List<JobApplicationResponse> dtoList = apps.getContent().stream()
                .map(JobApplicationResponse::fromEntity)
                .toList();
        Page<JobApplicationResponse> dtoPage = new PageImpl<>(dtoList, pageable, apps.getTotalElements());
        return ResponseEntity.ok(ApiResponse.success("Applications retrieved successfully", PageResponse.of(dtoPage)));
    }

    @PutMapping("/applications/{id}/status")
    @Transactional
    public ResponseEntity<ApiResponse<JobApplicationResponse>> updateApplicationStatus(
            @PathVariable Long id,
            @RequestParam ApplicationStatus status) {

        JobApplication application = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + id));

        application.setStatus(status);
        JobApplication updated = jobApplicationRepository.save(application);
        return ResponseEntity.ok(ApiResponse.success("Application status updated successfully", JobApplicationResponse.fromEntity(updated)));
    }

    @GetMapping("/pipeline")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Map<String, Object>>> getPipelineStats(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Map<String, Object> pipeline = new LinkedHashMap<>();
        Long targetCompanyId = companyId;
        String compName = null;

        if (targetCompanyId == null && userPrincipal != null) {
            User user = userRepository.findByEmail(userPrincipal.getUsername()).orElse(null);
            if (user != null && companyMemberRepository != null) {
                List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
                if (memberships != null && !memberships.isEmpty() && memberships.get(0).getCompany() != null) {
                    targetCompanyId = memberships.get(0).getCompany().getId();
                    compName = memberships.get(0).getCompany().getName();
                } else if (user.getCompanyName() != null && !user.getCompanyName().isBlank()) {
                    compName = user.getCompanyName();
                }
            }
        }

        if (targetCompanyId != null && compName == null) {
            Optional<Company> compOpt = companyRepository.findById(targetCompanyId);
            if (compOpt.isPresent()) {
                compName = compOpt.get().getName();
            }
        }

        long total = 0;
        long applied = 0;
        long screening = 0;
        long interviews = 0;
        long offers = 0;
        long hired = 0;

        if (compName != null && !compName.isBlank()) {
            total = jobApplicationRepository.countByCompanyNameIgnoreCase(compName);
            applied = jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(compName, ApplicationStatus.APPLIED);
            screening = jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(compName, ApplicationStatus.SCREENING);
            interviews = jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(compName, ApplicationStatus.INTERVIEW);
            offers = jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(compName, ApplicationStatus.OFFER);
            hired = 0;
        }

        long activeReview = applied + screening;
        double acceptanceRate = total > 0 ? (double) (offers + hired) / total * 100.0 : 0.0;

        pipeline.put("total", total);
        pipeline.put("applied", applied);
        pipeline.put("new", applied);
        pipeline.put("screening", screening);
        pipeline.put("interviews", interviews);
        pipeline.put("offers", offers + hired);
        pipeline.put("activeReview", activeReview);
        pipeline.put("offerAcceptanceRate", Math.round(acceptanceRate * 10.0) / 10.0);

        for (ApplicationStatus status : ApplicationStatus.values()) {
            if (compName != null && !compName.isBlank()) {
                pipeline.put(status.name(), jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(compName, status));
            } else {
                pipeline.put(status.name(), 0L);
            }
        }
        return ResponseEntity.ok(ApiResponse.success("Pipeline summary retrieved successfully", pipeline));
    }

    @GetMapping("/interviews")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PageResponse<InterviewResponse>>> getInterviews(
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "scheduledAt"));
        Page<Interview> pageResult;
        if (companyId != null) {
            Optional<Company> compOpt = companyRepository.findById(companyId);
            if (compOpt.isPresent() && compOpt.get().getName() != null) {
                pageResult = interviewRepository.findByApplicationCompanyNameIgnoreCase(compOpt.get().getName(), pageable);
            } else {
                pageResult = Page.empty(pageable);
            }
        } else {
            pageResult = Page.empty(pageable);
        }

        List<InterviewResponse> dtoList = pageResult.getContent().stream()
                .map(InterviewResponse::fromEntity)
                .toList();
        Page<InterviewResponse> dtoPage = new PageImpl<>(dtoList, pageable, pageResult.getTotalElements());
        return ResponseEntity.ok(ApiResponse.success("Interviews retrieved successfully", PageResponse.of(dtoPage)));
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
    @Transactional
    public ResponseEntity<ApiResponse<InterviewResponse>> scheduleInterview(@RequestBody ScheduleInterviewRequest req) {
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

        if (app.getStatus() != ApplicationStatus.INTERVIEW && app.getStatus() != ApplicationStatus.OFFER) {
            app.setStatus(ApplicationStatus.INTERVIEW);
            jobApplicationRepository.save(app);
        }

        return ResponseEntity.ok(ApiResponse.success("Interview scheduled successfully", InterviewResponse.fromEntity(saved)));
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
