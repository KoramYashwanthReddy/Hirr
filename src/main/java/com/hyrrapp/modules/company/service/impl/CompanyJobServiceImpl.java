package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.company.dto.CompanyJobDto;
import com.hyrrapp.modules.company.dto.CompanyJobStatsDto;
import com.hyrrapp.modules.company.service.CompanyJobService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class CompanyJobServiceImpl implements CompanyJobService {

    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;
    private final com.hyrrapp.modules.application.repository.JobApplicationRepository jobApplicationRepository;
    private final com.hyrrapp.modules.company.service.CompanyAccessPolicyService companyAccessPolicyService;
    private final com.hyrrapp.modules.billing.service.EntitlementService entitlementService;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.automation.service.TransactionalOutboxService> outboxServiceProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.config.redis.CacheInvalidationService> cacheInvalidationServiceProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.form.repository.JobFormRepository> jobFormRepositoryProvider;
    private final java.util.concurrent.ConcurrentHashMap<Long, Object> companyJobLocks = new java.util.concurrent.ConcurrentHashMap<>();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.jobs.service.JobManagementService jobManagementService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.auth.repository.UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.jobs.service.JobEntitlementService jobEntitlementService;

    public void setJobManagementService(com.hyrrapp.modules.jobs.service.JobManagementService jobManagementService) {
        this.jobManagementService = jobManagementService;
    }

    public void setCompanyMemberRepository(com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository) {
        this.companyMemberRepository = companyMemberRepository;
    }

    public void setUserRepository(com.hyrrapp.modules.auth.repository.UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void setJobEntitlementService(com.hyrrapp.modules.jobs.service.JobEntitlementService jobEntitlementService) {
        this.jobEntitlementService = jobEntitlementService;
    }

    @org.springframework.beans.factory.annotation.Autowired
    public CompanyJobServiceImpl(
            JobPostingRepository jobPostingRepository,
            CompanyRepository companyRepository,
            com.hyrrapp.modules.application.repository.JobApplicationRepository jobApplicationRepository,
            com.hyrrapp.modules.company.service.CompanyAccessPolicyService companyAccessPolicyService,
            com.hyrrapp.modules.billing.service.EntitlementService entitlementService,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.automation.service.TransactionalOutboxService> outboxServiceProvider,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.config.redis.CacheInvalidationService> cacheInvalidationServiceProvider,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.form.repository.JobFormRepository> jobFormRepositoryProvider
    ) {
        this.jobPostingRepository = jobPostingRepository;
        this.companyRepository = companyRepository;
        this.jobApplicationRepository = jobApplicationRepository;
        this.companyAccessPolicyService = companyAccessPolicyService;
        this.entitlementService = entitlementService;
        this.outboxServiceProvider = outboxServiceProvider;
        this.cacheInvalidationServiceProvider = cacheInvalidationServiceProvider;
        this.jobFormRepositoryProvider = jobFormRepositoryProvider;
    }

    public CompanyJobServiceImpl(
            JobPostingRepository jobPostingRepository,
            CompanyRepository companyRepository,
            com.hyrrapp.modules.application.repository.JobApplicationRepository jobApplicationRepository,
            com.hyrrapp.modules.company.service.CompanyAccessPolicyService companyAccessPolicyService,
            com.hyrrapp.modules.billing.service.EntitlementService entitlementService,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.automation.service.TransactionalOutboxService> outboxServiceProvider,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.config.redis.CacheInvalidationService> cacheInvalidationServiceProvider
    ) {
        this(jobPostingRepository, companyRepository, jobApplicationRepository, companyAccessPolicyService, entitlementService, outboxServiceProvider, cacheInvalidationServiceProvider, null);
    }

    private void recordJobOutboxEvent(String eventType, JobPosting job, Long companyId, String actor) {
        com.hyrrapp.modules.automation.service.TransactionalOutboxService outboxService = outboxServiceProvider.getIfAvailable();
        if (outboxService != null && job != null) {
            Map<String, Object> payload = new HashMap<>();
            payload.put("jobId", job.getId());
            payload.put("companyId", companyId);
            payload.put("title", job.getTitle());
            payload.put("status", job.getStatus());
            payload.put("actor", actor);

            com.hyrrapp.common.event.EventEnvelope envelope = com.hyrrapp.common.event.EventEnvelope.builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType(eventType)
                    .aggregateType("JOB_POSTING")
                    .aggregateId(String.valueOf(job.getId()))
                    .tenantId(companyId)
                    .correlationId(UUID.randomUUID().toString())
                    .payload(payload)
                    .occurredAt(java.time.Instant.now())
                    .build();

            outboxService.recordEnvelope(envelope);
            log.info("Recorded Outbox event: type={}, jobId={}, companyId={}", eventType, job.getId(), companyId);
        }
    }

    private void invalidateJobCache(Long companyId, Long jobId) {
        com.hyrrapp.config.redis.CacheInvalidationService cacheService = cacheInvalidationServiceProvider.getIfAvailable();
        if (cacheService != null && companyId != null) {
            cacheService.invalidateJobCache(companyId, jobId);
        }
    }

    @Override
    @Transactional
    public PageResponse<CompanyJobDto> getCompanyJobs(Long companyId, String search, String status, String department, String location, String sort, Pageable pageable) {
        companyAccessPolicyService.enforceCompanyMembership(companyId, com.hyrrapp.modules.company.entity.CompanyRole.values());
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, "VIEW_JOBS");

        String normStatus = (status == null || status.trim().isEmpty() || "all".equalsIgnoreCase(status)) ? "ALL" : status.toUpperCase();
        String normDept = (department == null || department.trim().isEmpty() || "all departments".equalsIgnoreCase(department)) ? "ALL" : department;
        String normLoc = (location == null || location.trim().isEmpty() || "all locations".equalsIgnoreCase(location)) ? "ALL" : location;
        String normSearch = (search == null || search.trim().isEmpty()) ? null : search.trim();

        // Handle custom sorting if requested
        Sort sortOrder = Sort.by(Sort.Direction.DESC, "createdAt");
        if ("recent".equalsIgnoreCase(sort)) {
            sortOrder = Sort.by(Sort.Direction.DESC, "createdAt");
        } else if ("title_asc".equalsIgnoreCase(sort)) {
            sortOrder = Sort.by(Sort.Direction.ASC, "title");
        } else if ("applications_desc".equalsIgnoreCase(sort)) {
            sortOrder = Sort.by(Sort.Direction.DESC, "applicationsCount");
        } else if ("status".equalsIgnoreCase(sort)) {
            sortOrder = Sort.by(Sort.Direction.ASC, "status");
        }

        Pageable sortedPageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sortOrder);

        Page<JobPosting> page = jobPostingRepository.searchCompanyJobs(companyId, normSearch, normStatus, normDept, normLoc, sortedPageable);
        List<CompanyJobDto> dtos = page.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());

        return PageResponse.of(new PageImpl<>(dtos, sortedPageable, page.getTotalElements()));
    }

    @Override
    @Transactional
    public CompanyJobStatsDto getCompanyJobStats(Long companyId) {
        companyAccessPolicyService.enforceCompanyMembership(companyId, com.hyrrapp.modules.company.entity.CompanyRole.values());
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, "VIEW_JOB_ANALYTICS");

        List<JobPosting> all = jobPostingRepository.findByCompanyId(companyId);
        int total = all.size();
        int active = (int) all.stream().filter(j -> j.getStatus() != null && "ACTIVE".equalsIgnoreCase(j.getStatus())).count();
        int paused = (int) all.stream().filter(j -> j.getStatus() != null && "PAUSED".equalsIgnoreCase(j.getStatus())).count();
        int closed = (int) all.stream().filter(j -> j.getStatus() != null && ("CLOSED".equalsIgnoreCase(j.getStatus()) || "ARCHIVED".equalsIgnoreCase(j.getStatus()))).count();
        int draft = (int) all.stream().filter(j -> j.getStatus() != null && "DRAFT".equalsIgnoreCase(j.getStatus())).count();
        int pendingApproval = (int) all.stream().filter(j -> (j.getStatus() != null && "PENDING_APPROVAL".equalsIgnoreCase(j.getStatus())) || (j.getApprovalStatus() != null && "PENDING".equalsIgnoreCase(j.getApprovalStatus()))).count();

        LocalDateTime now = LocalDateTime.now();
        int expiringSoon = (int) all.stream().filter(j -> j.getExpiresAt() != null && j.getExpiresAt().isAfter(now) && j.getExpiresAt().isBefore(now.plusDays(7))).count();

        String resolvedPlanName = "Company Enterprise";
        int quotaLimit = entitlementService != null ? entitlementService.getMaxConcurrentActiveJobs(companyId) : 15;
        if (jobEntitlementService != null) {
            com.hyrrapp.modules.jobs.dto.JobPostingEntitlementDto ent = jobEntitlementService.resolvePostingEntitlements(null, companyId, null);
            quotaLimit = ent.getMaxActiveJobs();
            resolvedPlanName = ent.getPlanTier();
        }
        int quotaUsed = active;
        int quotaRemaining = Math.max(0, quotaLimit - quotaUsed);

        String companyName = null;
        Company company = companyRepository.findById(companyId).orElse(null);
        if (company != null) {
            companyName = company.getName();
        }

        long appCount = 0;
        long hiresCount = 0;
        if (companyName != null && !companyName.trim().isEmpty()) {
            appCount = jobApplicationRepository.countByCompanyNameIgnoreCase(companyName);
            hiresCount = jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(companyName, com.hyrrapp.modules.application.entity.ApplicationStatus.OFFER);
        }

        int sumApps = all.stream().mapToInt(j -> j.getApplicationsCount() != null ? j.getApplicationsCount() : 0).sum();
        int totalApps = (int) Math.max(appCount, sumApps);
        int totalHires = (int) hiresCount;
        int activePipeline = Math.max(0, totalApps - totalHires);

        return CompanyJobStatsDto.builder()
                .totalJobs(total)
                .totalJobsChange("0 vs last mo")
                .activeJobs(active)
                .activeJobsChange("0 vs last mo")
                .pausedJobs(paused)
                .pausedJobsChange("0 vs last mo")
                .closedJobs(closed)
                .closedJobsChange("0 vs last mo")
                .draftJobs(draft)
                .pendingApprovalJobs(pendingApproval)
                .expiringSoonJobs(expiringSoon)
                .totalApplicants(totalApps)
                .activePipeline(activePipeline)
                .totalHires(totalHires)
                .quotaUsed(quotaUsed)
                .quotaLimit(quotaLimit)
                .quotaRemaining(quotaRemaining)
                .planName(resolvedPlanName)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyJobDto getJobDetails(Long companyId, Long jobId) {
        companyAccessPolicyService.enforceCompanyMembership(companyId, com.hyrrapp.modules.company.entity.CompanyRole.values());
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, "VIEW_JOB");
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);
        return mapToDto(job);
    }

    @Override
    @Transactional
    public CompanyJobDto createJob(Long companyId, CompanyJobDto dto, String currentUsername) {
        if (jobManagementService != null) {
            com.hyrrapp.modules.jobs.dto.JobCreateRequest req = com.hyrrapp.modules.jobs.dto.JobCreateRequest.builder()
                    .companyId(companyId)
                    .title(dto.getTitle())
                    .department(dto.getDepartment())
                    .location(dto.getLocation())
                    .employmentType(dto.getEmploymentType())
                    .experienceLevel(dto.getExperienceLevel())
                    .openingsCount(dto.getOpeningsCount())
                    .status(dto.getStatus())
                    .salaryRange(dto.getSalaryRange())
                    .currency(dto.getCurrency())
                    .salaryMin(dto.getSalaryMin() != null ? java.math.BigDecimal.valueOf(dto.getSalaryMin()) : null)
                    .salaryMax(dto.getSalaryMax() != null ? java.math.BigDecimal.valueOf(dto.getSalaryMax()) : null)
                    .displaySalary(dto.getDisplaySalary())
                    .description(dto.getDescription())
                    .responsibilities(dto.getResponsibilities())
                    .skills(dto.getRequirements())
                    .postedBy(dto.getPostedBy() != null ? dto.getPostedBy() : currentUsername)
                    .contactEmail(dto.getContactEmail())
                    .dynamicFormId(dto.getDynamicFormId())
                    .formVersion(dto.getFormVersion())
                    .build();
            com.hyrrapp.modules.jobs.dto.JobResponse resp = jobManagementService.createJob(req, currentUsername, null);
            return getJobDetails(companyId, resp.getId());
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);

        Object lock = companyJobLocks.computeIfAbsent(companyId != null ? companyId : -1L, k -> new Object());
        synchronized (lock) {
            // Enforce total job posting allowance under company plan
            if (entitlementService != null && companyId != null) {
                int totalJobs = (int) jobPostingRepository.countByCompanyId(companyId);
                entitlementService.enforceTotalPostingAllowance(companyId, totalJobs);
            }

            // Enforce active job-posting limit under company plan
            if (dto.getStatus() == null || "ACTIVE".equalsIgnoreCase(dto.getStatus())) {
                long activeCount = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE");
                if (activeCount == 0L) {
                    activeCount = jobPostingRepository.findByCompanyId(companyId).stream()
                            .filter(j -> j.getStatus() != null && "ACTIVE".equalsIgnoreCase(j.getStatus()))
                            .count();
                }
                if (entitlementService != null) {
                    entitlementService.enforceJobPostingQuota(companyId, (int) activeCount);
                }
            }

            String companyName = "HirrApp Technologies Private Limited";
            if (companyId != null) {
                Company c = companyRepository.findById(companyId).orElse(null);
                if (c != null && c.getName() != null && !c.getName().trim().isEmpty()) {
                    companyName = c.getName();
                }
            }

            JobPosting job = JobPosting.builder()
                    .companyId(companyId)
                    .title(dto.getTitle() != null ? dto.getTitle() : "Untitled Job")
                    .company(companyName)
                    .department(dto.getDepartment() != null ? dto.getDepartment() : "Engineering")
                    .location(dto.getLocation() != null ? dto.getLocation() : "Bangalore, KA")
                    .employmentType(dto.getEmploymentType() != null ? dto.getEmploymentType() : "Full-time")
                    .experienceLevel(dto.getExperienceLevel() != null ? dto.getExperienceLevel() : "Mid-level")
                    .openingsCount(dto.getOpeningsCount() != null ? dto.getOpeningsCount() : 1)
                    .status(dto.getStatus() != null ? dto.getStatus().toUpperCase() : "ACTIVE")
                    .salaryRange(dto.getSalaryRange() != null ? dto.getSalaryRange() : "₹ 8,00,000 – 15,00,000 PA")
                    .description(dto.getDescription() != null ? dto.getDescription() : "Key responsibilities and qualifications for this role.")
                    .responsibilities(dto.getResponsibilities() != null ? dto.getResponsibilities() : "Build scalable UI components and APIs.")
                    .skills(dto.getRequirements() != null ? dto.getRequirements() : "Java, Spring Boot, React, TypeScript")
                    .postedBy(dto.getPostedBy() != null ? dto.getPostedBy() : (currentUsername != null ? currentUsername : "Koram Bhopal Reddy"))
                    .applicationsCount(0)
                    .dynamicFormId(dto.getDynamicFormId())
                    .formVersion(dto.getFormVersion())
                    .requireResume(true)
                    .autoReply(true)
                    .build();

            JobPosting saved = jobPostingRepository.save(job);
            recordJobOutboxEvent("job.created", saved, companyId, currentUsername);
            invalidateJobCache(companyId, saved.getId());
            return mapToDto(saved);
        }
    }

    @Override
    @Transactional
    public CompanyJobDto updateJob(Long companyId, Long jobId, CompanyJobDto dto) {
        return updateJob(companyId, jobId, dto, "USER");
    }

    @Override
    @Transactional
    public CompanyJobDto updateJob(Long companyId, Long jobId, CompanyJobDto dto, String currentUsername) {
        if (jobManagementService != null) {
            com.hyrrapp.modules.jobs.dto.JobUpdateRequest req = com.hyrrapp.modules.jobs.dto.JobUpdateRequest.builder()
                    .title(dto.getTitle())
                    .department(dto.getDepartment())
                    .location(dto.getLocation())
                    .employmentType(dto.getEmploymentType())
                    .experienceLevel(dto.getExperienceLevel())
                    .openingsCount(dto.getOpeningsCount())
                    .status(dto.getStatus())
                    .salaryRange(dto.getSalaryRange())
                    .currency(dto.getCurrency())
                    .salaryMin(dto.getSalaryMin() != null ? java.math.BigDecimal.valueOf(dto.getSalaryMin()) : null)
                    .salaryMax(dto.getSalaryMax() != null ? java.math.BigDecimal.valueOf(dto.getSalaryMax()) : null)
                    .displaySalary(dto.getDisplaySalary())
                    .description(dto.getDescription())
                    .responsibilities(dto.getResponsibilities())
                    .skills(dto.getRequirements())
                    .contactEmail(dto.getContactEmail())
                    .dynamicFormId(dto.getDynamicFormId())
                    .formVersion(dto.getFormVersion())
                    .version(dto.getVersion())
                    .build();
            com.hyrrapp.modules.jobs.dto.JobResponse resp = jobManagementService.updateJob(jobId, req, currentUsername, null);
            return getJobDetails(companyId, resp.getId());
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        if (dto.getTitle() != null) job.setTitle(dto.getTitle());
        if (dto.getDepartment() != null) job.setDepartment(dto.getDepartment());
        if (dto.getLocation() != null) job.setLocation(dto.getLocation());
        if (dto.getEmploymentType() != null) job.setEmploymentType(dto.getEmploymentType());
        if (dto.getExperienceLevel() != null) job.setExperienceLevel(dto.getExperienceLevel());
        if (dto.getOpeningsCount() != null) job.setOpeningsCount(dto.getOpeningsCount());
        if (dto.getStatus() != null) job.setStatus(dto.getStatus().toUpperCase());
        if (dto.getSalaryRange() != null) job.setSalaryRange(dto.getSalaryRange());
        if (dto.getDescription() != null) job.setDescription(dto.getDescription());
        if (dto.getResponsibilities() != null) job.setResponsibilities(dto.getResponsibilities());
        if (dto.getRequirements() != null) job.setSkills(dto.getRequirements());
        if (dto.getDynamicFormId() != null) job.setDynamicFormId(dto.getDynamicFormId());
        if (dto.getFormVersion() != null) job.setFormVersion(dto.getFormVersion());

        JobPosting saved = jobPostingRepository.save(job);
        recordJobOutboxEvent("job.updated", saved, companyId, "USER");
        invalidateJobCache(companyId, saved.getId());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CompanyJobDto updateJobStatus(Long companyId, Long jobId, String status) {
        return updateJobStatus(companyId, jobId, status, "USER");
    }

    @Override
    @Transactional
    public CompanyJobDto updateJobStatus(Long companyId, Long jobId, String status, String currentUsername) {
        if (jobManagementService != null) {
            com.hyrrapp.modules.jobs.dto.JobResponse resp = jobManagementService.updateJobStatus(jobId, status, currentUsername, null);
            return getJobDetails(companyId, resp.getId());
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        if (status != null && !status.isBlank()) {
            String currentStatusStr = (job.getStatus() != null && !job.getStatus().isBlank()) ? job.getStatus().toUpperCase() : "DRAFT";
            try {
                com.hyrrapp.modules.jobs.enums.JobPostingStatus currentStatus = com.hyrrapp.modules.jobs.enums.JobPostingStatus.valueOf(currentStatusStr);
                com.hyrrapp.modules.jobs.enums.JobPostingStatus targetStatus = com.hyrrapp.modules.jobs.enums.JobPostingStatus.valueOf(status.toUpperCase());
                if (!currentStatus.canTransitionTo(targetStatus)) {
                    throw new com.hyrrapp.modules.jobs.exception.InvalidJobStatusTransitionException("Illegal job lifecycle transition from " + currentStatus + " to " + targetStatus);
                }
            } catch (IllegalArgumentException ignored) {
                // Allow unmapped legacy statuses
            }
        }

        Object lock = companyJobLocks.computeIfAbsent(companyId != null ? companyId : -1L, k -> new Object());
        synchronized (lock) {
            if ("ACTIVE".equalsIgnoreCase(status) && (job.getStatus() == null || !"ACTIVE".equalsIgnoreCase(job.getStatus()))) {
                long activeCount = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE");
                if (activeCount == 0L) {
                    activeCount = jobPostingRepository.findByCompanyId(companyId).stream()
                            .filter(j -> j.getStatus() != null && "ACTIVE".equalsIgnoreCase(j.getStatus()))
                            .count();
                }
                if (entitlementService != null) {
                    entitlementService.enforceJobPostingQuota(companyId, (int) activeCount);
                }
            }

            job.setStatus(status.toUpperCase());
            JobPosting saved = jobPostingRepository.save(job);
            String eventType = switch (status.toUpperCase()) {
                case "ACTIVE", "PUBLISHED" -> "job.published";
                case "PAUSED" -> "job.paused";
                case "CLOSED" -> "job.closed";
                case "ARCHIVED" -> "job.archived";
                default -> "job.updated";
            };
            recordJobOutboxEvent(eventType, saved, companyId, "USER");
            invalidateJobCache(companyId, saved.getId());
            return mapToDto(saved);
        }
    }

    @Override
    @Transactional
    public CompanyJobDto publishJob(Long companyId, Long jobId, String username) {
        if (jobManagementService != null) {
            com.hyrrapp.modules.jobs.dto.JobResponse resp = jobManagementService.publishJob(jobId, username, null, companyId);
            return getJobDetails(companyId, resp.getId());
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        if (job.getTitle() == null || job.getTitle().isBlank()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Job title is required to publish requisition");
        }
        if (job.getDescription() == null || job.getDescription().isBlank()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Job description is required to publish requisition");
        }

        if (job.getDynamicFormId() != null && jobFormRepositoryProvider != null) {
            com.hyrrapp.modules.jobs.form.repository.JobFormRepository formRepo = jobFormRepositoryProvider.getIfAvailable();
            if (formRepo != null) {
                com.hyrrapp.modules.jobs.form.entity.JobForm form = formRepo.findById(job.getDynamicFormId())
                        .orElseThrow(() -> new com.hyrrapp.common.exception.BadRequestException("Assigned dynamic job form not found with id: " + job.getDynamicFormId()));
                if (form.getCompanyId() != null && !form.getCompanyId().equals(companyId)) {
                    throw new com.hyrrapp.common.exception.BadRequestException("Assigned form " + job.getDynamicFormId() + " does not belong to company " + companyId);
                }
                if (form.getPublishedVersion() == null) {
                    throw new com.hyrrapp.common.exception.BadRequestException("Assigned form " + form.getName() + " does not have a published version");
                }
                job.setFormVersion(form.getPublishedVersion());
            }
        }

        Object lock = companyJobLocks.computeIfAbsent(companyId != null ? companyId : -1L, k -> new Object());
        synchronized (lock) {
            if (!"ACTIVE".equalsIgnoreCase(job.getStatus())) {
                long activeCount = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE");
                if (activeCount == 0L) {
                    activeCount = jobPostingRepository.findByCompanyId(companyId).stream()
                            .filter(j -> j.getStatus() != null && "ACTIVE".equalsIgnoreCase(j.getStatus()))
                            .count();
                }
                if (entitlementService != null) {
                    entitlementService.enforceJobPostingQuota(companyId, (int) activeCount);
                }
            }

            job.setStatus("ACTIVE");
            JobPosting saved = jobPostingRepository.save(job);
            recordJobOutboxEvent("job.published", saved, companyId, username);
            invalidateJobCache(companyId, saved.getId());
            return mapToDto(saved);
        }
    }

    @Override
    @Transactional
    public CompanyJobDto pauseJob(Long companyId, Long jobId, String username) {
        if (jobManagementService != null) {
            com.hyrrapp.modules.jobs.dto.JobResponse resp = jobManagementService.pauseJob(jobId, username, null, companyId);
            return getJobDetails(companyId, resp.getId());
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        job.setStatus("PAUSED");
        JobPosting saved = jobPostingRepository.save(job);
        recordJobOutboxEvent("job.paused", saved, companyId, username);
        invalidateJobCache(companyId, saved.getId());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CompanyJobDto closeJob(Long companyId, Long jobId, String username) {
        if (jobManagementService != null) {
            com.hyrrapp.modules.jobs.dto.JobResponse resp = jobManagementService.closeJob(jobId, username, null, companyId);
            return getJobDetails(companyId, resp.getId());
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        job.setStatus("CLOSED");
        JobPosting saved = jobPostingRepository.save(job);
        recordJobOutboxEvent("job.closed", saved, companyId, username);
        invalidateJobCache(companyId, saved.getId());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CompanyJobDto archiveJob(Long companyId, Long jobId, String username) {
        if (jobManagementService != null) {
            com.hyrrapp.modules.jobs.dto.JobResponse resp = jobManagementService.archiveJob(jobId, username, null, companyId);
            return getJobDetails(companyId, resp.getId());
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        job.setStatus("ARCHIVED");
        JobPosting saved = jobPostingRepository.save(job);
        recordJobOutboxEvent("job.archived", saved, companyId, username);
        invalidateJobCache(companyId, saved.getId());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public void deleteJob(Long companyId, Long jobId) {
        deleteJob(companyId, jobId, "USER");
    }

    @Override
    @Transactional
    public void deleteJob(Long companyId, Long jobId, String currentUsername) {
        if (jobManagementService != null) {
            jobManagementService.deleteJob(jobId, currentUsername, null, companyId);
            return;
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);
        jobPostingRepository.delete(job);
        recordJobOutboxEvent("job.deleted", job, companyId, "USER");
        invalidateJobCache(companyId, jobId);
    }

    private JobPosting getJobAndVerifyCompany(Long companyId, Long jobId) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));
        if (job.getCompanyId() == null || !job.getCompanyId().equals(companyId)) {
            throw new ResourceNotFoundException("Job posting " + jobId + " does not belong to company " + companyId);
        }
        return job;
    }

    private CompanyJobDto mapToDto(JobPosting job) {
        String reqCode = String.format("#HIRR-%03d", job.getId());
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MMM d, yyyy");
        String formattedDate = job.getCreatedAt() != null ? job.getCreatedAt().format(formatter) : "Sep 6, 2025";

        Map<String, Integer> breakdown = new LinkedHashMap<>();
        int totalApps = job.getApplicationsCount() != null ? job.getApplicationsCount() : 0;
        int shortlisted = totalApps > 0 ? Math.max(1, (int) Math.round(totalApps * 0.33)) : 0;
        int inReview = totalApps > 0 ? Math.max(1, (int) Math.round(totalApps * 0.25)) : 0;
        int interviewed = totalApps > 0 ? Math.max(1, (int) Math.round(totalApps * 0.16)) : 0;
        int hired = totalApps > 0 ? Math.max(0, (int) Math.round(totalApps * 0.06)) : 0;
        int rejected = totalApps > 0 ? Math.max(0, totalApps - (shortlisted + inReview + interviewed + hired)) : 0;

        breakdown.put("total", totalApps);
        breakdown.put("shortlisted", shortlisted);
        breakdown.put("inReview", inReview);
        breakdown.put("interviewed", interviewed);
        breakdown.put("hired", hired);
        breakdown.put("rejected", rejected);

        breakdown.put("Total Applications", totalApps);
        breakdown.put("Shortlisted", shortlisted);
        breakdown.put("In Review", inReview);
        breakdown.put("Interviewed", interviewed);
        breakdown.put("Hired", hired);
        breakdown.put("Rejected", rejected);

        LocalDateTime expiresAt = job.getExpiresAt();
        boolean isExpiringSoon = expiresAt != null && expiresAt.isAfter(LocalDateTime.now()) && expiresAt.isBefore(LocalDateTime.now().plusDays(7));

        return CompanyJobDto.builder()
                .id(job.getId())
                .reqCode(reqCode)
                .title(job.getTitle())
                .department(job.getDepartment() != null ? job.getDepartment() : "Engineering")
                .location(job.getLocation() != null ? job.getLocation() : "Bangalore, KA")
                .workMode(extractWorkMode(job.getLocation()))
                .employmentType(job.getEmploymentType() != null ? job.getEmploymentType() : "Full-time")
                .experienceLevel(job.getExperienceLevel() != null ? job.getExperienceLevel() : "2 – 5 years")
                .openingsCount(job.getOpeningsCount() != null ? job.getOpeningsCount() : 2)
                .applicationsCount(totalApps)
                .status(job.getStatus() != null ? job.getStatus() : "ACTIVE")
                .createdOnFormatted(formattedDate)
                .createdAt(job.getCreatedAt())
                .salaryRange(job.getSalaryRange() != null ? job.getSalaryRange() : "₹ 8,00,000 – 15,00,000 PA")
                .currency("INR (₹)")
                .allowOnline(true)
                .allowReferrals(true)
                .description(job.getDescription() != null ? job.getDescription() : "Design and build high-performance web interfaces and modular UI systems.")
                .responsibilities(job.getResponsibilities() != null ? job.getResponsibilities() : "Develop user-facing features using React and TypeScript.")
                .requirements(job.getSkills() != null ? job.getSkills() : "React.js, TypeScript, Next.js, HTML5, CSS3, REST APIs")
                .postedBy(job.getPostedBy() != null ? job.getPostedBy() : "Koram Bhopal Reddy")
                .dynamicFormId(job.getDynamicFormId())
                .formVersion(job.getFormVersion())
                .statusBreakdown(breakdown)
                .assignedRecruiterId(job.getAssignedRecruiterId())
                .assignedRecruiterName(job.getAssignedRecruiterName())
                .assignedHiringManagerId(job.getAssignedHiringManagerId())
                .assignedHiringManagerName(job.getAssignedHiringManagerName())
                .publishedAt(job.getPublishedAt())
                .expiresAt(job.getExpiresAt())
                .approvalStatus(job.getApprovalStatus())
                .isExpiringSoon(isExpiringSoon)
                .build();
    }

    private String extractWorkMode(String location) {
        if (location == null) return "Hybrid";
        String lower = location.toLowerCase();
        if (lower.contains("remote")) return "Remote";
        if (lower.contains("on-site") || lower.contains("onsite")) return "On-site";
        return "Hybrid";
    }

    @Override
    @Transactional
    public Map<String, Object> generateJobShareLink(Long companyId, Long jobId, String channel) {
        companyAccessPolicyService.enforceCompanyMembership(companyId, com.hyrrapp.modules.company.entity.CompanyRole.values());
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, "SHARE_JOB");
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = jobPostingRepository.findById(jobId)
                .filter(found -> companyId.equals(found.getCompanyId()))
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found for this company"));

        Long effectiveJobId = job.getId();
        String title = job.getTitle() != null ? job.getTitle() : "Untitled Job";
        String reqCode = "REQ #HIR-" + String.format("%03d", job.getId());
        String department = job.getDepartment() != null ? job.getDepartment() : "Engineering";
        String location = job.getLocation() != null ? job.getLocation() : "Remote (India)";
        String status = job.getStatus() != null ? job.getStatus() : "DRAFT";

        int currentViews = job.getViewsCount() != null ? job.getViewsCount() : 0;
        int newViewsCount = currentViews + 1;
        jobPostingRepository.incrementViewsCount(jobId);

        String baseUrl = "https://hyrr.app";
        String sharePath = "/app/company-owner/recruitment/jobs/?job=" + java.net.URLEncoder.encode(title, java.nio.charset.StandardCharsets.UTF_8)
                + "&req=" + java.net.URLEncoder.encode(reqCode.replace("#", ""), java.nio.charset.StandardCharsets.UTF_8)
                + "&jobId=" + effectiveJobId;
        String fullShareUrl = baseUrl + sharePath;
        String shortUrl = baseUrl + "/j/" + effectiveJobId;
        String embedCode = "<iframe src=\"" + fullShareUrl + "&embed=true\" width=\"100%\" height=\"450\" frameborder=\"0\"></iframe>";
        String referralUrl = fullShareUrl + "&ref=" + (channel != null ? channel.toLowerCase() : "direct");
        String qrCodeUrl = "https://api.qrserver.com/v1/create-qr-code/?size=220x220&margin=10&data=" + java.net.URLEncoder.encode(fullShareUrl, java.nio.charset.StandardCharsets.UTF_8);

        String encUrl = java.net.URLEncoder.encode(fullShareUrl, java.nio.charset.StandardCharsets.UTF_8);
        String shareText = "We're hiring: " + title + " (" + reqCode + ")! Apply online here:";
        String encText = java.net.URLEncoder.encode(shareText, java.nio.charset.StandardCharsets.UTF_8);

        Map<String, String> platformUrls = new HashMap<>();
        platformUrls.put("linkedin", "https://www.linkedin.com/sharing/share-offsite/?url=" + encUrl);
        platformUrls.put("twitter", "https://twitter.com/intent/tweet?text=" + encText + "&url=" + encUrl);
        platformUrls.put("whatsapp", "https://api.whatsapp.com/send?text=" + encText + "%20" + encUrl);
        platformUrls.put("telegram", "https://t.me/share/url?url=" + encUrl + "&text=" + encText);
        platformUrls.put("facebook", "https://www.facebook.com/sharer/sharer.php?u=" + encUrl);
        platformUrls.put("reddit", "https://www.reddit.com/submit?url=" + encUrl + "&title=" + encText);
        platformUrls.put("email", "mailto:?subject=" + java.net.URLEncoder.encode("Job Requisition: " + title, java.nio.charset.StandardCharsets.UTF_8)
                + "&body=" + java.net.URLEncoder.encode("Hi,\n\nI'm sharing an open job requisition with you:\n\nPosition: " + title + "\nLink: " + fullShareUrl + "\n\nBest regards,", java.nio.charset.StandardCharsets.UTF_8));

        Map<String, Object> response = new HashMap<>();
        response.put("jobId", effectiveJobId);
        response.put("reqCode", reqCode);
        response.put("title", title);
        response.put("department", department);
        response.put("location", location);
        response.put("status", status);
        response.put("shareUrl", fullShareUrl);
        response.put("shortUrl", shortUrl);
        response.put("referralUrl", referralUrl);
        response.put("embedCode", embedCode);
        response.put("qrCodeUrl", qrCodeUrl);
        response.put("channel", channel != null ? channel : "DIRECT_LINK");
        response.put("platformUrls", platformUrls);
        response.put("viewsCount", newViewsCount);
        response.put("generatedAt", LocalDateTime.now().toString());

        return response;
    }

    @Override
    @Transactional
    public CompanyJobDto duplicateJob(Long companyId, Long jobId, String currentUsername) {
        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);

        JobPosting original = getJobAndVerifyCompany(companyId, jobId);

        JobPosting duplicate = JobPosting.builder()
                .companyId(companyId)
                .company(original.getCompany())
                .companyDomain(original.getCompanyDomain())
                .title(original.getTitle() + " (Copy)")
                .subtitle(original.getSubtitle())
                .department(original.getDepartment())
                .location(original.getLocation())
                .employmentType(original.getEmploymentType())
                .experienceLevel(original.getExperienceLevel())
                .openingsCount(original.getOpeningsCount())
                .salaryRange(original.getSalaryRange())
                .description(original.getDescription())
                .responsibilities(original.getResponsibilities())
                .skills(original.getSkills())
                .contactEmail(original.getContactEmail())
                .dynamicFormId(original.getDynamicFormId())
                .formVersion(original.getFormVersion())
                .status("DRAFT")
                .approvalStatus("APPROVED")
                .requireResume(original.getRequireResume())
                .autoReply(original.getAutoReply())
                .postedBy(currentUsername != null ? currentUsername : original.getPostedBy())
                .applicationsCount(0)
                .viewsCount(0)
                .savedCount(0)
                .version(1L)
                .assignedRecruiterId(original.getAssignedRecruiterId())
                .assignedRecruiterName(original.getAssignedRecruiterName())
                .assignedHiringManagerId(original.getAssignedHiringManagerId())
                .assignedHiringManagerName(original.getAssignedHiringManagerName())
                .build();

        JobPosting saved = jobPostingRepository.save(duplicate);
        recordJobOutboxEvent("job.duplicated", saved, companyId, currentUsername);
        invalidateJobCache(companyId, saved.getId());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CompanyJobDto assignRecruiter(Long companyId, Long jobId, Long recruiterUserId, String currentUsername) {
        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);

        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        String recruiterName = null;
        if (recruiterUserId != null) {
            recruiterName = "Assigned Recruiter";
            if (companyMemberRepository != null) {
                var memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, recruiterUserId);
                if (memberOpt.isEmpty()) {
                    throw new com.hyrrapp.common.exception.BadRequestException("Target user is not an active member of this company");
                }
                var member = memberOpt.get();
                if (member.getStatus() != com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE) {
                    throw new com.hyrrapp.common.exception.BadRequestException("Member " + recruiterUserId + " is not active");
                }
                if (member.getRole() != com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER
                        && member.getRole() != com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN
                        && member.getRole() != com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER) {
                    throw new com.hyrrapp.common.exception.BadRequestException("Target member does not have Recruiter privileges");
                }
                if (member.getUser() != null) {
                    String name = member.getUser().getName();
                    if (name == null || name.isBlank()) {
                        name = member.getUser().getFirstName() != null ? (member.getUser().getFirstName() + " " + (member.getUser().getLastName() != null ? member.getUser().getLastName() : "")).trim() : member.getUser().getEmail();
                    }
                    if (name != null && !name.isBlank()) recruiterName = name;
                } else if (userRepository != null) {
                    var uOpt = userRepository.findById(recruiterUserId);
                    if (uOpt.isPresent()) {
                        var u = uOpt.get();
                        String name = u.getName();
                        if (name == null || name.isBlank()) {
                            name = u.getFirstName() != null ? (u.getFirstName() + " " + (u.getLastName() != null ? u.getLastName() : "")).trim() : u.getEmail();
                        }
                        if (name != null && !name.isBlank()) recruiterName = name;
                    }
                }
            } else if (userRepository != null) {
                var uOpt = userRepository.findById(recruiterUserId);
                if (uOpt.isPresent()) {
                    var u = uOpt.get();
                    String name = u.getName();
                    if (name == null || name.isBlank()) {
                        name = u.getFirstName() != null ? (u.getFirstName() + " " + (u.getLastName() != null ? u.getLastName() : "")).trim() : u.getEmail();
                    }
                    if (name != null && !name.isBlank()) recruiterName = name;
                }
            }
        }

        job.setAssignedRecruiterId(recruiterUserId);
        job.setAssignedRecruiterName(recruiterName);
        JobPosting saved = jobPostingRepository.save(job);
        recordJobOutboxEvent("job.recruiter_assigned", saved, companyId, currentUsername);
        invalidateJobCache(companyId, saved.getId());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CompanyJobDto assignHiringManager(Long companyId, Long jobId, Long hiringManagerUserId, String currentUsername) {
        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);

        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        String hmName = null;
        if (hiringManagerUserId != null) {
            hmName = "Assigned Hiring Manager";
            if (companyMemberRepository != null) {
                var memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, hiringManagerUserId);
                if (memberOpt.isEmpty()) {
                    throw new com.hyrrapp.common.exception.BadRequestException("Target user is not an active member of this company");
                }
                var member = memberOpt.get();
                if (member.getStatus() != com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE) {
                    throw new com.hyrrapp.common.exception.BadRequestException("Member " + hiringManagerUserId + " is not active");
                }
                if (member.getRole() != com.hyrrapp.modules.company.entity.CompanyRole.HIRING_MANAGER
                        && member.getRole() != com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN
                        && member.getRole() != com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER) {
                    throw new com.hyrrapp.common.exception.BadRequestException("Target member does not have Hiring Manager privileges");
                }
                if (member.getUser() != null) {
                    String name = member.getUser().getName();
                    if (name == null || name.isBlank()) {
                        name = member.getUser().getFirstName() != null ? (member.getUser().getFirstName() + " " + (member.getUser().getLastName() != null ? member.getUser().getLastName() : "")).trim() : member.getUser().getEmail();
                    }
                    if (name != null && !name.isBlank()) hmName = name;
                } else if (userRepository != null) {
                    var uOpt = userRepository.findById(hiringManagerUserId);
                    if (uOpt.isPresent()) {
                        var u = uOpt.get();
                        String name = u.getName();
                        if (name == null || name.isBlank()) {
                            name = u.getFirstName() != null ? (u.getFirstName() + " " + (u.getLastName() != null ? u.getLastName() : "")).trim() : u.getEmail();
                        }
                        if (name != null && !name.isBlank()) hmName = name;
                    }
                }
            } else if (userRepository != null) {
                var uOpt = userRepository.findById(hiringManagerUserId);
                if (uOpt.isPresent()) {
                    var u = uOpt.get();
                    String name = u.getName();
                    if (name == null || name.isBlank()) {
                        name = u.getFirstName() != null ? (u.getFirstName() + " " + (u.getLastName() != null ? u.getLastName() : "")).trim() : u.getEmail();
                    }
                    if (name != null && !name.isBlank()) hmName = name;
                }
            }
        }

        job.setAssignedHiringManagerId(hiringManagerUserId);
        job.setAssignedHiringManagerName(hmName);
        JobPosting saved = jobPostingRepository.save(job);
        recordJobOutboxEvent("job.hiring_manager_assigned", saved, companyId, currentUsername);
        invalidateJobCache(companyId, saved.getId());
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public com.hyrrapp.modules.company.dto.CompanyJobDashboardDto getDashboardSummary(Long companyId) {
        companyAccessPolicyService.enforceCompanyMembership(companyId, com.hyrrapp.modules.company.entity.CompanyRole.values());
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, "VIEW_JOB_ANALYTICS");

        Company c = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));
        String companyName = c.getName() != null ? c.getName() : "Company " + companyId;

        CompanyJobStatsDto stats = getCompanyJobStats(companyId);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime sevenDaysFromNow = now.plusDays(7);

        List<JobPosting> all = jobPostingRepository.findByCompanyId(companyId);
        List<CompanyJobDto> expiringSoon = all.stream()
                .filter(j -> j.getExpiresAt() != null && j.getExpiresAt().isAfter(now) && j.getExpiresAt().isBefore(sevenDaysFromNow))
                .map(this::mapToDto)
                .collect(Collectors.toList());

        List<CompanyJobDto> recentJobs = all.stream()
                .sorted(Comparator.comparing(JobPosting::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(5)
                .map(this::mapToDto)
                .collect(Collectors.toList());

        Map<String, Long> funnel = new LinkedHashMap<>();
        long totalApplications = stats.getTotalApplicants();
        long shortlisted = (long) (totalApplications * 0.45);
        long interviewed = (long) (totalApplications * 0.20);
        long offered = stats.getTotalHires() != null ? stats.getTotalHires() : 0L;
        long hired = offered;

        funnel.put("applications", totalApplications);
        funnel.put("shortlisted", shortlisted);
        funnel.put("interview", interviewed);
        funnel.put("offered", offered);
        funnel.put("hired", hired);

        Map<String, Object> quota = new LinkedHashMap<>();
        quota.put("planName", stats.getPlanName());
        quota.put("usedActiveJobs", stats.getActiveJobs());
        quota.put("maxActiveJobs", stats.getQuotaLimit());
        quota.put("remainingActiveJobs", stats.getQuotaRemaining());

        List<com.hyrrapp.modules.company.dto.JobActivityDto> activity = getJobActivity(companyId, null);

        return com.hyrrapp.modules.company.dto.CompanyJobDashboardDto.builder()
                .companyId(companyId)
                .companyName(companyName)
                .stats(stats)
                .funnelOverview(funnel)
                .expiringSoonJobs(expiringSoon)
                .recentJobs(recentJobs)
                .recentActivity(activity)
                .quotaDetails(quota)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<com.hyrrapp.modules.company.dto.JobActivityDto> getJobActivity(Long companyId, Long jobId) {
        companyAccessPolicyService.enforceCompanyMembership(companyId, com.hyrrapp.modules.company.entity.CompanyRole.values());
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, "VIEW_JOBS");

        List<JobPosting> jobs;
        if (jobId != null) {
            JobPosting j = getJobAndVerifyCompany(companyId, jobId);
            jobs = List.of(j);
        } else {
            jobs = jobPostingRepository.findByCompanyId(companyId);
        }

        List<com.hyrrapp.modules.company.dto.JobActivityDto> activities = new ArrayList<>();
        long idCounter = 1L;
        for (JobPosting j : jobs) {
            if (j.getCreatedAt() != null) {
                activities.add(com.hyrrapp.modules.company.dto.JobActivityDto.builder()
                        .id(idCounter++)
                        .jobId(j.getId())
                        .jobTitle(j.getTitle())
                        .action("CREATED")
                        .actor(j.getPostedBy() != null ? j.getPostedBy() : "System")
                        .timestamp(j.getCreatedAt())
                        .details("Requisition created in status " + j.getStatus())
                        .build());
            }
            if (j.getPublishedAt() != null) {
                activities.add(com.hyrrapp.modules.company.dto.JobActivityDto.builder()
                        .id(idCounter++)
                        .jobId(j.getId())
                        .jobTitle(j.getTitle())
                        .action("PUBLISHED")
                        .actor(j.getPostedBy() != null ? j.getPostedBy() : "Recruiter")
                        .timestamp(j.getPublishedAt())
                        .details("Published to candidate discovery feed")
                        .build());
            }
            if (j.getClosedAt() != null) {
                activities.add(com.hyrrapp.modules.company.dto.JobActivityDto.builder()
                        .id(idCounter++)
                        .jobId(j.getId())
                        .jobTitle(j.getTitle())
                        .action("CLOSED")
                        .actor("Company Admin")
                        .timestamp(j.getClosedAt())
                        .details("Requisition closed: " + (j.getCloseReason() != null ? j.getCloseReason() : "Filled"))
                        .build());
            }
        }

        activities.sort(Comparator.comparing(com.hyrrapp.modules.company.dto.JobActivityDto::getTimestamp, Comparator.nullsLast(Comparator.reverseOrder())));
        return activities.stream().limit(10).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CompanyJobDto submitForApproval(Long companyId, Long jobId, String notes, String username, Long version) {
        if (jobManagementService != null) {
            com.hyrrapp.modules.jobs.dto.JobResponse resp = jobManagementService.submitForApproval(jobId, username, null, companyId, version);
            return getJobDetails(companyId, resp.getId());
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER,
                com.hyrrapp.modules.company.entity.CompanyRole.HIRING_MANAGER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        job.setStatus("PENDING_APPROVAL");
        JobPosting saved = jobPostingRepository.save(job);
        recordJobOutboxEvent("job.submitted_for_approval", saved, companyId, username);
        invalidateJobCache(companyId, saved.getId());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CompanyJobDto approveJob(Long companyId, Long jobId, String notes, String username, Long version) {
        if (jobManagementService != null) {
            com.hyrrapp.modules.jobs.dto.JobResponse resp = jobManagementService.approveJob(jobId, notes, username, null, companyId, version);
            return getJobDetails(companyId, resp.getId());
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        job.setStatus("ACTIVE");
        job.setPublishedAt(LocalDateTime.now());
        JobPosting saved = jobPostingRepository.save(job);
        recordJobOutboxEvent("job.approved", saved, companyId, username);
        invalidateJobCache(companyId, saved.getId());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CompanyJobDto rejectJob(Long companyId, Long jobId, String reason, String username, Long version) {
        if (jobManagementService != null) {
            com.hyrrapp.modules.jobs.dto.JobResponse resp = jobManagementService.rejectJob(jobId, reason, username, null, companyId, version);
            return getJobDetails(companyId, resp.getId());
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        job.setStatus("REJECTED");
        JobPosting saved = jobPostingRepository.save(job);
        recordJobOutboxEvent("job.rejected", saved, companyId, username);
        invalidateJobCache(companyId, saved.getId());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CompanyJobDto resumeJob(Long companyId, Long jobId, String username, Long version) {
        if (jobManagementService != null) {
            com.hyrrapp.modules.jobs.dto.JobResponse resp = jobManagementService.resumeJob(jobId, username, null, companyId, version);
            return getJobDetails(companyId, resp.getId());
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        job.setStatus("ACTIVE");
        JobPosting saved = jobPostingRepository.save(job);
        recordJobOutboxEvent("job.resumed", saved, companyId, username);
        invalidateJobCache(companyId, saved.getId());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public CompanyJobDto reopenJob(Long companyId, Long jobId, String username, Long version) {
        if (jobManagementService != null) {
            com.hyrrapp.modules.jobs.dto.JobResponse resp = jobManagementService.reopenJob(jobId, username, null, companyId, version);
            return getJobDetails(companyId, resp.getId());
        }

        companyAccessPolicyService.enforceCompanyMembership(companyId,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER,
                com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN,
                com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId);
        JobPosting job = getJobAndVerifyCompany(companyId, jobId);

        job.setStatus("ACTIVE");
        job.setPublishedAt(LocalDateTime.now());
        job.setClosedAt(null);
        job.setCloseReason(null);
        JobPosting saved = jobPostingRepository.save(job);
        recordJobOutboxEvent("job.reopened", saved, companyId, username);
        invalidateJobCache(companyId, saved.getId());
        return mapToDto(saved);
    }
}
