package com.hyrrapp.modules.jobs.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.jobs.service.AdminJobService;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.dto.ModerationReportResponse;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.ModerationReport;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.ModerationReportRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminJobServiceImpl implements AdminJobService {

    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ModerationReportRepository moderationReportRepository;
    private final JobManagementService jobManagementService;
    private final org.springframework.beans.factory.ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider;
    private final org.springframework.beans.factory.ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    private boolean isSuperAdmin(UserPrincipal principal) {
        if (principal == null) return false;
        if (principal.getRole() == Role.SUPER_ADMIN) return true;
        if (principal.getAuthorities() != null) {
            return principal.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        }
        return false;
    }

    /**
     * Resolves the set of authorized company IDs for the authenticated user.
     * Super Admin has unrestricted access to all companies.
     * Ordinary Admin users are strictly constrained to their active company memberships.
     */
    private Set<Long> resolveAuthorizedCompanyIds(UserPrincipal principal, Long requestedCompanyId) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required to access admin job operations");
        }

        boolean superAdmin = isSuperAdmin(principal);

        if (superAdmin) {
            if (requestedCompanyId != null) {
                if (!companyRepository.existsById(requestedCompanyId)) {
                    throw new ResourceNotFoundException("Company not found with ID: " + requestedCompanyId);
                }
                return Collections.singleton(requestedCompanyId);
            }
            return Collections.emptySet(); // Empty indicates unrestricted platform-wide scope
        }

        // Ordinary Admin scope resolution
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId());
        Set<Long> activeCompanyIds = memberships.stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE && m.getCompanyId() != null)
                .map(CompanyMember::getCompanyId)
                .collect(Collectors.toSet());

        if (requestedCompanyId != null) {
            if (!activeCompanyIds.contains(requestedCompanyId)) {
                log.warn("Security Alert: Admin user [{}] attempted unauthorized access to company ID [{}] outside assigned scope",
                        principal.getUsername(), requestedCompanyId);
                auditSecurityDenial(principal, requestedCompanyId, "ACCESS_COMPANY_JOBS",
                        "Admin attempted out-of-scope company access");
                throw new AccessDeniedException("Access denied: You are not authorized for company ID " + requestedCompanyId);
            }
            return Collections.singleton(requestedCompanyId);
        }

        return activeCompanyIds;
    }

    private void enforceJobInScope(JobPosting job, UserPrincipal principal) {
        if (job == null) {
            throw new ResourceNotFoundException("Job posting not found");
        }
        if (isSuperAdmin(principal)) {
            return;
        }

        Set<Long> authorizedIds = resolveAuthorizedCompanyIds(principal, null);
        if (job.getCompanyId() == null || !authorizedIds.contains(job.getCompanyId())) {
            log.warn("Security Alert: Admin user [{}] attempted unauthorized operation on job ID [{}] for company [{}]",
                    principal.getUsername(), job.getId(), job.getCompanyId());
            auditSecurityDenial(principal, job.getCompanyId(), "MANAGE_JOB",
                    "Admin attempted out-of-scope job mutation or inspection for job ID " + job.getId());
            throw new AccessDeniedException("Access denied: Job does not belong to your authorized company scope");
        }
    }

    private void auditSecurityDenial(UserPrincipal principal, Long companyId, String action, String reason) {
        SuperAdminAuditLogService auditLogService = auditLogServiceProvider.getIfAvailable();
        if (auditLogService != null && principal != null) {
            try {
                auditLogService.logAction(
                        principal.getId(), principal.getUsername(), companyId, null,
                        "SECURITY_DENIAL", reason + " [Action=" + action + "]",
                        "SECURITY", AuditSeverity.HIGH, "DENIED", companyId,
                        "{\"companyId\":" + companyId + ",\"action\":\"" + action + "\"}"
                );
            } catch (Exception ex) {
                log.warn("Failed to persist security denial audit log: {}", ex.getMessage());
            }
        }
    }

    private void auditAdminAction(UserPrincipal principal, Long jobId, Long companyId, String action, String details, AuditSeverity severity) {
        SuperAdminAuditLogService auditLogService = auditLogServiceProvider.getIfAvailable();
        if (auditLogService != null && principal != null) {
            try {
                auditLogService.logAction(
                        principal.getId(), principal.getUsername(), jobId, null,
                        action, details,
                        "ADMIN_JOB_OPERATION", severity, "SUCCESS", companyId,
                        "{\"jobId\":" + jobId + ",\"companyId\":" + companyId + ",\"action\":\"" + action + "\"}"
                );
            } catch (Exception ex) {
                log.warn("Failed to persist admin action audit log: {}", ex.getMessage());
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public AdminJobDashboardDto getDashboard(UserPrincipal principal, Long requestedCompanyId) {
        boolean superAdmin = isSuperAdmin(principal);
        Set<Long> scopedCompanyIds = resolveAuthorizedCompanyIds(principal, requestedCompanyId);

        long totalJobs = 0;
        long activeJobs = 0;
        long draftJobs = 0;
        long pendingApprovalJobs = 0;
        long pausedJobs = 0;
        long closedJobs = 0;
        long expiredJobs = 0;
        long suspendedJobs = 0;
        long moderationQueueCount = 0;

        List<CompanyScopeDto> companyDtos = getAuthorizedCompanies(principal);
        String selectedCompanyName = null;
        if (requestedCompanyId != null) {
            selectedCompanyName = companyRepository.findById(requestedCompanyId)
                    .map(Company::getName)
                    .orElse(null);
        }

        List<AdminJobSummaryDto> recentJobs = new ArrayList<>();

        if (superAdmin && requestedCompanyId == null) {
            // Unrestricted platform dashboard
            totalJobs = jobPostingRepository.count();
            activeJobs = jobPostingRepository.countByStatus("ACTIVE");
            draftJobs = jobPostingRepository.countByStatus("DRAFT");
            pendingApprovalJobs = jobPostingRepository.countByStatus("PENDING_APPROVAL");
            pausedJobs = jobPostingRepository.countByStatus("PAUSED");
            closedJobs = jobPostingRepository.countByStatus("CLOSED");
            expiredJobs = jobPostingRepository.countByStatus("EXPIRED");
            suspendedJobs = jobPostingRepository.countByStatus("SUSPENDED");

            moderationQueueCount = moderationReportRepository.countByTargetType("JOB");

            Page<JobPosting> page = jobPostingRepository.findAll(
                    PageRequest.of(0, 8, Sort.by(Sort.Direction.DESC, "updatedAt")));
            recentJobs = page.getContent().stream()
                    .map(this::mapToSummaryDto)
                    .collect(Collectors.toList());
        } else if (!scopedCompanyIds.isEmpty()) {
            // Scoped dashboard across authorized company IDs
            totalJobs = jobPostingRepository.countByCompanyIdIn(scopedCompanyIds);
            activeJobs = jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(scopedCompanyIds, "ACTIVE");
            draftJobs = jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(scopedCompanyIds, "DRAFT");
            pendingApprovalJobs = jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(scopedCompanyIds, "PENDING_APPROVAL");
            pausedJobs = jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(scopedCompanyIds, "PAUSED");
            closedJobs = jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(scopedCompanyIds, "CLOSED");
            expiredJobs = jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(scopedCompanyIds, "EXPIRED");
            suspendedJobs = jobPostingRepository.countByCompanyIdInAndStatusIgnoreCase(scopedCompanyIds, "SUSPENDED");

            // Collect job IDs in scope for moderation metrics
            List<JobPosting> allScopedJobs = scopedCompanyIds.size() == 1
                    ? jobPostingRepository.findByCompanyId(scopedCompanyIds.iterator().next())
                    : jobPostingRepository.findActiveJobsByCompanyIds(scopedCompanyIds);
            Set<Long> scopedJobIds = allScopedJobs.stream().map(JobPosting::getId).collect(Collectors.toSet());

            if (!scopedJobIds.isEmpty()) {
                moderationQueueCount = moderationReportRepository.countByTargetTypeAndTargetIdIn(
                        "JOB", scopedJobIds);
            }

            Page<JobPosting> recentPage = jobPostingRepository.searchJobsInCompanyIds(
                    scopedCompanyIds, null, null, null, null, null,
                    PageRequest.of(0, 8, Sort.by(Sort.Direction.DESC, "updatedAt")));
            recentJobs = recentPage.getContent().stream()
                    .map(this::mapToSummaryDto)
                    .collect(Collectors.toList());
        }

        return AdminJobDashboardDto.builder()
                .totalJobs(totalJobs)
                .activeJobs(activeJobs)
                .draftJobs(draftJobs)
                .pendingApprovalJobs(pendingApprovalJobs)
                .pausedJobs(pausedJobs)
                .closedJobs(closedJobs)
                .expiredJobs(expiredJobs)
                .suspendedJobs(suspendedJobs)
                .moderationQueueCount(moderationQueueCount)
                .platformScope(superAdmin && requestedCompanyId == null)
                .selectedCompanyId(requestedCompanyId)
                .selectedCompanyName(selectedCompanyName)
                .authorizedCompanies(companyDtos)
                .recentJobs(recentJobs)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyScopeDto> getAuthorizedCompanies(UserPrincipal principal) {
        if (principal == null) return Collections.emptyList();

        List<Company> companies;
        if (isSuperAdmin(principal)) {
            companies = companyRepository.findAll();
        } else {
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(principal.getId());
            Set<Long> companyIds = memberships.stream()
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE && m.getCompanyId() != null)
                    .map(CompanyMember::getCompanyId)
                    .collect(Collectors.toSet());
            companies = companyRepository.findAllById(companyIds);
        }

        return companies.stream()
                .map(c -> {
                    long total = jobPostingRepository.countByCompanyId(c.getId());
                    long active = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(c.getId(), "ACTIVE");
                    return CompanyScopeDto.builder()
                            .id(c.getId())
                            .name(c.getName())
                            .domain(c.getDomain())
                            .status(c.getStatus())
                            .industry(c.getIndustry())
                            .totalJobs(total)
                            .activeJobs(active)
                            .build();
                })
                .sorted(Comparator.comparing(CompanyScopeDto::getName, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminJobSummaryDto> searchJobs(UserPrincipal principal, Long requestedCompanyId,
                                                      String query, String status, String department,
                                                      String location, String jobType, Pageable pageable) {
        boolean superAdmin = isSuperAdmin(principal);
        Set<Long> scopedCompanyIds = resolveAuthorizedCompanyIds(principal, requestedCompanyId);

        Page<JobPosting> page;
        if (superAdmin && requestedCompanyId == null) {
            page = jobPostingRepository.searchJobs(query, status, null, location, jobType, pageable);
        } else {
            if (scopedCompanyIds.isEmpty()) {
                return PageResponse.of(Page.empty(pageable));
            }
            page = jobPostingRepository.searchJobsInCompanyIds(scopedCompanyIds, query, status, department, location, jobType, pageable);
        }

        Page<AdminJobSummaryDto> dtoPage = page.map(this::mapToSummaryDto);
        return PageResponse.of(dtoPage);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminJobDetailDto getJobDetail(Long jobId, UserPrincipal principal) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with ID: " + jobId));

        enforceJobInScope(job, principal);

        List<ModerationReport> reports = moderationReportRepository
                .findByTargetTypeAndTargetIdOrderByCreatedAtDesc("JOB", jobId);

        List<ModerationReportResponse> reportResponses = reports.stream()
                .map(this::mapToReportResponse)
                .collect(Collectors.toList());

        return AdminJobDetailDto.builder()
                .id(job.getId())
                .version(job.getVersion())
                .companyId(job.getCompanyId())
                .companyName(job.getCompany())
                .companyDomain(job.getCompanyDomain())
                .userId(job.getUserId())
                .postedBy(job.getPostedBy())
                .title(job.getTitle())
                .subtitle(job.getSubtitle())
                .department(job.getDepartment())
                .location(job.getLocation())
                .employmentType(job.getEmploymentType())
                .experienceLevel(job.getExperienceLevel())
                .description(job.getDescription())
                .responsibilities(job.getResponsibilities())
                .skills(job.getSkills())
                .salaryRange(job.getSalaryRange())
                .applicationDeadline(job.getApplicationDeadline())
                .notificationEmail(job.getNotificationEmail())
                .contactEmail(job.getContactEmail())
                .requireResume(job.getRequireResume())
                .autoReply(job.getAutoReply())
                .openingsCount(job.getOpeningsCount())
                .applicationsCount(job.getApplicationsCount())
                .viewsCount(job.getViewsCount())
                .savedCount(job.getSavedCount())
                .status(job.getStatus())
                .approvalStatus(job.getApprovalStatus())
                .approvalNotes(job.getApprovalNotes())
                .approvedBy(job.getApprovedBy())
                .approvedAt(job.getApprovedAt())
                .assignedRecruiterId(job.getAssignedRecruiterId())
                .assignedRecruiterName(job.getAssignedRecruiterName())
                .assignedHiringManagerId(job.getAssignedHiringManagerId())
                .assignedHiringManagerName(job.getAssignedHiringManagerName())
                .scheduledPublishAt(job.getScheduledPublishAt())
                .publishedAt(job.getPublishedAt())
                .expiresAt(job.getExpiresAt())
                .pausedAt(job.getPausedAt())
                .closedAt(job.getClosedAt())
                .closeReason(job.getCloseReason())
                .createdAt(job.getCreatedAt())
                .updatedAt(job.getUpdatedAt())
                .publiclyDiscoverable(job.isPubliclyDiscoverable())
                .reportCount(reports.size())
                .reports(reportResponses)
                .build();
    }

    @Override
    @Transactional
    public AdminJobDetailDto performLifecycleAction(Long jobId, AdminJobActionRequest request, UserPrincipal principal) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with ID: " + jobId));

        enforceJobInScope(job, principal);

        String action = request.getAction() != null ? request.getAction().trim().toUpperCase() : "";
        String actor = principal.getUsername();
        Long userId = principal.getId();
        Long companyId = job.getCompanyId();

        log.info("Admin [{}] performing lifecycle action [{}] on job [{}] for company [{}]",
                actor, action, jobId, companyId);

        switch (action) {
            case "PUBLISH" -> {
                jobManagementService.publishJob(jobId, actor, userId, companyId);
                auditAdminAction(principal, jobId, companyId, "JOB_PUBLISHED", "Job published by Admin", AuditSeverity.MEDIUM);
            }
            case "PAUSE" -> {
                jobManagementService.pauseJob(jobId, actor, userId, companyId);
                auditAdminAction(principal, jobId, companyId, "JOB_PAUSED", "Job paused by Admin", AuditSeverity.LOW);
            }
            case "RESUME" -> {
                jobManagementService.resumeJob(jobId, actor, userId, companyId, request.getVersion());
                auditAdminAction(principal, jobId, companyId, "JOB_RESUMED", "Job resumed by Admin", AuditSeverity.LOW);
            }
            case "CLOSE" -> {
                String reason = request.getReason() != null && !request.getReason().isBlank()
                        ? request.getReason().trim()
                        : "Closed by Admin";
                jobManagementService.closeJob(jobId, reason, actor, userId, companyId, request.getVersion());
                auditAdminAction(principal, jobId, companyId, "JOB_CLOSED", "Job closed by Admin: " + reason, AuditSeverity.MEDIUM);
            }
            case "REOPEN" -> {
                jobManagementService.reopenJob(jobId, actor, userId, companyId, request.getVersion());
                auditAdminAction(principal, jobId, companyId, "JOB_REOPENED", "Job reopened by Admin", AuditSeverity.MEDIUM);
            }
            case "APPROVE" -> {
                String notes = request.getNotes() != null && !request.getNotes().isBlank()
                        ? request.getNotes().trim()
                        : "Approved by Admin";
                jobManagementService.approveJob(jobId, notes, actor, userId, companyId, request.getVersion());
                auditAdminAction(principal, jobId, companyId, "JOB_APPROVED", "Job approved by Admin: " + notes, AuditSeverity.MEDIUM);
            }
            case "REJECT" -> {
                if (request.getReason() == null || request.getReason().isBlank()) {
                    throw new BadRequestException("Rejection reason is required");
                }
                jobManagementService.rejectJob(jobId, request.getReason().trim(), actor, userId, companyId, request.getVersion());
                auditAdminAction(principal, jobId, companyId, "JOB_REJECTED", "Job rejected by Admin: " + request.getReason(), AuditSeverity.MEDIUM);
            }
            case "SUSPEND" -> {
                if (request.getReason() == null || request.getReason().isBlank()) {
                    throw new BadRequestException("Suspension reason is required for policy enforcement");
                }
                JobPostingStatus currentStatus = parseStatus(job.getStatus());
                if (!currentStatus.canTransitionTo(JobPostingStatus.SUSPENDED)) {
                    throw new BadRequestException("Cannot suspend job in current status: " + job.getStatus());
                }
                job.setStatus(JobPostingStatus.SUSPENDED.name());
                job.setCloseReason("SUSPENDED: " + request.getReason().trim());
                job.setUpdatedAt(LocalDateTime.now());
                jobPostingRepository.save(job);

                CacheInvalidationService cacheService = cacheInvalidationServiceProvider.getIfAvailable();
                if (cacheService != null) {
                    cacheService.invalidateJobCache(companyId, jobId);
                }
                auditAdminAction(principal, jobId, companyId, "JOB_SUSPENDED", "Job suspended for policy compliance: " + request.getReason(), AuditSeverity.HIGH);
            }
            case "RESTORE" -> {
                if (request.getReason() == null || request.getReason().isBlank()) {
                    throw new BadRequestException("Restoration reason is required");
                }
                if (!JobPostingStatus.SUSPENDED.name().equalsIgnoreCase(job.getStatus())) {
                    throw new BadRequestException("Only suspended jobs can be restored. Current status: " + job.getStatus());
                }
                // Restore to ACTIVE if approved, or DRAFT if approval is required
                String targetStatus = "APPROVED".equalsIgnoreCase(job.getApprovalStatus())
                        ? JobPostingStatus.ACTIVE.name()
                        : JobPostingStatus.DRAFT.name();
                job.setStatus(targetStatus);
                job.setCloseReason(null);
                job.setUpdatedAt(LocalDateTime.now());
                jobPostingRepository.save(job);

                CacheInvalidationService cacheService = cacheInvalidationServiceProvider.getIfAvailable();
                if (cacheService != null) {
                    cacheService.invalidateJobCache(companyId, jobId);
                }
                auditAdminAction(principal, jobId, companyId, "JOB_RESTORED", "Job restored after review: " + request.getReason(), AuditSeverity.MEDIUM);
            }
            default -> throw new BadRequestException("Unsupported or unrecognized action: " + request.getAction());
        }

        return getJobDetail(jobId, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ModerationReportResponse> getJobModerationReports(Long jobId, UserPrincipal principal) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with ID: " + jobId));

        enforceJobInScope(job, principal);

        return moderationReportRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDesc("JOB", jobId).stream()
                .map(this::mapToReportResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ModerationReportResponse> getModerationQueue(UserPrincipal principal, Long requestedCompanyId,
                                                                    String status, String query, Pageable pageable) {
        boolean superAdmin = isSuperAdmin(principal);
        Set<Long> scopedCompanyIds = resolveAuthorizedCompanyIds(principal, requestedCompanyId);

        if (superAdmin && requestedCompanyId == null) {
            Page<ModerationReport> reports = moderationReportRepository.findReportsWithFilter(query, "JOB", pageable);
            return PageResponse.of(reports.map(this::mapToReportResponse));
        }

        if (scopedCompanyIds.isEmpty()) {
            return PageResponse.of(Page.empty(pageable));
        }

        List<JobPosting> jobs = scopedCompanyIds.size() == 1
                ? jobPostingRepository.findByCompanyId(scopedCompanyIds.iterator().next())
                : jobPostingRepository.findActiveJobsByCompanyIds(scopedCompanyIds);

        List<Long> jobIds = jobs.stream().map(JobPosting::getId).collect(Collectors.toList());
        if (jobIds.isEmpty()) {
            return PageResponse.of(Page.empty(pageable));
        }

        Page<ModerationReport> reports = moderationReportRepository.findJobReportsInJobIds(
                jobIds, query, status, pageable);
        return PageResponse.of(reports.map(this::mapToReportResponse));
    }

    @Override
    @Transactional
    public ModerationReportResponse takeModerationDecision(Long reportId, AdminJobModerationDecisionRequest request,
                                                           UserPrincipal principal) {
        ModerationReport report = moderationReportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Moderation report not found with ID: " + reportId));

        if (!"JOB".equalsIgnoreCase(report.getTargetType())) {
            throw new BadRequestException("Report target is not a job posting. Target type: " + report.getTargetType());
        }

        JobPosting job = jobPostingRepository.findById(report.getTargetId())
                .orElseThrow(() -> new ResourceNotFoundException("Target job posting not found for report: " + report.getTargetId()));

        enforceJobInScope(job, principal);

        String decision = request.getDecision() != null ? request.getDecision().trim().toUpperCase() : "";
        String actor = principal.getUsername();
        String reason = request.getReason() != null ? request.getReason().trim() : "";

        log.info("Admin [{}] taking moderation decision [{}] on report [{}] for job [{}]",
                actor, decision, reportId, job.getId());

        switch (decision) {
            case "UNDER_REVIEW" -> {
                report.setStatus("UNDER_REVIEW");
                report.setAssignedTo(actor);
                report.setUpdatedAt(LocalDateTime.now());
                auditAdminAction(principal, job.getId(), job.getCompanyId(), "MODERATION_UNDER_REVIEW",
                        "Report marked under review by Admin: " + reason, AuditSeverity.LOW);
            }
            case "RESOLVED" -> {
                report.setStatus("RESOLVED");
                report.setAssignedTo(actor);
                report.setDetails((report.getDetails() != null ? report.getDetails() + " | " : "") + "Resolved: " + reason);
                report.setUpdatedAt(LocalDateTime.now());
                auditAdminAction(principal, job.getId(), job.getCompanyId(), "MODERATION_RESOLVED",
                        "Report resolved by Admin: " + reason, AuditSeverity.LOW);
            }
            case "DISMISSED" -> {
                report.setStatus("DISMISSED");
                report.setAssignedTo(actor);
                report.setDetails((report.getDetails() != null ? report.getDetails() + " | " : "") + "Dismissed: " + reason);
                report.setUpdatedAt(LocalDateTime.now());
                auditAdminAction(principal, job.getId(), job.getCompanyId(), "MODERATION_DISMISSED",
                        "Report dismissed by Admin: " + reason, AuditSeverity.LOW);
            }
            case "SUSPEND_JOB" -> {
                if (reason.isBlank()) {
                    throw new BadRequestException("Reason is required to suspend a job via moderation decision");
                }
                job.setStatus(JobPostingStatus.SUSPENDED.name());
                job.setCloseReason("SUSPENDED BY MODERATION: " + reason);
                job.setUpdatedAt(LocalDateTime.now());
                jobPostingRepository.save(job);

                CacheInvalidationService cacheService = cacheInvalidationServiceProvider.getIfAvailable();
                if (cacheService != null) {
                    cacheService.invalidateJobCache(job.getCompanyId(), job.getId());
                }

                report.setStatus("RESOLVED");
                report.setAssignedTo(actor);
                report.setDetails((report.getDetails() != null ? report.getDetails() + " | " : "") + "Job suspended: " + reason);
                report.setUpdatedAt(LocalDateTime.now());
                auditAdminAction(principal, job.getId(), job.getCompanyId(), "MODERATION_JOB_SUSPENDED",
                        "Job suspended following moderation report review: " + reason, AuditSeverity.HIGH);
            }
            case "ESCALATE" -> {
                report.setStatus("ESCALATED");
                report.setAssignedTo("SUPER_ADMIN");
                report.setDetails((report.getDetails() != null ? report.getDetails() + " | " : "") + "Escalated: " + reason);
                report.setUpdatedAt(LocalDateTime.now());
                auditAdminAction(principal, job.getId(), job.getCompanyId(), "MODERATION_ESCALATED",
                        "Report escalated to Super Admin: " + reason, AuditSeverity.MEDIUM);
            }
            default -> throw new BadRequestException("Unrecognized moderation decision: " + request.getDecision());
        }

        moderationReportRepository.save(report);
        return mapToReportResponse(report);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getJobAuditLogs(Long jobId, UserPrincipal principal, Pageable pageable) {
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with ID: " + jobId));

        enforceJobInScope(job, principal);

        SuperAdminAuditLogService auditLogService = auditLogServiceProvider.getIfAvailable();
        if (auditLogService != null) {
            return auditLogService.getAuditLogsFiltered(
                    pageable.getPageNumber(), pageable.getPageSize(),
                    String.valueOf(jobId), null, null, null, null,
                    job.getCompanyId(), null, null, null
            );
        }
        return PageResponse.of(Page.empty(pageable));
    }

    private JobPostingStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return JobPostingStatus.ACTIVE;
        }
        try {
            return JobPostingStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return JobPostingStatus.ACTIVE;
        }
    }

    private AdminJobSummaryDto mapToSummaryDto(JobPosting job) {
        long reportCount = moderationReportRepository.countByTargetTypeAndTargetId("JOB", job.getId());
        boolean hasUnresolved = false;
        if (reportCount > 0) {
            List<ModerationReport> reports = moderationReportRepository.findByTargetTypeAndTargetIdOrderByCreatedAtDesc("JOB", job.getId());
            hasUnresolved = reports.stream().anyMatch(r -> "PENDING".equalsIgnoreCase(r.getStatus()) || "UNDER_REVIEW".equalsIgnoreCase(r.getStatus()));
        }

        return AdminJobSummaryDto.builder()
                .id(job.getId())
                .companyId(job.getCompanyId())
                .companyName(job.getCompany())
                .companyDomain(job.getCompanyDomain())
                .title(job.getTitle())
                .department(job.getDepartment())
                .location(job.getLocation())
                .employmentType(job.getEmploymentType())
                .experienceLevel(job.getExperienceLevel())
                .status(job.getStatus())
                .approvalStatus(job.getApprovalStatus())
                .applicationsCount(job.getApplicationsCount() != null ? job.getApplicationsCount() : 0)
                .viewsCount(job.getViewsCount() != null ? job.getViewsCount() : 0)
                .openingsCount(job.getOpeningsCount() != null ? job.getOpeningsCount() : 1)
                .assignedRecruiterId(job.getAssignedRecruiterId())
                .assignedRecruiterName(job.getAssignedRecruiterName())
                .assignedHiringManagerId(job.getAssignedHiringManagerId())
                .assignedHiringManagerName(job.getAssignedHiringManagerName())
                .publishedAt(job.getPublishedAt())
                .expiresAt(job.getExpiresAt())
                .closedAt(job.getClosedAt())
                .closeReason(job.getCloseReason())
                .createdAt(job.getCreatedAt())
                .updatedAt(job.getUpdatedAt())
                .version(job.getVersion())
                .reportCount(reportCount)
                .hasUnresolvedReports(hasUnresolved)
                .build();
    }

    private ModerationReportResponse mapToReportResponse(ModerationReport r) {
        return ModerationReportResponse.builder()
                .id(r.getReportCode())
                .numericId(r.getId())
                .type(r.getTargetType())
                .targetTitle(r.getTargetTitle())
                .targetEmail(r.getTargetEmail())
                .targetId(r.getTargetId())
                .reporter(r.getReporter())
                .reason(r.getReason())
                .details(r.getDetails())
                .evidence(r.getEvidence())
                .status(r.getStatus())
                .assignedTo(r.getAssignedTo())
                .ipAddress(r.getIpAddress())
                .userAgent(r.getUserAgent())
                .date(r.getCreatedAt() != null ? r.getCreatedAt().toString() : null)
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .build();
    }
}
