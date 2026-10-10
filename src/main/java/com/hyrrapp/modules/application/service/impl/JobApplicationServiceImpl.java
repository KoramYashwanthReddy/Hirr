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

    private final JobApplicationRepository jobApplicationRepository;
    private final com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository statusHistoryRepository;
    private final UserRepository userRepository;
    private final com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher;
    private final com.hyrrapp.modules.superadmin.repository.JobPostingRepository jobPostingRepository;
    private final com.hyrrapp.modules.notification.service.NotificationService notificationService;

    @Override
    @Transactional
    public JobApplicationResponse createApplication(JobApplicationCreateRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);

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
                .build();

        JobApplication savedApplication = jobApplicationRepository.save(jobApplication);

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
        Pageable resolvedPageable = resolvePageable(pageable);

        Page<JobApplication> applicationsPage = jobApplicationRepository.findByUserId(user.getId(), resolvedPageable);
        return PageResponse.of(applicationsPage, JobApplicationResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public JobApplicationResponse getMyApplicationById(Long id, String userEmail) {
        User user = findUserByEmail(userEmail);

        JobApplication jobApplication = jobApplicationRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));

        return JobApplicationResponse.fromEntity(jobApplication);
    }

    @Override
    @Transactional
    public JobApplicationResponse updateMyApplication(Long id, JobApplicationUpdateRequest request, String userEmail) {
        User user = findUserByEmail(userEmail);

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

    // ─── ADMIN APPLICATIONS AUDIT & DETAILS API IMPLEMENTATION ───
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
        String salaryStr = app.getSalary() != null ? "₹" + app.getSalary().toPlainString() : "Not specified";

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
                        .defaultSubject("Hyrr Careers — Interview Schedule Invitation for {{jobTitle}}")
                        .defaultBodyTemplate("Dear {{candidateName}},\n\nThank you for applying for the {{jobTitle}} position at {{companyName}}. We were impressed by your profile and would like to invite you for the next round of technical interviews.\n\nPlease let us know your availability for a 45-minute technical discussion over video call.\n\nBest regards,\nRecruitment Team")
                        .build(),
                com.hyrrapp.modules.application.dto.ContactTemplateResponse.builder()
                        .id("status-update")
                        .name("Application Status Update")
                        .defaultSubject("Hyrr Careers — Update on your application for {{jobTitle}}")
                        .defaultBodyTemplate("Dear {{candidateName}},\n\nWe are pleased to inform you that your application for {{jobTitle}} has advanced to the next stage of evaluation.\n\nOur hiring team will be in touch with further details shortly.\n\nBest regards,\nRecruitment Team")
                        .build(),
                com.hyrrapp.modules.application.dto.ContactTemplateResponse.builder()
                        .id("rejection-notice")
                        .name("Rejection Notice")
                        .defaultSubject("Hyrr Careers — Application Status for {{jobTitle}}")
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
        if (app.getStatus() == ApplicationStatus.APPLIED) {
            app.setStatus(ApplicationStatus.SCREENING);
        } else if (app.getStatus() == ApplicationStatus.SCREENING) {
            app.setStatus(ApplicationStatus.INTERVIEW);
        } else if (app.getStatus() == ApplicationStatus.INTERVIEW) {
            app.setStatus(ApplicationStatus.OFFER);
        }
        jobApplicationRepository.save(app);
        return getFullDetails(id);
    }

    @Override
    @Transactional
    public com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse rejectApplication(Long id, String username) {
        log.info("Rejecting application ID: {} by user: {}", id, username);
        JobApplication app = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));
        app.setStatus(ApplicationStatus.REJECTED);
        jobApplicationRepository.save(app);
        return getFullDetails(id);
    }

    @Override
    @Transactional
    public com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse addNote(Long id, String noteText, String username) {
        log.info("Adding note to application ID: {} by user: {}", id, username);
        JobApplication app = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));
        String existingNotes = app.getNotes() != null ? app.getNotes() : "";
        app.setNotes((existingNotes + "\n[" + username + "]: " + noteText).trim());
        jobApplicationRepository.save(app);
        return getFullDetails(id);
    }

    @Override
    @Transactional
    public com.hyrrapp.modules.application.dto.ApplicationFullDetailsResponse updateStatusAdmin(Long id, ApplicationStatus status, String username) {
        log.info("Updating application ID: {} to status: {} by user: {}", id, status, username);
        JobApplication app = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication", "id", id));
        app.setStatus(status);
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
}
