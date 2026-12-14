package com.hyrrapp.jobs.service;

import com.hyrrapp.jobs.dto.*;
import com.hyrrapp.jobs.exception.*;
import com.hyrrapp.jobs.model.JobAuditEvent;
import com.hyrrapp.jobs.model.JobPosting;
import com.hyrrapp.jobs.model.JobPostingStatus;
import com.hyrrapp.jobs.repository.JobAuditEventRepository;
import com.hyrrapp.jobs.repository.JobPostingRepository;
import com.hyrrapp.jobs.security.JobsPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import com.hyrrapp.common.search.outbox.SearchOutboxAction;
import com.hyrrapp.jobs.outbox.JobSearchOutboxService;
import java.util.Set;

@Slf4j
@Service
public class JobServiceImpl implements JobService {

    private final JobPostingRepository jobRepository;
    private final JobAuditEventRepository auditEventRepository;
    private final JobEntitlementQuotaService quotaService;
    private final com.hyrrapp.jobs.form.store.FormJsonStore jobFormRepository;
    private final JobSearchOutboxService searchOutboxService;

    @org.springframework.beans.factory.annotation.Autowired
    public JobServiceImpl(
            JobPostingRepository jobRepository,
            JobAuditEventRepository auditEventRepository,
            JobEntitlementQuotaService quotaService,
            com.hyrrapp.jobs.form.store.FormJsonStore jobFormRepository,
            @org.springframework.beans.factory.annotation.Autowired(required = false) JobSearchOutboxService searchOutboxService
    ) {
        this.jobRepository = jobRepository;
        this.auditEventRepository = auditEventRepository;
        this.quotaService = quotaService;
        this.jobFormRepository = jobFormRepository;
        this.searchOutboxService = searchOutboxService;
    }

    public JobServiceImpl(JobPostingRepository jobRepository, JobAuditEventRepository auditEventRepository) {
        this(jobRepository, auditEventRepository, new JobEntitlementQuotaService(), null, null);
    }

