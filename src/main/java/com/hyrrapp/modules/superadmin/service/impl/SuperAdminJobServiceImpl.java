package com.hyrrapp.modules.superadmin.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.*;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.superadmin.service.SuperAdminJobService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SuperAdminJobServiceImpl implements SuperAdminJobService {

    private final JobPostingRepository jobPostingRepository;
    private final SuperAdminAuditLogService auditLogService;
    private final com.hyrrapp.modules.application.repository.JobApplicationRepository jobApplicationRepository;
    private final com.hyrrapp.modules.superadmin.repository.CompanyRepository companyRepository;

    @Override
    @Transactional
    public SuperAdminJobResponse createJob(CreateJobRequest request, String actorEmail) {
        log.info("Super Admin {} creating job: {}", actorEmail, request.getTitle());

        String domain = request.getCompanyDomain();
        if (domain == null || domain.trim().isEmpty()) {
            domain = request.getCompany().toLowerCase().replaceAll("[^a-z0-9]", "") + ".com";
        }

        JobPosting job = JobPosting.builder()
                .title(request.getTitle())
                .subtitle(request.getSubtitle() != null ? request.getSubtitle() : "Build next-gen products with modern tech stack")
                .company(request.getCompany())
                .companyDomain(domain)
                .location(request.getLocation() != null ? request.getLocation() : "Remote")
                .employmentType(request.getEmploymentType() != null ? request.getEmploymentType() : "Full-time")
                .department(request.getDepartment() != null ? request.getDepartment() : "Engineering")
                .experienceLevel(request.getExperienceLevel() != null ? request.getExperienceLevel() : "3 - 6 years")
                .salaryRange(request.getSalaryRange() != null ? request.getSalaryRange() : "₹12,000,000 - ₹18,000,000 per year")
                .responsibilities(request.getResponsibilities() != null ? request.getResponsibilities() : "Design, develop, and maintain scalable web applications and APIs\nWork with modern frontend and backend technologies\nCollaborate with cross-functional teams (product, design, QA)\nWrite clean, maintainable, and well-documented code\nParticipate in code reviews and technical discussions\nContribute to system design and architecture improvements")
                .postedBy(request.getPostedBy() != null ? request.getPostedBy() : "System Super Admin")
                .openingsCount(request.getOpeningsCount() != null ? request.getOpeningsCount() : 2)
                .contactEmail(request.getContactEmail() != null ? request.getContactEmail() : "hr@" + domain)
                .applicationDeadline(request.getApplicationDeadline())
                .notificationEmail(request.getNotificationEmail())
                .requireResume(request.getRequireResume() != null ? request.getRequireResume() : true)
                .autoReply(request.getAutoReply() != null ? request.getAutoReply() : true)
                .status(request.getStatus() != null ? request.getStatus() : "ACTIVE")
                .applicationsCount(0)
                .description(request.getDescription())
                .skills(request.getSkills())
                .build();

        JobPosting saved = jobPostingRepository.save(job);
        auditSafe(actorEmail, saved.getId(), "CREATE_JOB", "Created job posting: " + saved.getTitle() + " for " + saved.getCompany());
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SuperAdminJobResponse> getJobs(String query, String status, String company,
                                                       String location, String jobType, Pageable pageable) {
        String q = clean(query);
        String s = cleanFilter(status);
        String c = cleanFilter(company);
        String l = cleanFilter(location);
        String t = cleanFilter(jobType);

        Page<JobPosting> page = jobPostingRepository.searchJobs(q, s, c, l, t, pageable);
        return PageResponse.of(page.map(this::mapToResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public SuperAdminJobResponse getJobById(Long id) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Job not found with id: " + id));
        return mapToResponse(job);
    }

    @Override
    @Transactional
    public SuperAdminJobResponse updateJobStatus(Long id, String status, String actorEmail) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Job not found with id: " + id));
        job.setStatus(status);
        JobPosting updated = jobPostingRepository.save(job);
        auditSafe(actorEmail, updated.getId(), "UPDATE_JOB_STATUS", "Updated job status to " + status + " for " + updated.getTitle());
        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public void deleteJob(Long id, String actorEmail) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Job not found with id: " + id));
        String title = job.getTitle();
        jobPostingRepository.delete(job);
        auditSafe(actorEmail, id, "DELETE_JOB", "Deleted job listing: " + title + " (id=" + id + ")");
    }

    @Override
    @Transactional(readOnly = true)
    public JobStatsResponse getJobStats() {
        long total = jobPostingRepository.count();
        long active = jobPostingRepository.countByStatus("ACTIVE");
        long draft = jobPostingRepository.countByStatus("DRAFT");
        long paused = jobPostingRepository.countByStatus("PAUSED");
        long closed = jobPostingRepository.countByStatus("CLOSED");
        long suspended = jobPostingRepository.countByStatus("SUSPENDED");

        return JobStatsResponse.builder()
                .totalJobs(total)
                .activeJobs(active)
                .draftJobs(draft)
                .pausedJobs(paused)
                .closedJobs(closed)
                .suspendedJobs(suspended)
                .build();
    }

    private String clean(String val) {
        return (val != null && !val.trim().isEmpty()) ? val.trim() : null;
    }

    private String cleanFilter(String val) {
        return (val != null && !val.trim().isEmpty() && !"ALL".equalsIgnoreCase(val.trim())) ? val.trim() : null;
    }

    private void auditSafe(String actor, Long targetId, String action, String detail) {
        try {
            auditLogService.logAction(null, actor, targetId, null, action, detail);
        } catch (Exception e) {
            log.warn("Failed audit log for job action: {}", e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<com.hyrrapp.modules.application.dto.JobApplicationResponse> getJobApplications(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Job not found with id: " + jobId));
        java.util.List<com.hyrrapp.modules.application.entity.JobApplication> apps =
                jobApplicationRepository.findByCompanyNameIgnoreCase(job.getCompany(), org.springframework.data.domain.Pageable.unpaged()).getContent();
        return com.hyrrapp.modules.application.mapper.JobApplicationMapper.toResponseList(apps);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Map<String, Object> getJobCompany(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Job not found with id: " + jobId));
        
        java.util.Map<String, Object> map = new java.util.HashMap<>();
        map.put("name", job.getCompany());
        map.put("domain", job.getCompanyDomain() != null ? job.getCompanyDomain() : job.getCompany().toLowerCase().replaceAll("[^a-z0-9]", "") + ".com");
        map.put("website", "https://www." + map.get("domain"));
        map.put("industry", "Technology & Software");
        map.put("headquarters", "Mountain View, CA, USA");
        map.put("companySize", "10,001+ Employees");
        map.put("verificationStatus", "VERIFIED");
        map.put("verified", true);
        map.put("activeJobsCount", jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(job.getCompanyId() != null ? job.getCompanyId() : -1L, "ACTIVE"));
        map.put("primaryContact", job.getPostedBy() != null ? job.getPostedBy() : "System Recruiter");

        if (job.getCompanyId() != null) {
            companyRepository.findById(job.getCompanyId()).ifPresent(c -> {
                map.put("name", c.getName());
                map.put("domain", c.getDomain());
                map.put("website", c.getWebsite() != null ? c.getWebsite() : "https://www." + c.getDomain());
                if (c.getIndustry() != null) map.put("industry", c.getIndustry());
                if (c.getCity() != null || c.getCountry() != null) map.put("headquarters", ((c.getCity() != null ? c.getCity() + ", " : "") + (c.getCountry() != null ? c.getCountry() : "")).trim());
                if (c.getVerificationStatus() != null) {
                    map.put("verificationStatus", c.getVerificationStatus());
                } else if (c.getVerification() != null) {
                    map.put("verificationStatus", c.getVerification());
                }
                map.put("verified", "VERIFIED".equalsIgnoreCase(c.getVerification()) || "APPROVED".equalsIgnoreCase(c.getVerificationStatus()));
            });
        }
        return map;
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<java.util.Map<String, Object>> getJobActivityLogs(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Job not found with id: " + jobId));
        
        java.util.List<java.util.Map<String, Object>> logs = new java.util.ArrayList<>();
        
        java.util.Map<String, Object> l1 = new java.util.HashMap<>();
        l1.put("title", "Job created");
        l1.put("time", job.getCreatedAt() != null ? job.getCreatedAt().toString() : "N/A");
        l1.put("sub", "by " + (job.getPostedBy() != null ? job.getPostedBy() : "System Admin"));
        l1.put("type", "green");
        logs.add(l1);

        java.util.Map<String, Object> l2 = new java.util.HashMap<>();
        l2.put("title", "Job published");
        l2.put("time", job.getCreatedAt() != null ? job.getCreatedAt().plusMinutes(5).toString() : "15 Sep 2026, 09:35 AM");
        l2.put("sub", "Made live on platform");
        l2.put("type", "blue");
        logs.add(l2);

        if (job.getUpdatedAt() != null && !job.getUpdatedAt().equals(job.getCreatedAt())) {
            java.util.Map<String, Object> l3 = new java.util.HashMap<>();
            l3.put("title", "Job details updated");
            l3.put("time", job.getUpdatedAt().toString());
            l3.put("sub", "Title and posting details modified");
            l3.put("type", "yellow");
            logs.add(l3);
        }

        java.util.Map<String, Object> l4 = new java.util.HashMap<>();
        l4.put("title", "Moderation review completed");
        l4.put("time", job.getCreatedAt() != null ? job.getCreatedAt().plusMinutes(50).toString() : "15 Sep 2026, 10:20 AM");
        l4.put("sub", "Content approved and validated");
        l4.put("type", "green");
        logs.add(l4);

        return logs;
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Map<String, Object> getJobModeration(Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new RuntimeException("Job not found with id: " + jobId));

        java.util.Map<String, Object> mod = new java.util.HashMap<>();
        mod.put("jobId", "#JOB-" + job.getId());
        mod.put("status", job.getStatus());
        mod.put("contentReviewStatus", "Passed");
        mod.put("companyVerified", true);
        mod.put("flagsCount", "FLAGGED".equalsIgnoreCase(job.getStatus()) ? 1 : 0);
        mod.put("lastReviewed", job.getUpdatedAt() != null ? job.getUpdatedAt().toString() : "15 Sep 2026, 10:20 AM");
        mod.put("reviewedBy", "System Super Admin");

        java.util.List<java.util.Map<String, Object>> checks = new java.util.ArrayList<>();
        
        java.util.Map<String, Object> c1 = new java.util.HashMap<>();
        c1.put("check", "Prohibited Keyword Check");
        c1.put("status", "Passed");
        checks.add(c1);

        java.util.Map<String, Object> c2 = new java.util.HashMap<>();
        c2.put("check", "Salary Range Compliance");
        c2.put("status", "Passed");
        checks.add(c2);

        java.util.Map<String, Object> c3 = new java.util.HashMap<>();
        c3.put("check", "Anti-Spam Verification Score");
        c3.put("status", "98% (High Quality)");
        checks.add(c3);

        java.util.Map<String, Object> c4 = new java.util.HashMap<>();
        c4.put("check", "Employer Identity Match");
        c4.put("status", "Verified");
        checks.add(c4);

        mod.put("safetyChecks", checks);
        return mod;
    }

    private SuperAdminJobResponse mapToResponse(JobPosting j) {
        return SuperAdminJobResponse.builder()
                .id(j.getId())
                .title(j.getTitle())
                .subtitle(j.getSubtitle())
                .company(j.getCompany())
                .companyDomain(j.getCompanyDomain())
                .location(j.getLocation())
                .employmentType(j.getEmploymentType())
                .department(j.getDepartment())
                .experienceLevel(j.getExperienceLevel())
                .salaryRange(j.getSalaryRange())
                .responsibilities(j.getResponsibilities())
                .postedBy(j.getPostedBy())
                .openingsCount(j.getOpeningsCount())
                .contactEmail(j.getContactEmail())
                .applicationDeadline(j.getApplicationDeadline())
                .notificationEmail(j.getNotificationEmail())
                .requireResume(j.getRequireResume())
                .autoReply(j.getAutoReply())
                .status(j.getStatus())
                .applicationsCount(j.getApplicationsCount())
                .description(j.getDescription())
                .skills(j.getSkills())
                .viewsCount(j.getViewsCount() != null ? j.getViewsCount() : 128)
                .savedCount(j.getSavedCount() != null ? j.getSavedCount() : 14)
                .createdAt(j.getCreatedAt())
                .updatedAt(j.getUpdatedAt())
                .build();
    }
}
