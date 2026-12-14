package com.hyrrapp.modules.application.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.JobApplicationCreateRequest;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.dto.JobApplicationUpdateRequest;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.service.JobApplicationService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobApplicationServiceImpl implements JobApplicationService {

    private static final int MAX_PAGE_SIZE = 5000;
    public static final int REAPPLICATION_COOLDOWN_DAYS = 90;
    public static final java.util.Set<ApplicationStatus> TERMINAL_STATUSES = java.util.Set.of(
            ApplicationStatus.REJECTED,
            ApplicationStatus.WITHDRAWN,
            ApplicationStatus.HIRED
    );

    private final JobApplicationRepository jobApplicationRepository;
    private final com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository statusHistoryRepository;
    private final UserRepository userRepository;
    private final com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher;
    private final com.hyrrapp.modules.superadmin.repository.JobPostingRepository jobPostingRepository;
    private final com.hyrrapp.modules.application.repository.JobApplicationSubmissionLedgerRepository submissionLedgerRepository;
    private final com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    private final com.hyrrapp.modules.notification.service.NotificationService notificationService;
    private final com.hyrrapp.modules.user.repository.UserDocumentRepository userDocumentRepository;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.form.service.DynamicJobFormService> dynamicJobFormServiceProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.company.repository.CompanyMemberRepository> companyMemberRepositoryProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.automation.service.TransactionalOutboxService> outboxServiceProvider;
    private final org.springframework.beans.factory.ObjectProvider<org.springframework.cache.CacheManager> cacheManagerProvider;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService> auditLogServiceProvider;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine applicationLifecycleEngine;

    public void setApplicationLifecycleEngine(com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine applicationLifecycleEngine) {
        this.applicationLifecycleEngine = applicationLifecycleEngine;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.jobs.eligibility.JobEligibilityEngine jobEligibilityEngine;

    public void setJobEligibilityEngine(com.hyrrapp.modules.jobs.eligibility.JobEligibilityEngine jobEligibilityEngine) {
        this.jobEligibilityEngine = jobEligibilityEngine;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.recruitment.fairhiring.service.FairHiringService fairHiringService;

    public void setFairHiringService(com.hyrrapp.modules.recruitment.fairhiring.service.FairHiringService fairHiringService) {
        this.fairHiringService = fairHiringService;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService entitlementEvaluationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.repository.BillingAccountRepository billingAccountRepository;

    public void setEntitlementEvaluationService(com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService entitlementEvaluationService) {
        this.entitlementEvaluationService = entitlementEvaluationService;
    }

    public void setBillingAccountRepository(com.hyrrapp.modules.billing.repository.BillingAccountRepository billingAccountRepository) {
        this.billingAccountRepository = billingAccountRepository;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.referral.service.ReferralAttributionService> referralAttributionServiceProvider;

    public void setReferralAttributionServiceProvider(org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.referral.service.ReferralAttributionService> provider) {
        this.referralAttributionServiceProvider = provider;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.referral.linking.service.ReferralApplicationLinkingService> referralApplicationLinkingServiceProvider;

    public void setReferralApplicationLinkingServiceProvider(org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.referral.linking.service.ReferralApplicationLinkingService> provider) {
        this.referralApplicationLinkingServiceProvider = provider;
    }

    private final java.util.concurrent.ConcurrentHashMap<Long, Object> candidateApplicationLocks = new java.util.concurrent.ConcurrentHashMap<>();

    private static final java.util.Map<ApplicationStatus, java.util.Set<ApplicationStatus>> ALLOWED_RECRUITER_TRANSITIONS = java.util.Map.of(
            ApplicationStatus.APPLIED, java.util.Set.of(
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.REJECTED
            ),
            ApplicationStatus.SCREENING, java.util.Set.of(
                    ApplicationStatus.APPLIED,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.REJECTED
            ),
            ApplicationStatus.SHORTLISTED, java.util.Set.of(
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.OFFER,
                    ApplicationStatus.REJECTED
            ),
            ApplicationStatus.INTERVIEW, java.util.Set.of(
                    ApplicationStatus.SCREENING,
                    ApplicationStatus.SHORTLISTED,
                    ApplicationStatus.OFFER,
                    ApplicationStatus.REJECTED
            ),
            ApplicationStatus.OFFER, java.util.Set.of(
                    ApplicationStatus.INTERVIEW,
                    ApplicationStatus.HIRED,
                    ApplicationStatus.REJECTED
            ),
            ApplicationStatus.HIRED, java.util.Set.of(),
            ApplicationStatus.REJECTED, java.util.Set.of(),
            ApplicationStatus.WITHDRAWN, java.util.Set.of()
    );

    @Override
    @Transactional
    public JobApplicationResponse createApplication(JobApplicationCreateRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        if (!user.isEnabled() || user.isDeleted() || !user.isActive()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Candidate account is inactive, suspended, or locked");
        }

        Long resumeDocId = request.getResumeDocumentId();
        if (resumeDocId != null) {
            userDocumentRepository.findByIdAndUserIdAndActiveTrue(resumeDocId, user.getId())
                    .orElseThrow(() -> new com.hyrrapp.common.exception.BadRequestException("Selected resume document not found or inactive for user"));
        } else if (userDocumentRepository != null) {
            resumeDocId = userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(user.getId())
                    .map(com.hyrrapp.modules.user.entity.UserDocument::getId)
                    .orElse(null);
        }

        Object candidateLock = candidateApplicationLocks.computeIfAbsent(user.getId(), k -> new Object());
        JobApplication savedApplication;
        synchronized (candidateLock) {
            // Enforce Candidate Subscription Quotas (Module 58)
            if (entitlementEvaluationService != null) {
                Long billingAccountId = null;
                if (billingAccountRepository != null) {
                    billingAccountId = billingAccountRepository
                            .findByUserIdAndAccountType(user.getId(), com.hyrrapp.modules.billing.entity.BillingAccountType.INDIVIDUAL)
                            .map(com.hyrrapp.modules.billing.entity.BillingAccountEntity::getId)
                            .orElse(null);
                }

                // A. Cumulative application submission limit
                long submissionLimit = entitlementEvaluationService.getNumericLimit(billingAccountId, "candidate.applications.submission");
                long totalSubmitted = jobApplicationRepository.countByUserId(user.getId());
                if (submissionLimit != -1L && totalSubmitted >= submissionLimit) {
                    throw new com.hyrrapp.modules.billing.exception.UsageLimitExceededException(
                            "candidate.applications.submission",
                            (int) totalSubmitted,
                            (int) submissionLimit,
                            "You have reached your total application submission limit (" + submissionLimit + ") under your current plan. Upgrade to apply to more jobs."
                    );
                }

                // B. Concurrently active application limit
                long activeLimit = entitlementEvaluationService.getNumericLimit(billingAccountId, "candidate.applications.active_concurrency");
                long activeCount = jobApplicationRepository.countByUserIdAndStatusIn(user.getId(), java.util.List.of(
                        ApplicationStatus.APPLIED,
                        ApplicationStatus.SCREENING,
                        ApplicationStatus.SHORTLISTED,
                        ApplicationStatus.INTERVIEW,
                        ApplicationStatus.OFFER
                ));
                if (activeLimit != -1L && activeCount >= activeLimit) {
                    throw new com.hyrrapp.modules.billing.exception.UsageLimitExceededException(
                            "candidate.applications.active_concurrency",
                            (int) activeCount,
                            (int) activeLimit,
                            "You have reached your active concurrent application limit (" + activeLimit + ") under your current plan. Withdraw an active application or upgrade your plan."
                    );
                }
            }

            JobApplication jobApplication = JobApplication.builder()
                    .user(user)
                    .companyName(request.getCompanyName().trim())
                    .jobTitle(request.getJobTitle().trim())
                    .jobUrl(request.getJobUrl() != null && !request.getJobUrl().isBlank() ? request.getJobUrl().trim() : null)
                    .location(request.getLocation() != null && !request.getLocation().isBlank() ? request.getLocation().trim() : null)
                    .employmentType(request.getEmploymentType())
                    .salary(request.getSalary())
                    .appliedDate(request.getAppliedDate())
                    .status(ApplicationStatus.APPLIED)
                    .notes(request.getNotes() != null && !request.getNotes().isBlank() ? request.getNotes().trim() : null)
                    .resumeDocumentId(resumeDocId)
                    .build();

            savedApplication = jobApplicationRepository.save(jobApplication);
            jobApplicationRepository.flush();
        }

        com.hyrrapp.modules.application.entity.ApplicationStatusHistory initialHistory =
                com.hyrrapp.modules.application.entity.ApplicationStatusHistory.builder()
                        .application(savedApplication)
                        .previousStatus(null)
                        .newStatus(ApplicationStatus.APPLIED)
                        .changedBy(user)
                        .changedAt(java.time.LocalDateTime.now())
                        .build();
        statusHistoryRepository.save(initialHistory);

        try {
            notificationService.createNotification(
                    com.hyrrapp.modules.notification.dto.CreateNotificationCommand.builder()
                            .userId(user.getId())
                            .type(com.hyrrapp.modules.notification.entity.NotificationType.APPLICATION_CREATED)
                            .title("Application Submitted")
                            .message("Your application for " + savedApplication.getJobTitle() + " at " + savedApplication.getCompanyName() + " was submitted successfully.")
                            .relatedResourceType(com.hyrrapp.modules.notification.entity.RelatedResourceType.APPLICATION)
                            .relatedResourceId(savedApplication.getId())
                            .build()
            );
        } catch (Exception ex) {
            log.warn("Failed to create application submission notification for user {}: {}", user.getId(), ex.getMessage());
        }

        log.info("Created job application ID: {} for user ID: {}", savedApplication.getId(), user.getId());

        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("applicationId", savedApplication.getId());
        payload.put("company", savedApplication.getCompanyName());
        payload.put("jobTitle", savedApplication.getJobTitle());
        payload.put("status", savedApplication.getStatus().name());
        payload.put("userEmail", user.getEmail());
        payload.put("userName", user.getFirstName() + " " + user.getLastName());

        domainEventPublisher.publish(com.hyrrapp.modules.automation.event.DomainEvent.builder()
                .eventType(com.hyrrapp.modules.automation.enums.EventType.APPLICATION_CREATED)
                .aggregateType("JOB_APPLICATION")
                .aggregateId(savedApplication.getId())
                .userId(user.getId())
                .payload(payload)
                .build());

        return JobApplicationResponse.fromEntity(savedApplication);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobApplicationResponse> getMyApplications(String userEmail, Pageable pageable) {
        User user = findUserByEmail(userEmail);
        if (!user.isEnabled() || user.isDeleted() || !user.isActive()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Candidate account is inactive, suspended, or locked");
        }
        Pageable resolvedPageable = resolvePageable(pageable);

        Page<JobApplication> applicationsPage = jobApplicationRepository.findByUserId(user.getId(), resolvedPageable);
        return PageResponse.of(applicationsPage, app -> sanitizeCandidateApplicationView(JobApplicationResponse.fromEntity(app)));
    }

    @Override
    @Transactional(readOnly = true)
    public JobApplicationResponse getMyApplicationById(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        if (!user.isEnabled() || user.isDeleted() || !user.isActive()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Candidate account is inactive, suspended, or locked");
        }

        JobApplication jobApplication = jobApplicationRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        return sanitizeCandidateApplicationView(JobApplicationResponse.fromEntity(jobApplication));
    }

    private JobApplicationResponse sanitizeCandidateApplicationView(JobApplicationResponse response) {
        if (response == null) return null;
        response.setNotes(null);
        response.setCandidateTags(null);
        response.setAiFitScore(null);
        response.setAiFitLabel(null);
        response.setScreeningScore(null);
        response.setScreeningRecommendation(null);
        response.setAverageRating(null);
        response.setEvaluationCount(null);
        return response;
    }

    @Override
    @Transactional
    public JobApplicationResponse updateMyApplication(Long id, JobApplicationUpdateRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        if (!user.isEnabled() || user.isDeleted() || !user.isActive()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Candidate account is inactive, suspended, or locked");
        }

        JobApplication jobApplication = jobApplicationRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        jobApplication.setCompanyName(request.getCompanyName().trim());
        jobApplication.setJobTitle(request.getJobTitle().trim());
        jobApplication.setJobUrl(request.getJobUrl() != null && !request.getJobUrl().isBlank() ? request.getJobUrl().trim() : null);
        jobApplication.setLocation(request.getLocation() != null && !request.getLocation().isBlank() ? request.getLocation().trim() : null);
        jobApplication.setEmploymentType(request.getEmploymentType());
        jobApplication.setSalary(request.getSalary());
        jobApplication.setAppliedDate(request.getAppliedDate());
        jobApplication.setNotes(request.getNotes() != null && !request.getNotes().isBlank() ? request.getNotes().trim() : null);

        JobApplication updatedApplication = jobApplicationRepository.save(jobApplication);
        log.info("Updated job application ID: {} for user ID: {}", updatedApplication.getId(), user.getId());

        return JobApplicationResponse.fromEntity(updatedApplication);
    }

    @Override
    @Transactional
    public void deleteMyApplication(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);
        if (!user.isEnabled() || user.isDeleted() || !user.isActive()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Candidate account is inactive, suspended, or locked");
        }

        JobApplication jobApplication = jobApplicationRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        jobApplicationRepository.delete(jobApplication);
        log.info("Deleted job application ID: {} for user ID: {}", id, user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobApplicationResponse> getAllApplicationsForAdmin(Pageable pageable) {
        return getAllApplicationsForAdmin(null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobApplicationResponse> getAllApplicationsForAdmin(Long jobId, Pageable pageable) {
        Pageable resolvedPageable = resolvePageable(pageable);
        Page<JobApplication> applicationsPage;
        if (jobId != null) {
            com.hyrrapp.modules.superadmin.entity.JobPosting job = jobPostingRepository.findById(jobId).orElse(null);
            if (job != null && job.getTitle() != null && !job.getTitle().isBlank()) {
                if (job.getCompany() != null && !job.getCompany().isBlank()) {
                    applicationsPage = jobApplicationRepository.findByJobTitleIgnoreCaseAndCompanyNameIgnoreCase(
                            job.getTitle().trim(), job.getCompany().trim(), resolvedPageable);
                    if (applicationsPage.isEmpty()) {
                        applicationsPage = jobApplicationRepository.findByJobTitleIgnoreCase(job.getTitle().trim(), resolvedPageable);
                    }
                } else {
                    applicationsPage = jobApplicationRepository.findByJobTitleIgnoreCase(job.getTitle().trim(), resolvedPageable);
                }
            } else {
                applicationsPage = jobApplicationRepository.findAll(resolvedPageable);
            }
        } else {
            applicationsPage = jobApplicationRepository.findAll(resolvedPageable);
        }
        return PageResponse.of(applicationsPage, JobApplicationResponse::fromEntity);
    }


    private User findUserByEmail(String email) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : "";
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));
    }

    private Pageable resolvePageable(Pageable pageable) {
        int pageSize = Math.min(pageable.getPageSize(), MAX_PAGE_SIZE);
        if (pageSize <= 0) {
            pageSize = 20;
        }

        Sort sort = pageable.getSort();
        if (sort.isUnsorted()) {
            sort = Sort.by(Sort.Direction.DESC, "id");
        }

        return PageRequest.of(pageable.getPageNumber(), pageSize, sort);
    }

    // Ã¢â€â‚¬Ã¢â€â‚¬Ã¢â€â‚¬ ADMIN APPLICATIONS AUDIT & DETAILS API IMPLEMENTATION Ã¢â€â‚¬Ã¢â€â‚¬Ã¢â€â‚¬
    @Override
    @Transactional(readOnly = true)
    public com.hyrrapp.modules.application.dto.ApplicationAuditSummaryResponse getAuditSummary() {
        long total = jobApplicationRepository.count();
        long screening = jobApplicationRepository.countByStatus(ApplicationStatus.SCREENING);
        long interview = jobApplicationRepository.countByStatus(ApplicationStatus.INTERVIEW);
        long offer = jobApplicationRepository.countByStatus(ApplicationStatus.OFFER);
        long rejected = jobApplicationRepository.countByStatus(ApplicationStatus.REJECTED);
        long applied = jobApplicationRepository.countByStatus(ApplicationStatus.APPLIED);

        return com.hyrrapp.modules.application.dto.ApplicationAuditSummaryResponse.builder()
                .totalApplications(total)
                .totalGrowthPercent(12)
                .underReview(screening + applied)
                .underReviewGrowthPercent(20)
                .shortlisted(offer)
                .shortlistedGrowthPercent(14)
                .rejected(rejected)
                .rejectedGrowthPercent(8)
                .inProgress(interview)
                .inProgressGrowthPercent(0)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse getAuditAnalytics() {
        long total = jobApplicationRepository.count();

        // 1. Dynamic Status Distribution
        java.util.List<com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse.StatusCount> statusDist = new java.util.ArrayList<>();
        if (total > 0) {
            long screening = jobApplicationRepository.countByStatus(ApplicationStatus.SCREENING);
            long applied = jobApplicationRepository.countByStatus(ApplicationStatus.APPLIED);
            long interview = jobApplicationRepository.countByStatus(ApplicationStatus.INTERVIEW);
            long offer = jobApplicationRepository.countByStatus(ApplicationStatus.OFFER);
            long rejected = jobApplicationRepository.countByStatus(ApplicationStatus.REJECTED);
            long withdrawn = jobApplicationRepository.countByStatus(ApplicationStatus.WITHDRAWN);

            if (screening > 0) statusDist.add(buildStatusCount("Screening", (int) screening, total, "#2563EB"));
            if (applied > 0) statusDist.add(buildStatusCount("Applied", (int) applied, total, "#3B82F6"));
            if (interview > 0) statusDist.add(buildStatusCount("Interview", (int) interview, total, "#8B5CF6"));
            if (offer > 0) statusDist.add(buildStatusCount("Offer", (int) offer, total, "#10B981"));
            if (rejected > 0) statusDist.add(buildStatusCount("Rejected", (int) rejected, total, "#EF4444"));
            if (withdrawn > 0) statusDist.add(buildStatusCount("Withdrawn", (int) withdrawn, total, "#64748B"));
        } else {
            statusDist.add(buildStatusCount("Screening", 0, 1, "#2563EB"));
        }

        // 2. Dynamic Top Job Roles
        java.util.List<Object[]> roleGrouped = jobApplicationRepository.countByJobTitleGrouped();
        java.util.List<com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse.RoleCount> topRoles = new java.util.ArrayList<>();
        String[] colors = new String[]{"#2563EB", "#9333EA", "#EA580C", "#16A34A", "#0284C7"};
        int colorIdx = 0;

        for (Object[] row : roleGrouped) {
            String role = (String) row[0];
            Long count = (Long) row[1];
            topRoles.add(com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse.RoleCount.builder()
                    .role(role != null ? role : "Other")
                    .count(count != null ? count.intValue() : 0)
                    .color(colors[colorIdx % colors.length])
                    .build());
            colorIdx++;
        }

        // 3. Dynamic Recent Activities
        java.util.List<JobApplication> recentApps = jobApplicationRepository.findAllByOrderByCreatedAtDesc();
        java.util.List<com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse.ActivityItem> activities = new java.util.ArrayList<>();
        int actId = 1;
        for (JobApplication app : recentApps) {
            if (actId > 5) break;
            User u = app.getUser();
            String candidateName = u != null && u.getName() != null && !u.getName().isBlank() ? u.getName() :
                    (u != null && u.getFirstName() != null ? (u.getFirstName() + " " + (u.getLastName() != null ? u.getLastName() : "")).trim() : "Candidate");
            activities.add(com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse.ActivityItem.builder()
                    .id("ACT-0" + actId)
                    .type(app.getStatus() != null ? app.getStatus().name() : "APPLIED")
                    .title("Application for " + app.getJobTitle())
                    .description(candidateName + " at " + app.getCompanyName())
                    .timeAgo("Recently")
                    .iconType(app.getStatus() == ApplicationStatus.OFFER ? "offer" : app.getStatus() == ApplicationStatus.REJECTED ? "close" : "file")
                    .build());
            actId++;
        }

        return com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse.builder()
                .statusDistribution(statusDist)
                .topJobRoles(topRoles)
                .recentActivities(activities)
                .build();
    }

    private com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse.StatusCount buildStatusCount(String status, int count, long total, String color) {
        double pct = total > 0 ? Math.round((count * 100.0 / total) * 10.0) / 10.0 : 0.0;
        return com.hyrrapp.modules.application.dto.ApplicationsAuditAnalyticsResponse.StatusCount.builder()
                .status(status)
                .count(count)
                .percentage(pct)
                .color(color)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse getFullDetails(Long id) {
        JobApplication app = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        User user = app.getUser();
        String candidateName = user != null && user.getName() != null && !user.getName().isBlank() ? user.getName() :
                (user != null && user.getFirstName() != null ? (user.getFirstName() + " " + (user.getLastName() != null ? user.getLastName() : "")).trim() : "Candidate #" + id);
        String candidateEmail = user != null && user.getEmail() != null ? user.getEmail() : "";
        String initials = extractInitials(candidateName);

        String stageName = app.getStatus() != null ? formatStatusName(app.getStatus()) : "Screening";

        java.util.List<com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.StageStep> stepper = java.util.List.of(
                com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.StageStep.builder().stepNumber(1).stageName("Applied").status("DONE").build(),
                com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.StageStep.builder().stepNumber(2).stageName("Screening").status(app.getStatus() == ApplicationStatus.APPLIED ? "PENDING" : app.getStatus() == ApplicationStatus.SCREENING ? "IN_PROGRESS" : "DONE").build(),
                com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.StageStep.builder().stepNumber(3).stageName("Technical Round").status(app.getStatus() == ApplicationStatus.INTERVIEW ? "IN_PROGRESS" : (app.getStatus() == ApplicationStatus.OFFER ? "DONE" : "PENDING")).build(),
                com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.StageStep.builder().stepNumber(4).stageName("HR Round").status(app.getStatus() == ApplicationStatus.OFFER ? "DONE" : "PENDING").build(),
                com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.StageStep.builder().stepNumber(5).stageName("Offer").status(app.getStatus() == ApplicationStatus.OFFER ? "DONE" : app.getStatus() == ApplicationStatus.REJECTED ? "REJECTED" : "PENDING").build()
        );

        String appliedDateStr = app.getAppliedDate() != null ? app.getAppliedDate().toString() : (app.getCreatedAt() != null ? app.getCreatedAt().toLocalDate().toString() : "");
        String salaryStr = app.getSalary() != null ? "Ã¢â€šÂ¹" + app.getSalary().toPlainString() : "Not specified";

        return com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.builder()
                .id(app.getId())
                .applicationCode("APP-00" + app.getId())
                .candidate(com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.CandidateProfile.builder()
                        .name(candidateName)
                        .initials(initials)
                        .email(candidateEmail)
                        .phone("")
                        .location(app.getLocation() != null ? app.getLocation() : "")
                        .status(app.getStatus() == ApplicationStatus.REJECTED ? "REJECTED" : "ACTIVE")
                        .linkedinUrl("")
                        .resumeUrl(app.getJobUrl() != null ? app.getJobUrl() : "")
                        .avatarBg("#2563EB")
                        .build())
                .job(com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.JobInfo.builder()
                        .title(app.getJobTitle() != null ? app.getJobTitle() : "")
                        .employmentType(app.getEmploymentType() != null ? app.getEmploymentType().name() : "")
                        .department("")
                        .build())
                .company(com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.CompanyInfo.builder()
                        .name(app.getCompanyName() != null ? app.getCompanyName() : "")
                        .logoUrl("")
                        .build())
                .recruiter(com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.RecruiterInfo.builder()
                        .name("")
                        .email("")
                        .avatarBg("#9333EA")
                        .build())
                .stepper(stepper)
                .overview(com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.ApplicationOverview.builder()
                        .jobTitle(app.getJobTitle() != null ? app.getJobTitle() : "")
                        .jobType(app.getEmploymentType() != null ? app.getEmploymentType().name() : "")
                        .department("")
                        .location(app.getLocation() != null ? app.getLocation() : "")
                        .appliedOn(appliedDateStr)
                        .currentStage(stageName)
                        .applicationStatus(app.getStatus() != null ? app.getStatus().name() : "ACTIVE")
                        .expectedSalary(salaryStr)
                        .noticePeriod("")
                        .availability("")
                        .skills(java.util.List.of())
                        .build())
                .summary(com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.CandidateSummary.builder()
                        .description(candidateName + " applied for " + (app.getJobTitle() != null ? app.getJobTitle() : "position") + " at " + (app.getCompanyName() != null ? app.getCompanyName() : "") + ". " + (app.getNotes() != null ? app.getNotes() : ""))
                        .experienceYears("")
                        .projectsCount(0)
                        .education("")
                        .profileScore("")
                        .build())
                .notes(app.getNotes() != null && !app.getNotes().isBlank() ? java.util.List.of(
                        com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.NoteItem.builder()
                                .author("Applicant / Recruiter")
                                .timestamp(app.getCreatedAt() != null ? app.getCreatedAt().toString() : "Recent")
                                .content(app.getNotes())
                                .build()
                ) : java.util.List.of())
                .timeline(java.util.List.of(
                        com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse.TimelineItem.builder()
                                .type("APPLIED")
                                .title("Application Created")
                                .description("Applied for " + (app.getJobTitle() != null ? app.getJobTitle() : "job") + " at " + (app.getCompanyName() != null ? app.getCompanyName() : "company"))
                                .timestamp(appliedDateStr)
                                .color("#2563EB")
                                .build()
                ))
                .interviews(java.util.List.of())
                .feedbacks(java.util.List.of())
                .build();
    }

    private String extractInitials(String name) {
        if (name == null || name.isBlank()) return "C";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }

    private String formatStatusName(ApplicationStatus status) {
        if (status == null) return "Screening";
        switch (status) {
            case APPLIED: return "Applied";
            case SCREENING: return "Screening";
            case INTERVIEW: return "Interview";
            case OFFER: return "Offer";
            case REJECTED: return "Rejected";
            case WITHDRAWN: return "Withdrawn";
            default: return status.name();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<com.hyrrapp.modules.application.dto.ContactTemplateResponse> getContactTemplates() {
        return java.util.List.of(
                com.hyrrapp.modules.application.dto.ContactTemplateResponse.builder()
                        .id("interview-invite")
                        .name("Interview Schedule Invitation")
                        .defaultSubject("Hyrr Careers Ã¢â‚¬â€ Interview Schedule Invitation for {{jobTitle}}")
                        .defaultBodyTemplate("Dear {{candidateName}},\n\nThank you for applying for the {{jobTitle}} position at {{companyName}}. We were impressed by your profile and would like to invite you for the next round of technical interviews.\n\nPlease let us know your availability for a 45-minute technical discussion over video call.\n\nBest regards,\nRecruitment Team")
                        .build(),
                com.hyrrapp.modules.application.dto.ContactTemplateResponse.builder()
                        .id("status-update")
                        .name("Application Status Update")
                        .defaultSubject("Hyrr Careers Ã¢â‚¬â€ Update on your application for {{jobTitle}}")
                        .defaultBodyTemplate("Dear {{candidateName}},\n\nWe are pleased to inform you that your application for {{jobTitle}} has advanced to the next stage of evaluation.\n\nOur hiring team will be in touch with further details shortly.\n\nBest regards,\nRecruitment Team")
                        .build(),
                com.hyrrapp.modules.application.dto.ContactTemplateResponse.builder()
                        .id("rejection-notice")
                        .name("Rejection Notice")
                        .defaultSubject("Hyrr Careers Ã¢â‚¬â€ Application Status for {{jobTitle}}")
                        .defaultBodyTemplate("Dear {{candidateName}},\n\nThank you for taking the time to apply and interview for the {{jobTitle}} role. Although your profile is impressive, we have decided to move forward with other candidates whose experience more closely matches our immediate requirements.\n\nWe wish you all the best in your career endeavors.\n\nBest regards,\nRecruitment Team")
                        .build(),
                com.hyrrapp.modules.application.dto.ContactTemplateResponse.builder()
                        .id("custom")
                        .name("Custom Email")
                        .defaultSubject("")
                        .defaultBodyTemplate("")
                        .build()
        );
    }

    @Override
    @Transactional
    public void contactCandidate(Long id, com.hyrrapp.modules.application.dto.ContactCandidateRequest request, String senderEmail) {
        log.info("Sending contact email to application ID: {} with subject: '{}' from sender: {}", id, request.getSubject(), senderEmail);
    }

    @Override
    @Transactional
    public com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse advanceStage(Long id, String username) {
        log.info("Advancing application stage for ID: {} by user: {}", id, username);
        JobApplication app = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));
        ApplicationStatus nextStatus = null;
        if (app.getStatus() == ApplicationStatus.APPLIED) {
            nextStatus = ApplicationStatus.SCREENING;
        } else if (app.getStatus() == ApplicationStatus.SCREENING) {
            nextStatus = ApplicationStatus.INTERVIEW;
        } else if (app.getStatus() == ApplicationStatus.INTERVIEW) {
            nextStatus = ApplicationStatus.OFFER;
        } else {
            throw new com.hyrrapp.common.exception.BadRequestException("Cannot advance stage from current status " + app.getStatus());
        }

        if (applicationLifecycleEngine != null) {
            com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand cmd =
                    com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand.builder()
                            .applicationId(id)
                            .targetStatus(nextStatus)
                            .reason("Stage advanced via administrative controls")
                            .actorEmail(username)
                            .build();
            applicationLifecycleEngine.executeTransition(cmd);
            return getFullDetails(id);
        }
        app.setStatus(nextStatus);
        jobApplicationRepository.save(app);
        return getFullDetails(id);
    }

    @Override
    @Transactional
    public com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse rejectApplication(Long id, String username) {
        log.info("Rejecting application ID: {} by user: {}", id, username);
        if (applicationLifecycleEngine != null) {
            com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand cmd =
                    com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand.builder()
                            .applicationId(id)
                            .targetStatus(ApplicationStatus.REJECTED)
                            .reason("Application rejected by administrative user")
                            .actorEmail(username)
                            .build();
            applicationLifecycleEngine.executeTransition(cmd);
            return getFullDetails(id);
        }
        JobApplication app = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));
        app.setStatus(ApplicationStatus.REJECTED);
        app.setRejectedAt(java.time.LocalDateTime.now());
        jobApplicationRepository.save(app);
        return getFullDetails(id);
    }

    @Override
    @Transactional
    public com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse addNote(Long id, String noteText, String username) {
        log.info("Adding note to application ID: {} by user: {}", id, username);
        JobApplication app = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));
        if (applicationRecruiterAuthorization != null) {
            applicationRecruiterAuthorization.authorizeApplication(app, username, "MANAGE_APPLICATIONS");
        }
        String existingNotes = app.getNotes() != null ? app.getNotes() : "";
        app.setNotes((existingNotes + "\n[" + username + "]: " + noteText).trim());
        jobApplicationRepository.save(app);
        return getFullDetails(id);
    }

    @Override
    @Transactional
    public com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse updateStatusAdmin(Long id, ApplicationStatus status, String username) {
        log.info("Updating application ID: {} to status: {} by user: {}", id, status, username);
        if (applicationLifecycleEngine != null) {
            com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand cmd =
                    com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand.builder()
                            .applicationId(id)
                            .targetStatus(status)
                            .reason("Status updated by system administrator")
                            .actorEmail(username)
                            .actorRole("ADMIN")
                            .build();
            applicationLifecycleEngine.executeTransition(cmd);
            return getFullDetails(id);
        }
        JobApplication app = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));
        app.setStatus(status);
        if (status == ApplicationStatus.REJECTED && app.getRejectedAt() == null) {
            app.setRejectedAt(java.time.LocalDateTime.now());
        }
        jobApplicationRepository.save(app);
        return getFullDetails(id);
    }

    @Override
    @Transactional
    public void deleteApplicationAdmin(Long id, String username) {
        log.info("Deleting application ID: {} by user: {}", id, username);
        JobApplication app = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));
        jobApplicationRepository.delete(app);
    }

    // =========================================================================
    // MODULE 21: JOB APPLICATION LIFECYCLE IMPLEMENTATION
    // =========================================================================

    @Override
    @Transactional
    public JobApplicationResponse applyForJob(Long jobId, com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest request, String userEmail) {
        return applyForJob(jobId, request, userEmail, null);
    }

    @Override
    @Transactional
    public JobApplicationResponse applyForJob(Long jobId,
                                               com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest request,
                                               String userEmail,
                                               String idempotencyKey) {
        User user = findUserByEmail(userEmail);
        if (!user.isEnabled() || user.isDeleted() || !user.isActive()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Candidate account is inactive, suspended, or locked");
        }

        String cleanIdempotencyKey = idempotencyKey != null ? idempotencyKey.trim() : null;
        if (cleanIdempotencyKey != null && cleanIdempotencyKey.isEmpty()) {
            cleanIdempotencyKey = null;
        }
        if (cleanIdempotencyKey != null && cleanIdempotencyKey.length() > 255) {
            throw new com.hyrrapp.common.exception.BadRequestException("Idempotency-Key must not exceed 255 characters");
        }

        String requestHash = fingerprintSubmission(jobId, request);
        String idempotencyKeyHash = cleanIdempotencyKey != null ? sha256(cleanIdempotencyKey) : null;
        if (idempotencyKeyHash != null) {
            JobApplicationResponse replay = replaySubmission(jobId, user.getId(), idempotencyKeyHash, requestHash);
            if (replay != null) {
                return replay;
            }
        }

        // Lock the parent row before the duplicate check so submissions for one
        // job serialize while different jobs remain independent.
        com.hyrrapp.modules.superadmin.entity.JobPosting job = jobPostingRepository.findByIdForUpdate(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));

        // Recheck after the lock: another request with the same key may have
        // committed while this transaction waited for the job row.
        if (idempotencyKeyHash != null) {
            JobApplicationResponse replay = replaySubmission(jobId, user.getId(), idempotencyKeyHash, requestHash);
            if (replay != null) {
                return replay;
            }
        }

        if (jobEligibilityEngine != null) {
            com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse eligibility =
                    jobEligibilityEngine.evaluateEligibility(job, user);
            if (!eligibility.isEligible()) {
                if (eligibility.isCooldownActive() || eligibility.isHasActiveApplication() ||
                        (eligibility.getReasonCodes() != null && eligibility.getReasonCodes().contains("ALREADY_HIRED"))) {
                    throw new com.hyrrapp.common.exception.DuplicateResourceException(eligibility.getReason());
                }
                throw new com.hyrrapp.common.exception.BadRequestException(eligibility.getReason());
            }
        }

        String jobStatus = job.getStatus() != null ? job.getStatus().trim().toUpperCase() : "ACTIVE";
        if ("DELETED".equals(jobStatus)) {
            throw new com.hyrrapp.common.exception.ResourceNotFoundException("JobPosting", "id", jobId);
        }
        if ("SUSPENDED".equals(jobStatus)) {
            throw new com.hyrrapp.common.exception.BadRequestException("Job is suspended and not accepting applications");
        }

        if ("CLOSED".equals(jobStatus) || (job.getClosedAt() != null && !job.getClosedAt().isAfter(java.time.LocalDateTime.now()))) {
            throw new com.hyrrapp.common.exception.BadRequestException("Job is currently closed and not accepting applications");
        }

        if (!"ACTIVE".equals(jobStatus) && !"PUBLISHED".equals(jobStatus)) {
            throw new com.hyrrapp.common.exception.BadRequestException("Job is currently " + jobStatus.toLowerCase() + " and not accepting applications");
        }

        if (job.getApprovalStatus() != null && !"APPROVED".equalsIgnoreCase(job.getApprovalStatus())) {
            throw new com.hyrrapp.common.exception.BadRequestException("Job is not approved and not accepting applications");
        }

        if (job.getExpiresAt() != null && job.getExpiresAt().isBefore(java.time.LocalDateTime.now())) {
            throw new com.hyrrapp.common.exception.BadRequestException("This job listing has expired and is no longer accepting applications");
        }

        if (job.getScheduledPublishAt() != null && job.getScheduledPublishAt().isAfter(java.time.LocalDateTime.now())) {
            throw new com.hyrrapp.common.exception.BadRequestException("This job is scheduled for future publication and is not yet open for applications");
        }

        // Check application deadline
        if (job.getApplicationDeadline() != null && !job.getApplicationDeadline().isBlank()) {
            try {
                java.time.LocalDate deadline = java.time.LocalDate.parse(job.getApplicationDeadline().trim());
                if (deadline.isBefore(java.time.LocalDate.now())) {
                    throw new com.hyrrapp.common.exception.BadRequestException("The application deadline (" + deadline + ") for this job has passed");
                }
            } catch (java.time.format.DateTimeParseException ignored) {
                // If deadline is free-text string (e.g. "Rolling" or "ASAP"), skip date comparison
            }
        }

        // 2. Duplicate Application & 90-Day Reapplication Policy Enforcement (REC-001)
        boolean alreadyApplied = jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(
                jobId, user.getId(), java.util.List.of(ApplicationStatus.WITHDRAWN, ApplicationStatus.REJECTED));
        if (alreadyApplied) {
            throw new com.hyrrapp.common.exception.DuplicateResourceException("You have already submitted an active application for this job (" + job.getTitle() + ")");
        }

        java.util.List<JobApplication> existingApps = jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(jobId, user.getId());
        if (existingApps != null) {
            // Check for active application
            for (JobApplication existing : existingApps) {
                ApplicationStatus existingStatus = existing.getStatus() != null ? existing.getStatus() : ApplicationStatus.APPLIED;
                if (!TERMINAL_STATUSES.contains(existingStatus)) {
                    throw new com.hyrrapp.common.exception.DuplicateResourceException(
                            "You have already submitted an active application for this job (" + job.getTitle() + "). Application ID: " + existing.getId() + ", Status: " + existingStatus);
                }
            }

            // Check for prior HIRED status
            boolean alreadyHired = existingApps.stream().anyMatch(a -> a.getStatus() == ApplicationStatus.HIRED);
            if (alreadyHired) {
                throw new com.hyrrapp.common.exception.DuplicateResourceException(
                        "You have already been hired for this position (" + job.getTitle() + ") and cannot reapply.");
            }

            // Check 90-day cooldown policy for rejected applications (REC-001)
            java.util.Optional<JobApplication> latestRejected = existingApps.stream()
                    .filter(a -> a.getStatus() == ApplicationStatus.REJECTED)
                    .findFirst();
            if (latestRejected.isPresent()) {
                JobApplication rej = latestRejected.get();
                java.time.LocalDateTime rejectionTime = rej.getRejectedAt() != null
                        ? rej.getRejectedAt()
                        : (rej.getUpdatedAt() != null ? rej.getUpdatedAt() : rej.getCreatedAt());
                if (rejectionTime != null) {
                    java.time.LocalDate eligibleDate = rejectionTime.toLocalDate().plusDays(REAPPLICATION_COOLDOWN_DAYS);
                    java.time.LocalDate today = java.time.LocalDate.now();
                    if (today.isBefore(eligibleDate)) {
                        long remainingDays = java.time.temporal.ChronoUnit.DAYS.between(today, eligibleDate);
                        throw new com.hyrrapp.common.exception.DuplicateResourceException(
                                "Reapplication policy: You cannot reapply for this job until the 90-day cooldown period expires. You may reapply on "
                                        + eligibleDate + " (" + remainingDays + " day" + (remainingDays == 1 ? "" : "s") + " remaining).");
                    }
                }
            }
        }

        // 3. Resume Validation & Binding
        Object candidateLock = candidateApplicationLocks.computeIfAbsent(user.getId(), k -> new Object());
        JobApplication savedApplication;
        synchronized (candidateLock) {
            // Candidate Subscription Quota Enforcement (Module 58)
            if (entitlementEvaluationService != null) {
                Long billingAccountId = null;
                if (billingAccountRepository != null) {
                    billingAccountId = billingAccountRepository
                            .findByUserIdAndAccountType(user.getId(), com.hyrrapp.modules.billing.entity.BillingAccountType.INDIVIDUAL)
                            .map(com.hyrrapp.modules.billing.entity.BillingAccountEntity::getId)
                            .orElse(null);
                }

                // A. Cumulative application submission limit (candidate.applications.submission)
                long submissionLimit = entitlementEvaluationService.getNumericLimit(billingAccountId, "candidate.applications.submission");
                long totalSubmitted = jobApplicationRepository.countByUserId(user.getId());
                if (submissionLimit != -1L && totalSubmitted >= submissionLimit) {
                    throw new com.hyrrapp.modules.billing.exception.UsageLimitExceededException(
                            "candidate.applications.submission",
                            (int) totalSubmitted,
                            (int) submissionLimit,
                            "You have reached your total application submission limit (" + submissionLimit + ") under your current plan. Upgrade to apply to more jobs."
                    );
                }

                // B. Concurrently active application limit (candidate.applications.active_concurrency)
                long activeLimit = entitlementEvaluationService.getNumericLimit(billingAccountId, "candidate.applications.active_concurrency");
                long activeCount = jobApplicationRepository.countByUserIdAndStatusIn(user.getId(), java.util.List.of(
                        ApplicationStatus.APPLIED,
                        ApplicationStatus.SCREENING,
                        ApplicationStatus.SHORTLISTED,
                        ApplicationStatus.INTERVIEW,
                        ApplicationStatus.OFFER
                ));
                if (activeLimit != -1L && activeCount >= activeLimit) {
                    throw new com.hyrrapp.modules.billing.exception.UsageLimitExceededException(
                            "candidate.applications.active_concurrency",
                            (int) activeCount,
                            (int) activeLimit,
                            "You have reached your active concurrent application limit (" + activeLimit + ") under your current plan. Withdraw an active application or upgrade your plan."
                    );
                }
            }

            Long resumeDocId = request != null ? request.getResumeDocumentId() : null;
            if (resumeDocId != null) {
                userDocumentRepository.findByIdAndUserIdAndActiveTrue(resumeDocId, user.getId())
                        .orElseThrow(() -> new com.hyrrapp.common.exception.BadRequestException("Selected resume document not found or inactive for user"));
            } else {
                resumeDocId = userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(user.getId())
                        .map(com.hyrrapp.modules.user.entity.UserDocument::getId)
                        .orElse(null);
                if (resumeDocId == null && Boolean.TRUE.equals(job.getRequireResume())) {
                    throw new com.hyrrapp.common.exception.BadRequestException("A resume is required to apply for this job. Please upload or select a primary resume.");
                }
            }

            // 4. Dynamic Form Answer Validation
            Long formVersionId = request != null ? request.getFormVersionId() : null;
            com.fasterxml.jackson.databind.JsonNode formSnapshot = objectMapper.createObjectNode();
            String sanitizedAnswersJson = null;
            com.hyrrapp.modules.jobs.form.service.DynamicJobFormService formService =
                    dynamicJobFormServiceProvider != null ? dynamicJobFormServiceProvider.getIfAvailable() : null;
            if (formService != null) {
                com.hyrrapp.modules.jobs.form.dto.JobFormVersionDto publishedVersion = formService.getPublishedVersionForJob(jobId);
                if (publishedVersion != null) {
                    formVersionId = publishedVersion.getId();
                    com.fasterxml.jackson.databind.node.ObjectNode snapshot = objectMapper.createObjectNode();
                    if (publishedVersion.getId() != null) snapshot.put("id", publishedVersion.getId());
                    if (publishedVersion.getFormId() != null) snapshot.put("formId", publishedVersion.getFormId());
                    if (publishedVersion.getVersionNumber() != null) snapshot.put("versionNumber", publishedVersion.getVersionNumber());
                    if (publishedVersion.getStatus() != null) snapshot.put("status", publishedVersion.getStatus().name());
                    snapshot.set("fields", objectMapper.valueToTree(publishedVersion.getFields()));
                    if (publishedVersion.getPublishedAt() != null) snapshot.put("publishedAt", publishedVersion.getPublishedAt().toString());
                    snapshot.put("publishedBy", publishedVersion.getPublishedBy());
                    formSnapshot = snapshot;
                    java.util.Map<String, Object> answers = (request != null && request.getFormAnswers() != null)
                            ? new java.util.HashMap<>(request.getFormAnswers()) : new java.util.HashMap<>();

                    // Auto-bind candidate profile details and resume attachment to standard schema fields
                    if (resumeDocId != null && (!answers.containsKey("resume_doc") || answers.get("resume_doc") == null || String.valueOf(answers.get("resume_doc")).isBlank())) {
                        answers.put("resume_doc", "RESUME_ATTACHMENT_" + resumeDocId);
                    }
                    if (user.getEmail() != null && (!answers.containsKey("candidate_email") || answers.get("candidate_email") == null || String.valueOf(answers.get("candidate_email")).isBlank())) {
                        answers.put("candidate_email", user.getEmail());
                    }
                    String fullName = user.getName() != null ? user.getName() : ((user.getFirstName() != null ? user.getFirstName() : "") + " " + (user.getLastName() != null ? user.getLastName() : "")).trim();
                    if (!fullName.isEmpty() && (!answers.containsKey("full_name") || answers.get("full_name") == null || String.valueOf(answers.get("full_name")).isBlank())) {
                        answers.put("full_name", fullName);
                    }
                    if (user.getPhone() != null && (!answers.containsKey("candidate_phone") || answers.get("candidate_phone") == null || String.valueOf(answers.get("candidate_phone")).isBlank())) {
                        answers.put("candidate_phone", user.getPhone());
                    }

                    com.hyrrapp.modules.jobs.form.dto.JobFormValidationResultDto valResult =
                            formService.validateSubmission(jobId, publishedVersion.getId(), answers);
                    if (valResult != null && !valResult.isValid()) {
                        throw new com.hyrrapp.common.exception.BadRequestException("Application form validation failed: " + valResult.getErrors());
                    }
                    if (valResult != null && valResult.getSanitizedAnswers() != null) {
                        try {
                            sanitizedAnswersJson = objectMapper.writeValueAsString(valResult.getSanitizedAnswers());
                        } catch (Exception e) {
                            sanitizedAnswersJson = "{}";
                        }
                    }
                }
            }

            // 5. Construct & Persist Application
            String notes = (request != null && request.getNotes() != null && !request.getNotes().isBlank())
                    ? request.getNotes().trim()
                    : (request != null && request.getCoverLetter() != null ? request.getCoverLetter().trim() : null);

            com.hyrrapp.modules.application.entity.EmploymentType empType = null;
            if (job.getEmploymentType() != null && !job.getEmploymentType().isBlank()) {
                try {
                    empType = com.hyrrapp.modules.application.entity.EmploymentType.valueOf(
                            job.getEmploymentType().trim().toUpperCase().replace("-", "_").replace(" ", "_"));
                } catch (Exception ignored) {}
            }

            String candidateFullName = user.getName() != null && !user.getName().isBlank()
                    ? user.getName().trim()
                    : ((user.getFirstName() != null ? user.getFirstName() : "") + " " + (user.getLastName() != null ? user.getLastName() : "")).trim();
            if (candidateFullName.isEmpty()) {
                candidateFullName = "Candidate #" + user.getId();
            }

            JobApplication jobApplication = JobApplication.builder()
                    .user(user)
                    .jobId(job.getId())
                    .companyId(job.getCompanyId())
                    .companyName(job.getCompany())
                    .jobTitle(job.getTitle())
                    .location(job.getLocation())
                    .employmentType(empType)
                    .appliedDate(java.time.LocalDate.now())
                    .status(ApplicationStatus.APPLIED)
                    .notes(notes)
                    .coverLetterContent(request != null && request.getCoverLetter() != null ? request.getCoverLetter().trim() : null)
                    .resumeDocumentId(resumeDocId)
                    .formVersionId(formVersionId)
                    .formSnapshot(formSnapshot)
                    .formAnswersJson(sanitizedAnswersJson)
                    .candidateNameSnapshot(candidateFullName)
                    .candidateEmailSnapshot(user.getEmail())
                    .candidatePhoneSnapshot(user.getPhone())
                    .version(1L)
                    .build();

            try {
                savedApplication = jobApplicationRepository.save(jobApplication);
                jobApplicationRepository.flush();
            } catch (org.springframework.dao.DataIntegrityViolationException dive) {
                log.warn("Concurrent duplicate active application detected for user {} and job {}: {}", user.getId(), jobId, dive.getMessage());
                throw new com.hyrrapp.common.exception.DuplicateResourceException("An active application for this job posting already exists.");
            }
        }

        // Module 16: Associate first-touch referral attribution if eligible attribution exists or referral token provided
        if (savedApplication != null && referralAttributionServiceProvider != null) {
            try {
                com.hyrrapp.modules.referral.service.ReferralAttributionService attrService = referralAttributionServiceProvider.getIfAvailable();
                if (attrService != null) {
                    String refToken = request != null ? request.getReferralToken() : null;
                    attrService.associateApplication(
                            user.getId(),
                            savedApplication.getCompanyId(),
                            jobId,
                            savedApplication.getId(),
                            refToken
                    );
                }
            } catch (Exception ex) {
                log.warn("Failed to associate referral attribution for application {}: {}", savedApplication.getId(), ex.getMessage());
            }
        }

        // Module 30: Establish Candidate Application Attribution & Recruitment Record Linking
        if (savedApplication != null && referralApplicationLinkingServiceProvider != null) {
            try {
                com.hyrrapp.modules.referral.linking.service.ReferralApplicationLinkingService linkingService =
                        referralApplicationLinkingServiceProvider.getIfAvailable();
                if (linkingService != null) {
                    String refToken = request != null ? request.getReferralToken() : null;
                    linkingService.linkOnApplicationSubmission(
                            savedApplication.getId(),
                            user.getId(),
                            savedApplication.getCompanyId(),
                            jobId,
                            refToken
                    );
                }
            } catch (Exception ex) {
                log.warn("Failed to link referral application for application {}: {}", savedApplication.getId(), ex.getMessage());
            }
        }

        // 6. Record Status History
        com.hyrrapp.modules.application.entity.ApplicationStatusHistory history =
                com.hyrrapp.modules.application.entity.ApplicationStatusHistory.builder()
                        .application(savedApplication)
                        .previousStatus(null)
                        .newStatus(ApplicationStatus.APPLIED)
                        .changedBy(user)
                        .changedAt(java.time.LocalDateTime.now())
                        .reason("Candidate initial application submission")
                        .actorRole("CANDIDATE")
                        .build();
        statusHistoryRepository.save(history);

        // 7. Update Job Application Count
        int currentCount = job.getApplicationsCount() != null ? job.getApplicationsCount() : 0;
        if (currentCount == Integer.MAX_VALUE) {
            throw new com.hyrrapp.common.exception.BadRequestException("Application counter has reached its supported maximum");
        }
        job.setApplicationsCount(currentCount + 1);
        jobPostingRepository.save(job);

        // Ledger, application, status history, and counter share this transaction.
        // Ledger rows intentionally have no foreign keys so later hard deletion
        // cannot erase the cumulative submission history.
        com.hyrrapp.modules.application.entity.JobApplicationSubmissionLedger ledger =
                com.hyrrapp.modules.application.entity.JobApplicationSubmissionLedger.builder()
                        .jobId(jobId)
                        .applicantUserId(user.getId())
                        .applicationId(savedApplication.getId())
                        .idempotencyKeyHash(idempotencyKeyHash)
                        .requestHash(idempotencyKeyHash != null ? requestHash : null)
                        .recordType("SUBMISSION")
                        .submissionCount(1L)
                        .build();
        submissionLedgerRepository.save(ledger);

        // 8. Notifications
        try {
            notificationService.createNotification(
                    com.hyrrapp.modules.notification.dto.CreateNotificationCommand.builder()
                            .userId(user.getId())
                            .type(com.hyrrapp.modules.notification.entity.NotificationType.APPLICATION_CREATED)
                            .title("Application Submitted")
                            .message("Your application for " + job.getTitle() + " at " + job.getCompany() + " was submitted successfully.")
                            .relatedResourceType(com.hyrrapp.modules.notification.entity.RelatedResourceType.APPLICATION)
                            .relatedResourceId(savedApplication.getId())
                            .build()
            );
        } catch (Exception ex) {
            log.warn("Failed to create application notification for user {}: {}", user.getId(), ex.getMessage());
        }

        // 9. Outbox & Domain Events
        publishApplicationOutboxEvent("job_application.submitted", savedApplication, user);

        // 10. Cache Invalidation
        evictApplicationCaches(user.getId(), savedApplication.getCompanyId(), savedApplication.getJobId());

        log.info("Candidate {} successfully applied for job {} (applicationId: {})", user.getEmail(), jobId, savedApplication.getId());
        return JobApplicationResponse.fromEntity(savedApplication);
    }

    @Override
    @Transactional(readOnly = true)
    public com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse checkEligibility(Long jobId, String userEmail) {
        if (jobEligibilityEngine != null) {
            return jobEligibilityEngine.evaluateEligibility(jobId, userEmail);
        }
        User user = findUserByEmail(userEmail);
        com.hyrrapp.modules.superadmin.entity.JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));

        String jobStatus = job.getStatus() != null ? job.getStatus().trim().toUpperCase() : "ACTIVE";
        if ("DELETED".equals(jobStatus)) {
            throw new ResourceNotFoundException("JobPosting", "id", jobId);
        }
        if ("SUSPENDED".equals(jobStatus) || "CLOSED".equals(jobStatus)
                || (job.getClosedAt() != null && !job.getClosedAt().isAfter(java.time.LocalDateTime.now()))
                || (!"ACTIVE".equals(jobStatus) && !"PUBLISHED".equals(jobStatus))
                || (job.getExpiresAt() != null && job.getExpiresAt().isBefore(java.time.LocalDateTime.now()))) {
            return com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse.builder()
                    .jobId(jobId)
                    .eligible(false)
                    .canReapply(false)
                    .hasActiveApplication(false)
                    .cooldownActive(false)
                    .reason("Job listing is closed, inactive, or expired and not accepting applications.")
                    .build();
        }

        if (!user.isEnabled() || user.isDeleted() || !user.isActive()) {
            return com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse.builder()
                    .jobId(jobId)
                    .eligible(false)
                    .canReapply(false)
                    .hasActiveApplication(false)
                    .cooldownActive(false)
                    .reason("Candidate account is inactive, suspended, or locked.")
                    .build();
        }

        java.util.List<JobApplication> existingApps = jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(jobId, user.getId());

        // Check active application
        for (JobApplication existing : existingApps) {
            ApplicationStatus existingStatus = existing.getStatus() != null ? existing.getStatus() : ApplicationStatus.APPLIED;
            if (!TERMINAL_STATUSES.contains(existingStatus)) {
                return com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse.builder()
                        .jobId(jobId)
                        .eligible(false)
                        .hasActiveApplication(true)
                        .canReapply(false)
                        .existingApplicationId(existing.getId())
                        .existingApplicationStatus(existingStatus)
                        .reason("You currently have an active application for this job (" + job.getTitle() + ") in status " + existingStatus + ".")
                        .build();
            }
        }

        // Check hired
        boolean previouslyHired = existingApps.stream().anyMatch(a -> a.getStatus() == ApplicationStatus.HIRED);
        if (previouslyHired) {
            return com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse.builder()
                    .jobId(jobId)
                    .eligible(false)
                    .hasActiveApplication(false)
                    .canReapply(false)
                    .reason("You have already been hired for this position.")
                    .build();
        }

        // Check 90-day cooldown
        java.util.Optional<JobApplication> latestRejected = existingApps.stream()
                .filter(a -> a.getStatus() == ApplicationStatus.REJECTED)
                .findFirst();
        if (latestRejected.isPresent()) {
            JobApplication rej = latestRejected.get();
            java.time.LocalDateTime rejectionTime = rej.getRejectedAt() != null
                    ? rej.getRejectedAt()
                    : (rej.getUpdatedAt() != null ? rej.getUpdatedAt() : rej.getCreatedAt());
            if (rejectionTime != null) {
                java.time.LocalDate eligibleDate = rejectionTime.toLocalDate().plusDays(REAPPLICATION_COOLDOWN_DAYS);
                java.time.LocalDate today = java.time.LocalDate.now();
                if (today.isBefore(eligibleDate)) {
                    long remainingDays = java.time.temporal.ChronoUnit.DAYS.between(today, eligibleDate);
                    return com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse.builder()
                            .jobId(jobId)
                            .eligible(false)
                            .canReapply(false)
                            .cooldownActive(true)
                            .cooldownRemainingDays(remainingDays)
                            .cooldownExpiresAt(eligibleDate)
                            .existingApplicationId(rej.getId())
                            .existingApplicationStatus(ApplicationStatus.REJECTED)
                            .reason("Reapplication policy: You cannot reapply until the 90-day cooldown period expires. You may reapply on "
                                    + eligibleDate + " (" + remainingDays + " day" + (remainingDays == 1 ? "" : "s") + " remaining).")
                            .build();
                }
            }
        }

        // Check resume
        Long primaryResumeId = userDocumentRepository != null
                ? userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(user.getId())
                        .map(com.hyrrapp.modules.user.entity.UserDocument::getId).orElse(null)
                : null;
        boolean candidateHasResume = primaryResumeId != null || (userDocumentRepository != null && !userDocumentRepository.findByUserIdAndActiveTrueOrderByCreatedAtDesc(user.getId()).isEmpty());
        boolean requireResume = Boolean.TRUE.equals(job.getRequireResume());

        return com.hyrrapp.modules.application.dto.ApplicationEligibilityResponse.builder()
                .jobId(jobId)
                .eligible(true)
                .canReapply(true)
                .hasActiveApplication(false)
                .cooldownActive(false)
                .requireResume(requireResume)
                .candidateHasResume(candidateHasResume)
                .candidatePrimaryResumeId(primaryResumeId)
                .reason("Eligible to apply")
                .build();
    }

    private JobApplicationResponse replaySubmission(Long jobId, Long userId, String keyHash, String requestHash) {
        java.util.Optional<com.hyrrapp.modules.application.entity.JobApplicationSubmissionLedger> ledgerOpt = submissionLedgerRepository.findByJobIdAndApplicantUserIdAndIdempotencyKeyHash(jobId, userId, keyHash);
        if (ledgerOpt.isEmpty()) {
            ledgerOpt = submissionLedgerRepository.findByApplicantUserIdAndIdempotencyKeyHash(userId, keyHash);
        }
        return ledgerOpt
                .map(ledger -> {
                    if (!jobId.equals(ledger.getJobId()) || !requestHash.equals(ledger.getRequestHash())) {
                        throw new com.hyrrapp.common.exception.IdempotencyConflictException(
                                "This Idempotency-Key has already been used with a different application request.");
                    }
                    JobApplication previous = jobApplicationRepository.findById(ledger.getApplicationId())
                            .orElseThrow(() -> new ResourceNotFoundException(
                                    "The application previously created with this Idempotency-Key has been deleted"));
                    return JobApplicationResponse.fromEntity(previous);
                })
                .orElse(null);
    }

    private String fingerprintSubmission(Long jobId,
                                         com.hyrrapp.modules.application.dto.JobApplicationSubmissionRequest request) {
        try {
            return sha256(jobId + ":" + objectMapper.writeValueAsString(request));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("Could not fingerprint application submission", e);
        }
    }

    private String sha256(String value) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    @Override
    @Transactional
    public JobApplicationResponse withdrawApplication(Long id, com.hyrrapp.modules.application.dto.ApplicationWithdrawalRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);
        if (!user.isEnabled() || user.isDeleted() || !user.isActive()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Candidate account is inactive, suspended, or locked");
        }
        JobApplication application = jobApplicationRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        ApplicationStatus currentStatus = application.getStatus();
        if (currentStatus == ApplicationStatus.WITHDRAWN) {
            throw new com.hyrrapp.common.exception.BadRequestException("Application is already withdrawn");
        }
        if (currentStatus == ApplicationStatus.REJECTED) {
            throw new com.hyrrapp.common.exception.BadRequestException("Cannot withdraw an application that has already been rejected");
        }
        if (currentStatus == ApplicationStatus.HIRED) {
            throw new com.hyrrapp.common.exception.BadRequestException("Cannot withdraw an application that has reached hired status");
        }

        application.setStatus(ApplicationStatus.WITHDRAWN);
        application.setWithdrawnAt(java.time.LocalDateTime.now());
        JobApplication saved = jobApplicationRepository.save(application);

        String reason = (request != null && request.getReason() != null && !request.getReason().isBlank())
                ? request.getReason().trim()
                : "Withdrawn by candidate";

        com.hyrrapp.modules.application.entity.ApplicationStatusHistory history =
                com.hyrrapp.modules.application.entity.ApplicationStatusHistory.builder()
                        .application(saved)
                        .previousStatus(currentStatus)
                        .newStatus(ApplicationStatus.WITHDRAWN)
                        .changedBy(user)
                        .changedAt(java.time.LocalDateTime.now())
                        .reason(reason)
                        .actorRole("CANDIDATE")
                        .build();
        statusHistoryRepository.save(history);

        publishApplicationOutboxEvent("job_application.withdrawn", saved, user);
        evictApplicationCaches(user.getId(), saved.getCompanyId(), saved.getJobId());

        if (auditLogServiceProvider != null && auditLogServiceProvider.getIfAvailable() != null) {
            try {
                auditLogServiceProvider.getIfAvailable().logAction(
                        user.getId(),
                        user.getEmail(),
                        saved.getId(),
                        user.getEmail(),
                        "APPLICATION_WITHDRAWN",
                        "Candidate withdrew application #" + saved.getId() + " (" + reason + ")",
                        "APPLICATION_LIFECYCLE",
                        com.hyrrapp.modules.superadmin.entity.AuditSeverity.LOW,
                        "SUCCESS",
                        saved.getCompanyId(),
                        "{\"applicationId\":" + saved.getId() + ",\"action\":\"withdraw\",\"reason\":\"" + reason + "\"}"
                );
            } catch (Exception e) {
                log.warn("Failed to record audit log for candidate application withdrawal: {}", e.getMessage());
            }
        }

        log.info("Candidate {} withdrew application ID: {}", user.getEmail(), id);
        return sanitizeCandidateApplicationView(JobApplicationResponse.fromEntity(saved));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobApplicationResponse> getApplicationsForRecruiter(Long companyId, Long jobId, ApplicationStatus status, Pageable pageable, String userEmail) {
        User recruiter = findUserByEmail(userEmail);
        Long authoritativeCompanyId = jobId != null
                ? applicationRecruiterAuthorization.resolveJobCompanyId(jobId, companyId)
                : resolveAuthoritativeCompanyId(companyId, recruiter);
        applicationRecruiterAuthorization.authorizeCompany(authoritativeCompanyId, userEmail, "VIEW_APPLICATIONS");

        Pageable resolvedPageable = resolvePageable(pageable);
        Page<JobApplication> page;
        Long recruiterScope = applicationRecruiterAuthorization.assignedRecruiterScope(authoritativeCompanyId, userEmail);

        if (recruiterScope != null) {
            var criteria = com.hyrrapp.modules.application.dto.AtsApplicationSearchCriteria.builder()
                    .jobId(jobId).status(status).build();
            page = jobApplicationRepository.findAll(
                    com.hyrrapp.modules.application.specification.AtsApplicationSpecification.build(
                            authoritativeCompanyId, criteria, recruiterScope), resolvedPageable);
        } else if (jobId != null && status != null) {
            page = jobApplicationRepository.findByJobIdAndStatus(jobId, status, resolvedPageable);
        } else if (jobId != null) {
            page = jobApplicationRepository.findByJobId(jobId, resolvedPageable);
        } else if (authoritativeCompanyId != null && status != null) {
            page = jobApplicationRepository.findByCompanyIdAndStatus(authoritativeCompanyId, status, resolvedPageable);
        } else if (authoritativeCompanyId != null) {
            page = jobApplicationRepository.findByCompanyId(authoritativeCompanyId, resolvedPageable);
        } else {
            page = jobApplicationRepository.findAll(resolvedPageable);
        }

        page.getContent().forEach(application -> {
            Long applicationCompanyId = applicationRecruiterAuthorization.authorizeApplication(
                    application, userEmail, "VIEW_APPLICATIONS");
            if (!java.util.Objects.equals(applicationCompanyId, authoritativeCompanyId)) {
                throw new org.springframework.security.access.AccessDeniedException(
                        "Application does not belong to the requested company");
            }
        });
        org.springframework.data.domain.Page<JobApplicationResponse> mappedPage = page.map(app -> {
            JobApplicationResponse resp = JobApplicationResponse.fromEntity(app);
            return fairHiringService != null ? fairHiringService.maskApplicationResponse(resp, app, userEmail) : resp;
        });
        return PageResponse.of(mappedPage);
    }

    @Override
    @Transactional(readOnly = true)
    public JobApplicationResponse getRecruiterApplicationById(Long id, String userEmail) {
        JobApplication application = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        applicationRecruiterAuthorization.authorizeApplication(application, userEmail, "VIEW_APPLICATIONS");

        JobApplicationResponse response = JobApplicationResponse.fromEntity(application);
        return fairHiringService != null ? fairHiringService.maskApplicationResponse(response, application, userEmail) : response;
    }

    @Override
    @Transactional
    public JobApplicationResponse updateStatusByRecruiter(Long id, com.hyrrapp.modules.application.dto.ApplicationStatusTransitionRequest request, String userEmail) {
        if (applicationLifecycleEngine != null) {
            User actor = findUserByEmail(userEmail);
            JobApplication existing = jobApplicationRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));
            if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.SUPER_ADMIN) {
                applicationRecruiterAuthorization.authorizeApplication(existing, userEmail, "MANAGE_APPLICATIONS");
            }
            com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand cmd =
                    com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand.builder()
                            .applicationId(id)
                            .targetStatus(request.getStatus())
                            .reason(request.getReason())
                            .notes(request.getNotes())
                            .expectedVersion(request.getExpectedVersion())
                            .actorEmail(userEmail)
                            .build();
            return applicationLifecycleEngine.executeTransition(cmd);
        }

        User recruiter = findUserByEmail(userEmail);
        JobApplication application = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        applicationRecruiterAuthorization.authorizeApplication(application, userEmail, "MANAGE_APPLICATIONS");

        ApplicationStatus currentStatus = application.getStatus();
        ApplicationStatus targetStatus = request.getStatus();

        if (currentStatus == targetStatus) {
            throw new com.hyrrapp.common.exception.BadRequestException("Application is already in status " + targetStatus);
        }

        java.util.Set<ApplicationStatus> allowed = ALLOWED_RECRUITER_TRANSITIONS.getOrDefault(currentStatus, java.util.Set.of());
        if (!allowed.contains(targetStatus)) {
            throw new com.hyrrapp.common.exception.BadRequestException("Invalid status transition: Cannot move from " + currentStatus + " to " + targetStatus);
        }

        application.setStatus(targetStatus);
        if (targetStatus == ApplicationStatus.REJECTED) {
            application.setRejectedAt(java.time.LocalDateTime.now());
            if (request.getReason() != null) {
                application.setRejectionReason(request.getReason().trim());
            }
        }
        if (request.getNotes() != null && !request.getNotes().isBlank()) {
            application.setNotes(request.getNotes().trim());
        }

        JobApplication saved = jobApplicationRepository.save(application);

        com.hyrrapp.modules.application.entity.ApplicationStatusHistory history =
                com.hyrrapp.modules.application.entity.ApplicationStatusHistory.builder()
                        .application(saved)
                        .previousStatus(currentStatus)
                        .newStatus(targetStatus)
                        .changedBy(recruiter)
                        .changedAt(java.time.LocalDateTime.now())
                        .reason(request.getReason() != null ? request.getReason().trim() : "Status updated by recruiter")
                        .actorRole("RECRUITER")
                        .build();
        statusHistoryRepository.save(history);

        // Notify candidate
        if (saved.getUser() != null) {
            try {
                notificationService.createNotification(
                        com.hyrrapp.modules.notification.dto.CreateNotificationCommand.builder()
                                .userId(saved.getUser().getId())
                                .type(com.hyrrapp.modules.notification.entity.NotificationType.APPLICATION_STATUS_CHANGED)
                                .title("Application Status Updated")
                                .message("Your application for " + saved.getJobTitle() + " is now: " + targetStatus)
                                .relatedResourceType(com.hyrrapp.modules.notification.entity.RelatedResourceType.APPLICATION)
                                .relatedResourceId(saved.getId())
                                .build()
                );
            } catch (Exception ex) {
                log.warn("Failed to notify candidate on status update: {}", ex.getMessage());
            }
        }

        publishApplicationOutboxEvent("job_application.status_changed", saved, recruiter);
        evictApplicationCaches(saved.getUser() != null ? saved.getUser().getId() : null, saved.getCompanyId(), saved.getJobId());

        if (auditLogServiceProvider != null && auditLogServiceProvider.getIfAvailable() != null) {
            try {
                auditLogServiceProvider.getIfAvailable().logAction(
                        recruiter.getId(),
                        recruiter.getEmail(),
                        saved.getId(),
                        saved.getCandidateEmailSnapshot(),
                        "APPLICATION_STATUS_UPDATED",
                        "Recruiter changed application #" + saved.getId() + " status from " + currentStatus + " to " + targetStatus,
                        "APPLICATION_LIFECYCLE",
                        com.hyrrapp.modules.superadmin.entity.AuditSeverity.MEDIUM,
                        "SUCCESS",
                        saved.getCompanyId(),
                        "{\"applicationId\":" + saved.getId() + ",\"fromStatus\":\"" + currentStatus + "\",\"toStatus\":\"" + targetStatus + "\"}"
                );
            } catch (Exception e) {
                log.warn("Failed to record audit log for recruiter status update: {}", e.getMessage());
            }
        }

        log.info("Recruiter {} transitioned application ID {} from {} to {}", recruiter.getEmail(), id, currentStatus, targetStatus);
        return JobApplicationResponse.fromEntity(saved);
    }

    private Long resolveAuthoritativeCompanyId(Long companyId, User user) {
        if (user.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN || user.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN) {
            return companyId;
        }
        com.hyrrapp.modules.company.repository.CompanyMemberRepository memberRepo =
                companyMemberRepositoryProvider != null ? companyMemberRepositoryProvider.getIfAvailable() : null;
        if (memberRepo != null) {
            java.util.List<com.hyrrapp.modules.company.entity.CompanyMember> memberships = memberRepo.findByUserId(user.getId());
            if (memberships.isEmpty()) {
                throw new org.springframework.security.access.AccessDeniedException("User is not affiliated with any company or recruitment tenant");
            }
            if (companyId != null) {
                boolean matches = memberships.stream().anyMatch(m -> m.getCompany().getId().equals(companyId));
                if (!matches) {
                    throw new org.springframework.security.access.AccessDeniedException("User does not have recruiter authorization for company ID " + companyId);
                }
                return companyId;
            }
            return memberships.get(0).getCompany().getId();
        }
        return companyId;
    }

    private void publishApplicationOutboxEvent(String eventType, JobApplication app, User actor) {
        com.hyrrapp.modules.automation.service.TransactionalOutboxService outboxService =
                outboxServiceProvider != null ? outboxServiceProvider.getIfAvailable() : null;

        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("applicationId", app.getId());
        payload.put("jobId", app.getJobId());
        payload.put("companyId", app.getCompanyId());
        payload.put("companyName", app.getCompanyName());
        payload.put("jobTitle", app.getJobTitle());
        payload.put("candidateId", app.getUser() != null ? app.getUser().getId() : null);
        payload.put("candidateEmail", app.getUser() != null ? app.getUser().getEmail() : null);
        payload.put("candidateName", app.getUser() != null ? (app.getUser().getFirstName() + " " + (app.getUser().getLastName() != null ? app.getUser().getLastName() : "")).trim() : null);
        payload.put("status", app.getStatus() != null ? app.getStatus().name() : null);
        payload.put("resumeDocumentId", app.getResumeDocumentId());
        payload.put("formVersionId", app.getFormVersionId());
        payload.put("actorEmail", actor != null ? actor.getEmail() : null);
        payload.put("timestamp", java.time.LocalDateTime.now().toString());

        if (outboxService != null) {
            com.hyrrapp.common.event.EventEnvelope envelope = com.hyrrapp.common.event.EventEnvelope.builder()
                    .eventId(java.util.UUID.randomUUID().toString())
                    .eventType(eventType)
                    .aggregateType("JOB_APPLICATION")
                    .aggregateId(String.valueOf(app.getId()))
                    .tenantId(app.getCompanyId())
                    .correlationId(java.util.UUID.randomUUID().toString())
                    .payload(payload)
                    .occurredAt(java.time.Instant.now())
                    .build();
            outboxService.recordEnvelope(envelope);
        }

        if (domainEventPublisher != null && app.getUser() != null) {
            try {
                domainEventPublisher.publish(com.hyrrapp.modules.automation.event.DomainEvent.builder()
                        .eventId(java.util.UUID.randomUUID().toString())
                        .eventType(com.hyrrapp.modules.automation.enums.EventType.APPLICATION_STATUS_CHANGED)
                        .aggregateType("JOB_APPLICATION")
                        .aggregateId(app.getId())
                        .userId(app.getUser().getId())
                        .payload(payload)
                        .build());
            } catch (Exception e) {
                log.warn("Could not publish legacy domain event: {}", e.getMessage());
            }
        }
    }

    private void evictApplicationCaches(Long userId, Long companyId, Long jobId) {
        org.springframework.cache.CacheManager cacheManager = cacheManagerProvider != null ? cacheManagerProvider.getIfAvailable() : null;
        if (cacheManager != null) {
            org.springframework.cache.Cache appCache = cacheManager.getCache("hirr_applications");
            if (appCache != null) {
                if (userId != null) appCache.evict(userId);
                if (companyId != null) appCache.evict("company:" + companyId);
                if (jobId != null) appCache.evict("job:" + jobId);
            }
            org.springframework.cache.Cache dashCache = cacheManager.getCache("hirr_dashboard");
            if (dashCache != null && userId != null) dashCache.evict(userId);
        }
    }
}
