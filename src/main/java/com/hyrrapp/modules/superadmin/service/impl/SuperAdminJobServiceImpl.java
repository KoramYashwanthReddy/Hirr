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
                .createdAt(j.getCreatedAt())
                .updatedAt(j.getUpdatedAt())
                .build();
    }
}