    @Override
    @Transactional
    public JobDto createJob(Long companyId, CreateJobRequest request, JobsPrincipal principal) {
        validateTenantAccess(companyId, principal);

        if (request.getTitle() == null || request.getTitle().isBlank()) {
            throw new JobValidationException("Job title cannot be blank");
        }
        if (request.getDescription() == null || request.getDescription().isBlank()) {
            throw new JobValidationException("Job description cannot be blank");
        }

        Long recruiterId = principal != null && principal.getUserId() != null ? principal.getUserId() : 1L;

        JobPostingStatus initialStatus = JobPostingStatus.DRAFT;
        boolean isPublic = false;
        Instant publishedAt = null;

        if (Boolean.TRUE.equals(request.getPublishImmediately())) {
            long activeCount = getActiveJobCount(companyId);
            if (quotaService != null) {
                quotaService.enforceJobPostingQuota(companyId, (int) activeCount);
            }
            initialStatus = JobPostingStatus.PUBLISHED;
            isPublic = true;
            publishedAt = Instant.now();
        }

        if (request.getDynamicFormId() != null && jobFormRepository != null) {
            com.hyrrapp.jobs.form.document.JobForm form = jobFormRepository.findById(request.getDynamicFormId())
                    .orElseThrow(() -> new com.hyrrapp.common.exception.BadRequestException("Assigned dynamic job form not found with id: " + request.getDynamicFormId()));
            if (form.getCompanyId() != null && !form.getCompanyId().equals(companyId)) {
                throw new com.hyrrapp.common.exception.BadRequestException("Assigned form " + request.getDynamicFormId() + " does not belong to company " + companyId);
            }
            if (initialStatus == JobPostingStatus.PUBLISHED && form.getPublishedVersion() == null) {
                throw new com.hyrrapp.common.exception.BadRequestException("Assigned dynamic form " + form.getName() + " does not have a published version");
            }
        }

        JobPosting job = JobPosting.builder()
                .companyId(companyId)
                .workspaceId(request.getWorkspaceId())
                .recruiterId(recruiterId)
                .title(request.getTitle().trim())
                .description(request.getDescription().trim())
                .department(request.getDepartment())
                .location(request.getLocation())
                .employmentType(request.getEmploymentType())
                .workplaceType(request.getWorkplaceType())
                .experienceLevel(request.getExperienceLevel())
                .minSalary(request.getMinSalary())
                .maxSalary(request.getMaxSalary())
                .currency(request.getCurrency())
                .skillsRequired(request.getSkillsRequired())
                .status(initialStatus)
                .isPublic(isPublic)
                .applicationCount(0)
                .viewsCount(0)
                .dynamicFormId(request.getDynamicFormId())
                .formVersion(request.getFormVersion())
                .applicationDeadline(request.getApplicationDeadline())
                .publishedAt(publishedAt)
                .build();

        JobPosting saved = jobRepository.save(job);

        recordAudit(saved.getId(), companyId, recruiterId,
                principal != null ? principal.getRole() : "RECRUITER",
                "CREATED", null, initialStatus.name(), "Job created");

        if (searchOutboxService != null) {
            searchOutboxService.recordJobEvent(saved, SearchOutboxAction.CREATED, principal);
        }

        log.info("Created job posting {} for company {} with status {}", saved.getId(), companyId, saved.getStatus());
        return JobDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public JobDto getPublicJobById(Long jobId) {
        JobPosting job = jobRepository.findById(jobId)
                .orElseThrow(() -> new JobNotFoundException(jobId));

        if (!job.getStatus().isPubliclyDiscoverable() || !Boolean.TRUE.equals(job.getIsPublic())) {
            throw new JobNotFoundException("Job posting " + jobId + " is not available for public view");
        }

        job.setViewsCount(job.getViewsCount() + 1);
        jobRepository.save(job);
        return JobDto.fromEntity(job);
    }

    @Override
    @Transactional(readOnly = true)
    public JobDto getCompanyJob(Long companyId, Long jobId, JobsPrincipal principal) {
        validateTenantAccess(companyId, principal);
        JobPosting job = jobRepository.findByIdAndCompanyId(jobId, companyId)
                .orElseThrow(() -> new JobNotFoundException("Job " + jobId + " not found for company " + companyId));
        return JobDto.fromEntity(job);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JobDto> listCompanyJobs(Long companyId, JobPostingStatus status, Pageable pageable, JobsPrincipal principal) {
        validateTenantAccess(companyId, principal);
        Page<JobPosting> page;
        if (status != null) {
            page = jobRepository.findByCompanyIdAndStatus(companyId, status, pageable);
        } else {
            page = jobRepository.findByCompanyId(companyId, pageable);
        }
        return page.map(JobDto::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JobDto> searchPublicJobs(String keyword, String location, String department, Pageable pageable) {
        Set<JobPostingStatus> publicStatuses = JobPostingStatus.getPublicStatuses();
        return jobRepository.searchPublicJobs(publicStatuses, keyword, location, department, pageable)
                .map(JobDto::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public JobCursorPageDto publicJobCards(Instant cursorCreatedAt, Long cursorId, int size) {
        return cardPage(jobRepository.findPublicCardsAfter(
                JobPostingStatus.getPublicStatuses(), cursorCreatedAt, cursorId,
                PageRequest.of(0, size + 1)), size);
    }

    @Override
    @Transactional(readOnly = true)
    public JobCursorPageDto companyJobCards(Long companyId, JobPostingStatus status,
                                            Instant cursorCreatedAt, Long cursorId, int size,
                                            JobsPrincipal principal) {
        validateTenantAccess(companyId, principal);
        return cardPage(jobRepository.findCompanyCardsAfter(
                companyId, status, cursorCreatedAt, cursorId,
                PageRequest.of(0, size + 1)), size);
    }

    private JobCursorPageDto cardPage(List<JobPostingCardDto> rows, int size) {
        boolean hasMore = rows.size() > size;
        List<JobPostingCardDto> items = List.copyOf(rows.subList(0, Math.min(size, rows.size())));
        JobPostingCardDto last = items.isEmpty() ? null : items.getLast();
        return new JobCursorPageDto(items,
                hasMore ? last.createdAt() : null,
                hasMore ? last.id() : null,
                hasMore);
    }

    @Override
    @Transactional
    public JobDto updateJob(Long companyId, Long jobId, UpdateJobRequest request, JobsPrincipal principal) {
        validateTenantAccess(companyId, principal);
        JobPosting job = jobRepository.findByIdAndCompanyId(jobId, companyId)
                .orElseThrow(() -> new JobNotFoundException("Job " + jobId + " not found for company " + companyId));

        validateOptimisticLock(job, request.getExpectedVersion());

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            job.setTitle(request.getTitle().trim());
        }
        if (request.getDescription() != null && !request.getDescription().isBlank()) {
            job.setDescription(request.getDescription().trim());
        }
        if (request.getDepartment() != null) job.setDepartment(request.getDepartment());
        if (request.getLocation() != null) job.setLocation(request.getLocation());
        if (request.getEmploymentType() != null) job.setEmploymentType(request.getEmploymentType());
        if (request.getWorkplaceType() != null) job.setWorkplaceType(request.getWorkplaceType());
        if (request.getExperienceLevel() != null) job.setExperienceLevel(request.getExperienceLevel());
        if (request.getMinSalary() != null) job.setMinSalary(request.getMinSalary());
        if (request.getMaxSalary() != null) job.setMaxSalary(request.getMaxSalary());
        if (request.getCurrency() != null) job.setCurrency(request.getCurrency());
        if (request.getSkillsRequired() != null) job.setSkillsRequired(request.getSkillsRequired());
        if (request.getDynamicFormId() != null) job.setDynamicFormId(request.getDynamicFormId());
        if (request.getFormVersion() != null) job.setFormVersion(request.getFormVersion());
        if (request.getApplicationDeadline() != null) job.setApplicationDeadline(request.getApplicationDeadline());

        JobPosting saved = jobRepository.save(job);

        Long actorId = principal != null && principal.getUserId() != null ? principal.getUserId() : 1L;
        recordAudit(saved.getId(), companyId, actorId,
                principal != null ? principal.getRole() : "RECRUITER",
                "UPDATED", saved.getStatus().name(), saved.getStatus().name(), "Job details updated");

        if (searchOutboxService != null) {
            searchOutboxService.recordJobEvent(saved, SearchOutboxAction.UPDATED, principal);
        }

        log.info("Updated job posting {} for company {}", saved.getId(), companyId);
        return JobDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public JobDto transitionJobStatus(Long companyId, Long jobId, JobStatusTransitionRequest request, JobsPrincipal principal) {
        validateTenantAccess(companyId, principal);
        JobPosting job = jobRepository.findByIdAndCompanyId(jobId, companyId)
                .orElseThrow(() -> new JobNotFoundException("Job " + jobId + " not found for company " + companyId));

        validateOptimisticLock(job, request.getExpectedVersion());

        JobPostingStatus currentStatus = job.getStatus();
        JobPostingStatus targetStatus = request.getTargetStatus();

        if (currentStatus == targetStatus) {
            return JobDto.fromEntity(job);
        }

        if (!currentStatus.canTransitionTo(targetStatus)) {
            throw new InvalidJobLifecycleException(String.format(
                    "Invalid lifecycle transition from %s to %s for job %d",
                    currentStatus, targetStatus, jobId
            ));
        }

        if (targetStatus == JobPostingStatus.PUBLISHED || targetStatus == JobPostingStatus.ACTIVE) {
            long activeCount = getActiveJobCount(companyId);
            if (quotaService != null) {
                quotaService.enforceJobPostingQuota(companyId, (int) activeCount);
            }

            if (job.getDynamicFormId() != null && jobFormRepository != null) {
                com.hyrrapp.jobs.form.document.JobForm form = jobFormRepository.findById(job.getDynamicFormId())
                        .orElseThrow(() -> new com.hyrrapp.common.exception.BadRequestException("Assigned dynamic job form not found with id: " + job.getDynamicFormId()));
                if (form.getCompanyId() != null && !form.getCompanyId().equals(companyId)) {
                    throw new com.hyrrapp.common.exception.BadRequestException("Assigned form " + job.getDynamicFormId() + " does not belong to company " + companyId);
                }
                if (form.getPublishedVersion() == null) {
                    throw new com.hyrrapp.common.exception.BadRequestException("Assigned dynamic form " + form.getName() + " does not have a published version");
                }
                job.setFormVersion(form.getPublishedVersion());
            }
        }

        applyTransitionSideEffects(job, targetStatus);
        job.setStatus(targetStatus);

        JobPosting saved = jobRepository.save(job);

        Long actorId = principal != null && principal.getUserId() != null ? principal.getUserId() : 1L;
        recordAudit(saved.getId(), companyId, actorId,
                principal != null ? principal.getRole() : "RECRUITER",
                "STATUS_CHANGED", currentStatus.name(), targetStatus.name(), request.getReason());

        if (searchOutboxService != null) {
            SearchOutboxAction action = (targetStatus == JobPostingStatus.ARCHIVED)
                    ? SearchOutboxAction.DELETED
                    : SearchOutboxAction.STATUS_CHANGED;
            searchOutboxService.recordJobEvent(saved, action, principal);
        }

        log.info("Transitioned job {} from {} to {}", saved.getId(), currentStatus, targetStatus);
        return JobDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public JobDto publishJob(Long companyId, Long jobId, Long expectedVersion, JobsPrincipal principal) {
        return transitionJobStatus(companyId, jobId,
                JobStatusTransitionRequest.builder()
                        .targetStatus(JobPostingStatus.PUBLISHED)
                        .reason("Published by recruiter")
                        .expectedVersion(expectedVersion)
                        .build(),
                principal);
    }

    @Override
    @Transactional
    public JobDto pauseJob(Long companyId, Long jobId, Long expectedVersion, JobsPrincipal principal) {
        return transitionJobStatus(companyId, jobId,
                JobStatusTransitionRequest.builder()
                        .targetStatus(JobPostingStatus.PAUSED)
                        .reason("Paused by recruiter")
                        .expectedVersion(expectedVersion)
                        .build(),
                principal);
    }

    @Override
    @Transactional
    public JobDto closeJob(Long companyId, Long jobId, Long expectedVersion, JobsPrincipal principal) {
        return transitionJobStatus(companyId, jobId,
                JobStatusTransitionRequest.builder()
                        .targetStatus(JobPostingStatus.CLOSED)
                        .reason("Closed by recruiter")
                        .expectedVersion(expectedVersion)
                        .build(),
                principal);
    }

    @Override
    @Transactional
    public JobDto archiveJob(Long companyId, Long jobId, Long expectedVersion, JobsPrincipal principal) {
        return transitionJobStatus(companyId, jobId,
                JobStatusTransitionRequest.builder()
                        .targetStatus(JobPostingStatus.ARCHIVED)
                        .reason("Archived by recruiter")
                        .expectedVersion(expectedVersion)
                        .build(),
                principal);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobAuditEvent> getJobAuditHistory(Long companyId, Long jobId, JobsPrincipal principal) {
        validateTenantAccess(companyId, principal);
        // Ensure job belongs to company
        jobRepository.findByIdAndCompanyId(jobId, companyId)
                .orElseThrow(() -> new JobNotFoundException("Job " + jobId + " not found for company " + companyId));
        return auditEventRepository.findByJobIdOrderByTimestampDesc(jobId);
    }

    @Override
    @Transactional(readOnly = true)
    public JobStatsDto getCompanyJobStats(Long companyId, JobsPrincipal principal) {
        validateTenantAccess(companyId, principal);
        List<JobPosting> jobs = jobRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);

        long total = jobs.size();
        long active = jobs.stream().filter(j -> j.getStatus() == JobPostingStatus.ACTIVE || j.getStatus() == JobPostingStatus.PUBLISHED).count();
        long draft = jobs.stream().filter(j -> j.getStatus() == JobPostingStatus.DRAFT).count();
        long closed = jobs.stream().filter(j -> j.getStatus() == JobPostingStatus.CLOSED).count();
        long archived = jobs.stream().filter(j -> j.getStatus() == JobPostingStatus.ARCHIVED).count();

        return JobStatsDto.builder()
                .companyId(companyId)
                .totalJobs(total)
                .activeJobs(active)
                .draftJobs(draft)
                .closedJobs(closed)
                .archivedJobs(archived)
                .build();
    }

    // --- S2S Internal Contracts ---

    @Override
    @Transactional(readOnly = true)
    public JobEligibilityResponse checkJobEligibility(Long jobId) {
        return jobRepository.findById(jobId)
                .map(job -> {
                    boolean statusAccepts = job.getStatus().canAcceptApplications();
                    boolean deadlinePassed = job.getApplicationDeadline() != null &&
                            job.getApplicationDeadline().isBefore(Instant.now());

                    boolean eligible = statusAccepts && !deadlinePassed;
                    String reason = null;
                    if (!statusAccepts) {
                        reason = "Job posting is in state " + job.getStatus() + " and does not accept submissions";
                    } else if (deadlinePassed) {
                        reason = "Job application deadline has passed";
                    }

                    return JobEligibilityResponse.builder()
                            .jobId(job.getId())
                            .companyId(job.getCompanyId())
                            .status(job.getStatus())
                            .eligibleForApplication(eligible)
                            .deadlinePassed(deadlinePassed)
                            .applicationDeadline(job.getApplicationDeadline())
                            .rejectionReason(reason)
                            .build();
                })
                .orElse(JobEligibilityResponse.builder()
                        .jobId(jobId)
                        .eligibleForApplication(false)
                        .rejectionReason("Job not found")
                        .build());
    }

    @Override
    @Transactional
    public void incrementApplicationCount(Long jobId) {
        JobPosting job = jobRepository.findById(jobId)
                .orElseThrow(() -> new JobNotFoundException(jobId));
        job.setApplicationCount(job.getApplicationCount() + 1);
        jobRepository.save(job);
        log.info("Incremented application count for job {} to {}", jobId, job.getApplicationCount());
    }

    @Override
    @Transactional(readOnly = true)
    public long getActiveJobCount(Long companyId) {
        return jobRepository.countByCompanyIdAndStatusIn(companyId, Set.of(JobPostingStatus.PUBLISHED, JobPostingStatus.ACTIVE));
    }

    @Override
    @Transactional(readOnly = true)
    public JobDto getJobInternal(Long jobId) {
        JobPosting job = jobRepository.findById(jobId)
                .orElseThrow(() -> new JobNotFoundException(jobId));
        return JobDto.fromEntity(job);
    }

    // --- Helper Methods ---

    private void validateTenantAccess(Long companyId, JobsPrincipal principal) {
        if (principal == null) {
            return; // Allowed for internal filters or unauthenticated checks where applicable
        }
        String role = principal.getRole();
        if ("SUPER_ADMIN".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role)) {
            return; // Platform admins can access cross-company resources
        }
        if (principal.getCompanyId() != null && !principal.getCompanyId().equals(companyId)) {
            throw new TenantAccessDeniedException(String.format(
                    "Tenant isolation breach: Authenticated company %d cannot access company %d resources",
                    principal.getCompanyId(), companyId
            ));
        }
    }

    private void validateOptimisticLock(JobPosting job, Long expectedVersion) {
        if (expectedVersion != null && !expectedVersion.equals(job.getVersion())) {
            throw new JobConcurrencyConflictException(job.getId(), job.getVersion(), expectedVersion);
        }
    }

    private void applyTransitionSideEffects(JobPosting job, JobPostingStatus targetStatus) {
        switch (targetStatus) {
            case PUBLISHED, ACTIVE -> {
                if (job.getPublishedAt() == null) {
                    job.setPublishedAt(Instant.now());
                }
                job.setIsPublic(true);
            }
            case PAUSED -> job.setIsPublic(false);
            case CLOSED -> {
                job.setIsPublic(false);
                if (job.getClosedAt() == null) {
                    job.setClosedAt(Instant.now());
                }
            }
            case ARCHIVED -> {
                job.setIsPublic(false);
                if (job.getArchivedAt() == null) {
                    job.setArchivedAt(Instant.now());
                }
            }
            default -> {}
        }
    }

    private void recordAudit(Long jobId, Long companyId, Long actorId, String actorRole,
                            String action, String fromStatus, String toStatus, String reason) {
        JobAuditEvent event = JobAuditEvent.builder()
                .jobId(jobId)
                .companyId(companyId)
                .actorId(actorId)
                .actorRole(actorRole != null ? actorRole : "SYSTEM")
                .action(action)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .reason(reason)
                .build();
        auditEventRepository.save(event);
    }
}
