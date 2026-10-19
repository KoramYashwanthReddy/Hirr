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
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;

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
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final com.hyrrapp.config.redis.CacheInvalidationService cacheInvalidationService;
    private final com.hyrrapp.modules.calendar.repository.CalendarRepository calendarRepository;
    private final com.hyrrapp.modules.calendar.repository.CalendarEventRepository calendarEventRepository;
    private final com.hyrrapp.modules.recommendation.service.HiringActionRecommendationService actionService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.preference.repository.UserPreferenceRepository userPreferenceRepository;

    private Long resolveUserCompanyId(UserPrincipal userPrincipal, Long explicitCompanyId) {
        if (userPrincipal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        User user = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (!user.isEnabled()) {
            throw new UnauthorizedException("This account is not active");
        }
        if (user.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN || user.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN) {
            if (explicitCompanyId != null) {
                return explicitCompanyId;
            }
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
            if (!memberships.isEmpty() && memberships.get(0).getCompany() != null) {
                return memberships.get(0).getCompany().getId();
            }
            return companyRepository.findAll().stream().map(Company::getId).findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("No company found"));
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .toList();
        if (memberships.isEmpty()) {
            throw new UnauthorizedException("Access denied: no active company membership found");
        }
        if (explicitCompanyId != null) {
            boolean belongsToCompany = memberships.stream()
                    .anyMatch(m -> m.getCompany() != null && m.getCompany().getId().equals(explicitCompanyId));
            if (!belongsToCompany) {
                throw new UnauthorizedException("Access denied: you do not have active membership in company " + explicitCompanyId);
            }
            return explicitCompanyId;
        }

        if (userPreferenceRepository != null) {
            Long activeCompanyId = userPreferenceRepository.findByUserId(user.getId())
                    .map(com.hyrrapp.modules.preference.entity.UserPreference::getActiveCompanyId)
                    .orElse(null);
            if (activeCompanyId != null) {
                boolean belongs = memberships.stream()
                        .anyMatch(m -> m.getCompany() != null && m.getCompany().getId().equals(activeCompanyId));
                if (belongs) {
                    return activeCompanyId;
                }
            }
        }

        return memberships.get(0).getCompany().getId();
    }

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
    public ResponseEntity<ApiResponse<JobPosting>> createJob(
            @RequestBody JobPosting job,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "CREATE_JOB");
        job.setCompanyId(targetCompanyId);
        companyRepository.findById(targetCompanyId).ifPresent(c -> job.setCompany(c.getName()));

        if (job.getStatus() == null || job.getStatus().isBlank()) {
            job.setStatus("ACTIVE");
        }
        JobPosting saved = jobPostingRepository.save(job);
        cacheInvalidationService.invalidateJobCache(saved.getCompanyId(), saved.getId());
        return ResponseEntity.ok(ApiResponse.success("Job posting created successfully", saved));
    }

    @PutMapping("/jobs/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<JobPosting>> updateJob(
            @PathVariable Long id,
            @RequestBody JobPosting jobDetails,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        job.setTitle(jobDetails.getTitle());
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

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_APPLICATIONS");

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Company company = companyRepository.findById(targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + targetCompanyId));
        String companyName = company.getName();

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
            @RequestParam ApplicationStatus status,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        JobApplication application = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + id));

        Long targetCompanyId = resolveApplicationCompanyId(application.getCompanyName(), userPrincipal);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_APPLICATION_STATUS");

        application.setStatus(status);
        JobApplication updated = jobApplicationRepository.save(application);
        return ResponseEntity.ok(ApiResponse.success("Application status updated successfully", JobApplicationResponse.fromEntity(updated)));
    }

    @GetMapping("/pipeline")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Map<String, Object>>> getPipelineStats(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_PIPELINE");

        Company company = companyRepository.findById(targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + targetCompanyId));
        String compName = company.getName();

        Map<String, Object> pipeline = new LinkedHashMap<>();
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
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_INTERVIEWS");

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "scheduledAt"));
        Company company = companyRepository.findById(targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + targetCompanyId));

        Page<Interview> pageResult = interviewRepository.findByApplicationCompanyNameIgnoreCase(company.getName(), pageable);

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
    public ResponseEntity<ApiResponse<InterviewResponse>> scheduleInterview(
            @RequestBody ScheduleInterviewRequest req,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobApplication app = jobApplicationRepository.findById(req.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Job Application not found with id: " + req.getApplicationId()));

        Long targetCompanyId = resolveApplicationCompanyId(app.getCompanyName(), userPrincipal);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "SCHEDULE_INTERVIEWS");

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

        InterviewResponse response = InterviewResponse.fromEntity(saved);

        if (calendarRepository != null && calendarEventRepository != null) {
            try {
                User recruiterUser = userRepository.findByEmail(userPrincipal.getUsername()).orElse(null);
                if (recruiterUser != null) {
                    com.hyrrapp.modules.calendar.entity.Calendar calendar = calendarRepository.findByOwnerUserIdAndIsPrimaryTrue(recruiterUser.getId())
                            .orElseGet(() -> {
                                List<com.hyrrapp.modules.calendar.entity.Calendar> cals = calendarRepository.findByOwnerUserId(recruiterUser.getId());
                                return !cals.isEmpty() ? cals.get(0) : null;
                            });
                    if (calendar != null) {
                        String candName = app.getUser() != null ? app.getUser().getName() : "Candidate";
                        String title = "Interview: " + candName + " - " + app.getJobTitle() + " (" + saved.getRound() + ")";
                        com.hyrrapp.modules.calendar.entity.CalendarEvent event = com.hyrrapp.modules.calendar.entity.CalendarEvent.builder()
                                .calendar(calendar)
                                .title(title)
                                .description(saved.getNotes())
                                .eventType(com.hyrrapp.modules.calendar.entity.CalendarEventType.INTERVIEW)
                                .startTime(saved.getScheduledAt())
                                .endTime(saved.getScheduledAt().plusMinutes(saved.getDurationMinutes()))
                                .isAllDay(false)
                                .timezone(calendar.getTimezone() != null ? calendar.getTimezone() : "UTC")
                                .status(com.hyrrapp.modules.calendar.entity.CalendarEventStatus.SCHEDULED)
                                .createdBy(recruiterUser)
                                .interview(saved)
                                .location(saved.getLocation())
                                .meetingLink(saved.getMeetingLink())
                                .color("#4F46E5")
                                .build();
                        com.hyrrapp.modules.calendar.entity.CalendarEvent savedEvent = calendarEventRepository.save(event);
                        response.setCalendarEventId(savedEvent.getId());
                        if (app.getUser() != null) {
                            com.hyrrapp.modules.calendar.entity.CalendarParticipant candPart = com.hyrrapp.modules.calendar.entity.CalendarParticipant.builder()
                                    .event(savedEvent)
                                    .user(app.getUser())
                                    .email(app.getUser().getEmail())
                                    .name(candName)
                                    .role(com.hyrrapp.modules.calendar.entity.CalendarParticipantRole.ATTENDEE)
                                    .status(com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus.NEEDS_ACTION)
                                    .invitedAt(LocalDateTime.now())
                                    .build();
                            savedEvent.getParticipants().add(candPart);
                            calendarEventRepository.save(savedEvent);
                        }
                    }
                }
            } catch (Exception ex) {
                org.slf4j.LoggerFactory.getLogger(RecruiterController.class)
                        .warn("Failed to create calendar event for recruiter interview {}: {}", saved.getId(), ex.getMessage());
            }
        }

        return ResponseEntity.ok(ApiResponse.success("Interview scheduled successfully", response));
    }

    private InterviewRound parseInterviewRound(String val) {
        if (val == null) return InterviewRound.TECHNICAL;
        try {
            return InterviewRound.valueOf(val.toUpperCase());
        } catch (Exception e) {
            return InterviewRound.TECHNICAL;
        }
    }

    private Long resolveApplicationCompanyId(String applicationCompanyName, UserPrincipal userPrincipal) {
        if (applicationCompanyName == null || applicationCompanyName.isBlank() || userPrincipal == null) {
            throw new UnauthorizedException("Application company context is unavailable");
        }

        User actor = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (!actor.isEnabled()) {
            throw new UnauthorizedException("This account is not active");
        }

        boolean platformAdmin = actor.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN
                || actor.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN;
        if (platformAdmin) {
            List<Company> matches = companyRepository.findAllByNameIgnoreCase(applicationCompanyName.trim());
            if (matches.size() != 1) {
                throw new UnauthorizedException("Application company context is missing or ambiguous");
            }
            return matches.get(0).getId();
        }

        List<Long> activeCompanyIds = companyMemberRepository.findByUserId(actor.getId()).stream()
                .filter(member -> member.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .map(member -> member.getCompany() != null ? member.getCompany().getId() : null)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<Company> matches = companyRepository.findAllById(activeCompanyIds).stream()
                .filter(company -> company.getName() != null
                        && company.getName().equalsIgnoreCase(applicationCompanyName.trim()))
                .toList();
        if (matches.size() != 1) {
            throw new UnauthorizedException("Access denied: application belongs to another company");
        }
        return matches.get(0).getId();
    }

    private InterviewType parseInterviewType(String val) {
        if (val == null) return InterviewType.VIDEO;
        try {
            return InterviewType.valueOf(val.toUpperCase());
        } catch (Exception e) {
            return InterviewType.VIDEO;
        }
    }

    @GetMapping("/sidebar-stats")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSidebarStats(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long companyId = null;
        String compName = null;
        try {
            companyId = resolveUserCompanyId(userPrincipal, null);
            Company comp = companyRepository.findById(companyId).orElse(null);
            if (comp != null) compName = comp.getName();
        } catch (Exception ignored) {}

        long openJobs = (companyId != null) ? jobPostingRepository.countByCompanyIdAndStatus(companyId, "ACTIVE") : jobPostingRepository.countByStatus("ACTIVE");
        long pendingApps = (compName != null) ? jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(compName, ApplicationStatus.APPLIED) : jobApplicationRepository.countByStatus(ApplicationStatus.APPLIED);
        long pendingOffers = (compName != null) ? jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(compName, ApplicationStatus.OFFER) : jobApplicationRepository.countByStatus(ApplicationStatus.OFFER);

        LocalDateTime startOfDay = LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.DAYS);
        LocalDateTime endOfDay = startOfDay.plusDays(1);
        long interviewsToday = 0;
        if (compName != null) {
            interviewsToday = interviewRepository.findByApplicationCompanyNameIgnoreCase(compName, Pageable.unpaged()).stream()
                    .filter(i -> i.getScheduledAt() != null && !i.getScheduledAt().isBefore(startOfDay) && i.getScheduledAt().isBefore(endOfDay))
                    .count();
        }

        com.hyrrapp.modules.recommendation.dto.HiringActionOverviewDto overview = null;
        try {
            overview = actionService.getHiringActionOverview(userPrincipal);
        } catch (Exception ignored) {}

        Map<String, Object> stats = new HashMap<>();
        stats.put("openJobs", openJobs);
        stats.put("pendingApps", pendingApps);
        stats.put("interviewsToday", interviewsToday);
        stats.put("pendingOffers", pendingOffers);
        stats.put("overdueTasks", overview != null ? overview.getCriticalCount() : 0);
        stats.put("pendingFeedback", overview != null ? overview.getPendingFeedbackCount() : 0);
        stats.put("totalPendingActions", overview != null ? overview.getTotalPending() : 0);

        return ResponseEntity.ok(ApiResponse.success("Sidebar stats retrieved successfully", stats));
    }

    @GetMapping("/tasks")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getRecruiterTasksEndpoint(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<com.hyrrapp.modules.recommendation.dto.HiringActionRecommendationDto> actions = actionService.getRecruiterTasks(userPrincipal);
        List<Map<String, Object>> response = actions.stream().map(a -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", a.getId());
            m.put("title", a.getTitle());
            m.put("candidate", a.getCandidateName());
            m.put("job", a.getRequisitionTitle());
            m.put("dueDate", a.getDeadline() != null ? a.getDeadline().format(java.time.format.DateTimeFormatter.ofPattern("MMM dd")) : "Pending");
            m.put("priority", a.getPriority() != null ? a.getPriority().getDisplayName() : "Medium");
            m.put("status", a.getStatus() == com.hyrrapp.modules.recommendation.enums.HiringActionStatus.COMPLETED ? "Completed" : "In Progress");
            m.put("actionUrl", a.getDeepLinkUrl());
            m.put("actionCategory", a.getActionCategory() != null ? a.getActionCategory().name() : null);
            return m;
        }).toList();

        return ResponseEntity.ok(ApiResponse.success("Recruiter tasks retrieved successfully", response));
    }

    @PostMapping("/tasks")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createRecruiterTaskEndpoint(
            @RequestBody com.hyrrapp.modules.recommendation.dto.request.CreateRecruiterTaskRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        com.hyrrapp.modules.recommendation.entity.RecruiterTask task = actionService.createRecruiterTask(userPrincipal, request);
        Map<String, Object> m = new HashMap<>();
        m.put("id", "task:" + task.getId());
        m.put("title", task.getTitle());
        m.put("candidate", task.getCandidateName());
        m.put("priority", task.getPriority() != null ? task.getPriority().getDisplayName() : "Medium");
        m.put("status", "Todo");
        m.put("dueDate", task.getDueDate() != null ? task.getDueDate().toString() : "Today");
        return ResponseEntity.ok(ApiResponse.success("Recruiter task created successfully", m));
    }

    @PatchMapping("/tasks/{taskId}/complete")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> completeRecruiterTaskEndpoint(
            @PathVariable String taskId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long numericId;
        if (taskId.startsWith("task:")) {
            numericId = Long.parseLong(taskId.substring(5));
        } else if (taskId.startsWith("t-")) {
            return ResponseEntity.ok(ApiResponse.success("Mock task completed", Map.of("success", true, "taskId", taskId)));
        } else {
            try {
                numericId = Long.parseLong(taskId);
            } catch (Exception e) {
                actionService.dismissHiringAction(userPrincipal, taskId, "Completed by recruiter");
                return ResponseEntity.ok(ApiResponse.success("Action completed", Map.of("success", true, "taskId", taskId)));
            }
        }
        com.hyrrapp.modules.recommendation.entity.RecruiterTask task = actionService.toggleTaskComplete(userPrincipal, numericId);
        return ResponseEntity.ok(ApiResponse.success("Task toggled successfully", Map.of("success", true, "taskId", taskId, "status", task.getStatus().name())));
    }
}
