package com.hyrrapp.modules.recruiter.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.common.event.EventEnvelope;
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
import com.hyrrapp.modules.company.dto.JobActivityDto;
import jakarta.validation.Valid;
import com.hyrrapp.modules.jobs.dto.JobCreateRequest;
import com.hyrrapp.modules.jobs.dto.JobUpdateRequest;
import com.hyrrapp.modules.jobs.dto.JobStatusUpdateRequest;
import com.hyrrapp.modules.jobs.dto.JobApprovalRequest;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.jobs.dto.JobDtoMapper;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.jobs.exception.InvalidJobStatusTransitionException;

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
    private final ApplicationRecruiterAuthorization applicationRecruiterAuthorization;
    private final com.hyrrapp.modules.jobs.service.JobManagementService jobManagementService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.preference.repository.UserPreferenceRepository userPreferenceRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.user.repository.UserProfileRepository userProfileRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.user.repository.UserProfilePrivacyRepository userProfilePrivacyRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.user.repository.UserSkillRepository userSkillRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.user.repository.UserExperienceRepository userExperienceRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.interview.repository.InterviewStatusHistoryRepository interviewStatusHistoryRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.automation.service.TransactionalOutboxService> transactionalOutboxServiceProvider;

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

    private boolean isCompanyRecruiter(Long companyId, UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        User actor = userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (actor.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN
                || actor.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN) {
            return false;
        }
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                .filter(m -> m.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException("Active company membership is required"));
        return member.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER;
    }

    private void enforceJobAssignment(JobPosting job, Long companyId, UserPrincipal principal) {
        if (!Objects.equals(job.getCompanyId(), companyId)) {
            throw new ResourceNotFoundException("Job not found with id: " + job.getId());
        }
        if (isCompanyRecruiter(companyId, principal) && job.getAssignedRecruiterId() != null
                && !Objects.equals(job.getAssignedRecruiterId(), principal.getId())) {
            throw new ResourceNotFoundException("Job not found with id: " + job.getId());
        }
    }

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Map<String, Object>>> getRecruiterDashboard(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long companyId = resolveUserCompanyId(userPrincipal, null);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, userPrincipal.getUsername(), "VIEW_RECRUITER_DASHBOARD");

        Long recruiterUserId = userPrincipal != null ? userPrincipal.getId() : null;

        long totalJobs = jobPostingRepository.countByCompanyId(companyId);
        long activeJobs = jobPostingRepository.countByCompanyIdAndStatus(companyId, "ACTIVE");
        long draftJobs = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "DRAFT");
        long pendingApprovalJobs = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "PENDING_APPROVAL");
        long pausedJobs = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "PAUSED");
        long closedJobs = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "CLOSED");

        long assignedJobs = (recruiterUserId != null) ? jobPostingRepository.countByCompanyIdAndAssignedRecruiterId(companyId, recruiterUserId) : 0L;
        long activeAssignedJobs = (recruiterUserId != null) ? jobPostingRepository.countByCompanyIdAndAssignedRecruiterIdAndStatusIgnoreCase(companyId, recruiterUserId, "ACTIVE") : 0L;

        long totalApplications = jobApplicationRepository.countByCompanyId(companyId);
        long scheduledInterviews = interviewRepository.countByApplicationCompanyIdAndStatus(companyId, InterviewStatus.SCHEDULED);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalJobs", totalJobs);
        stats.put("activeJobs", activeJobs);
        stats.put("assignedJobs", assignedJobs);
        stats.put("activeAssignedJobs", activeAssignedJobs);
        stats.put("draftJobs", draftJobs);
        stats.put("pendingApprovalJobs", pendingApprovalJobs);
        stats.put("pausedJobs", pausedJobs);
        stats.put("closedJobs", closedJobs);
        stats.put("totalApplications", totalApplications);
        stats.put("scheduledInterviews", scheduledInterviews);

        return ResponseEntity.ok(ApiResponse.success("Recruiter dashboard stats retrieved successfully", stats));
    }

    @GetMapping("/jobs")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PageResponse<JobResponse>>> getJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Boolean assignedOnly,
            @RequestParam(required = false) Long assignedRecruiterId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Long companyId = resolveUserCompanyId(userPrincipal, null);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, userPrincipal.getUsername(), "VIEW_JOBS");

        boolean recruiter = isCompanyRecruiter(companyId, userPrincipal);
        if (recruiter && assignedRecruiterId != null && !assignedRecruiterId.equals(userPrincipal.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Cannot search another recruiter's jobs");
        }

        Long filterRecruiterId = assignedRecruiterId;
        if (Boolean.TRUE.equals(assignedOnly) && filterRecruiterId == null && userPrincipal != null) {
            filterRecruiterId = userPrincipal.getId();
        }

        PageResponse<JobResponse> responsePage;
        if (recruiter && filterRecruiterId == null) {
            Page<JobResponse> visibleJobs = jobPostingRepository.searchRecruiterVisibleCompanyJobs(
                    companyId, userPrincipal.getId(), query, status, department, location, pageable)
                    .map(JobDtoMapper::toResponse);
            responsePage = PageResponse.of(visibleJobs);
        } else {
            responsePage = jobManagementService.searchJobs(
                    companyId, filterRecruiterId, null, query, status, department, location, null, pageable);
        }
        return ResponseEntity.ok(ApiResponse.success("Jobs retrieved successfully", responsePage));
    }

    @PostMapping("/jobs")
    @Transactional
    public ResponseEntity<ApiResponse<JobResponse>> createJob(
            @Valid @RequestBody JobCreateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long targetCompanyId = resolveUserCompanyId(userPrincipal, request.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "CREATE_JOB");
        request.setCompanyId(targetCompanyId);
        String username = userPrincipal != null ? userPrincipal.getUsername() : "Recruiter";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        JobResponse saved = jobManagementService.createJob(request, username, userId);
        return ResponseEntity.ok(ApiResponse.success("Job posting created successfully", saved));
    }

    /**
     * Programmatic backward-compatibility adapter for in-memory integration test callers.
     */
    @Deprecated
    public ResponseEntity<?> createJob(JobPosting job, UserPrincipal userPrincipal) {
        if (job == null) {
            throw new BadRequestException("Job payload cannot be null");
        }
        JobCreateRequest req = JobCreateRequest.builder()
                .companyId(job.getCompanyId())
                .company(job.getCompany())
                .title(job.getTitle())
                .subtitle(job.getSubtitle())
                .department(job.getDepartment() != null ? job.getDepartment() : "General")
                .location(job.getLocation() != null ? job.getLocation() : "Remote")
                .employmentType(job.getEmploymentType())
                .experienceLevel(job.getExperienceLevel())
                .openingsCount(job.getOpeningsCount() != null ? job.getOpeningsCount() : 1)
                .salaryRange(job.getSalaryRange())
                .status(job.getStatus())
                .description(job.getDescription())
                .responsibilities(job.getResponsibilities())
                .skills(job.getSkills())
                .postedBy(job.getPostedBy())
                .contactEmail(job.getContactEmail())
                .notificationEmail(job.getNotificationEmail())
                .applicationDeadline(job.getApplicationDeadline())
                .requireResume(job.getRequireResume())
                .autoReply(job.getAutoReply())
                .dynamicFormId(job.getDynamicFormId())
                .formVersion(job.getFormVersion())
                .build();
        return createJob(req, userPrincipal);
    }

    @GetMapping("/jobs/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<JobResponse>> getJobById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        enforceJobAssignment(job, targetCompanyId, userPrincipal);

        JobResponse response = jobManagementService.getJobById(id, targetCompanyId, userPrincipal != null ? userPrincipal.getUsername() : "Recruiter");
        return ResponseEntity.ok(ApiResponse.success("Job details retrieved successfully", response));
    }

    @PutMapping("/jobs/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<JobResponse>> updateJob(
            @PathVariable Long id,
            @Valid @RequestBody JobUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        enforceJobAssignment(job, targetCompanyId, userPrincipal);

        String username = userPrincipal != null ? userPrincipal.getUsername() : "Recruiter";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        JobResponse updated = jobManagementService.updateJob(id, request, username, userId);
        return ResponseEntity.ok(ApiResponse.success("Job posting updated successfully", updated));
    }

    /**
     * Programmatic backward-compatibility adapter for in-memory integration test callers.
     */
    @Deprecated
    public ResponseEntity<?> updateJob(Long id, JobPosting job, UserPrincipal userPrincipal) {
        if (job == null) {
            throw new BadRequestException("Job payload cannot be null");
        }
        JobUpdateRequest req = JobUpdateRequest.builder()
                .title(job.getTitle())
                .subtitle(job.getSubtitle())
                .department(job.getDepartment())
                .location(job.getLocation())
                .employmentType(job.getEmploymentType())
                .experienceLevel(job.getExperienceLevel())
                .openingsCount(job.getOpeningsCount())
                .salaryRange(job.getSalaryRange())
                .description(job.getDescription())
                .responsibilities(job.getResponsibilities())
                .skills(job.getSkills())
                .contactEmail(job.getContactEmail())
                .notificationEmail(job.getNotificationEmail())
                .applicationDeadline(job.getApplicationDeadline())
                .status(job.getStatus())
                .requireResume(job.getRequireResume())
                .autoReply(job.getAutoReply())
                .dynamicFormId(job.getDynamicFormId())
                .formVersion(job.getFormVersion())
                .version(job.getVersion())
                .build();
        return updateJob(id, req, userPrincipal);
    }

    @PatchMapping("/jobs/{id}/status")
    @Transactional
    public ResponseEntity<ApiResponse<JobResponse>> updateJobStatus(
            @PathVariable Long id,
            @Valid @RequestBody JobStatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        enforceJobAssignment(job, targetCompanyId, userPrincipal);

        String username = userPrincipal != null ? userPrincipal.getUsername() : "Recruiter";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        JobResponse updated = jobManagementService.updateJobStatus(id, request.getStatus(), username, userId);
        return ResponseEntity.ok(ApiResponse.success("Job status updated to " + request.getStatus().toUpperCase(), updated));
    }

    @PostMapping("/jobs/{id}/submit-approval")
    @Transactional
    public ResponseEntity<ApiResponse<JobResponse>> submitForApproval(
            @PathVariable Long id,
            @RequestBody(required = false) JobApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        enforceJobAssignment(job, targetCompanyId, userPrincipal);

        String username = userPrincipal != null ? userPrincipal.getUsername() : "Recruiter";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = request != null ? request.getVersion() : null;

        JobResponse response = jobManagementService.submitForApproval(id, username, userId, targetCompanyId, version);
        return ResponseEntity.ok(ApiResponse.success("Job submitted for approval successfully", response));
    }

    @PostMapping("/jobs/{id}/approve")
    @Transactional
    public ResponseEntity<ApiResponse<JobResponse>> approveJob(
            @PathVariable Long id,
            @RequestBody(required = false) JobApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());

        // Invariant: Standard Recruiters and Hiring Managers cannot approve requisitions
        User actor = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (actor.getRole() != com.hyrrapp.modules.auth.entity.Role.ADMIN && actor.getRole() != com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(targetCompanyId, actor.getId())
                    .filter(m -> m.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                    .orElseThrow(() -> new UnauthorizedException("Access denied: no active company membership found"));
            if (member.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER
                    || member.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.HIRING_MANAGER) {
                throw new org.springframework.security.access.AccessDeniedException(
                        "Recruiters cannot approve requisitions. Formal approval requires Company Owner or Company Admin authorization.");
            }
        }

        String username = userPrincipal.getUsername();
        Long userId = userPrincipal.getId();
        String notes = request != null ? request.getNotes() : "Approved by administrator";
        Long version = request != null ? request.getVersion() : null;

        JobResponse response = jobManagementService.approveJob(id, notes, username, userId, targetCompanyId, version);
        return ResponseEntity.ok(ApiResponse.success("Job approved successfully", response));
    }

    @PostMapping("/jobs/{id}/reject")
    @Transactional
    public ResponseEntity<ApiResponse<JobResponse>> rejectJob(
            @PathVariable Long id,
            @RequestBody(required = false) JobApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());

        User actor = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (actor.getRole() != com.hyrrapp.modules.auth.entity.Role.ADMIN && actor.getRole() != com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(targetCompanyId, actor.getId())
                    .filter(m -> m.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                    .orElseThrow(() -> new UnauthorizedException("Access denied: no active company membership found"));
            if (member.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER
                    || member.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.HIRING_MANAGER) {
                throw new org.springframework.security.access.AccessDeniedException(
                        "Recruiters cannot reject requisitions on behalf of company leadership.");
            }
        }

        String username = userPrincipal.getUsername();
        Long userId = userPrincipal.getId();
        String reason = request != null ? request.getReason() : "Requisition rejected";
        Long version = request != null ? request.getVersion() : null;

        JobResponse response = jobManagementService.rejectJob(id, reason, username, userId, targetCompanyId, version);
        return ResponseEntity.ok(ApiResponse.success("Job requisition rejected", response));
    }

    @PostMapping("/jobs/{id}/pause")
    @Transactional
    public ResponseEntity<ApiResponse<JobResponse>> pauseJob(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        enforceJobAssignment(job, targetCompanyId, userPrincipal);

        String username = userPrincipal != null ? userPrincipal.getUsername() : "Recruiter";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        JobResponse response = jobManagementService.pauseJob(id, username, userId, targetCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Job paused successfully", response));
    }

    @PostMapping("/jobs/{id}/resume")
    @Transactional
    public ResponseEntity<ApiResponse<JobResponse>> resumeJob(
            @PathVariable Long id,
            @RequestBody(required = false) JobStatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        enforceJobAssignment(job, targetCompanyId, userPrincipal);

        String username = userPrincipal != null ? userPrincipal.getUsername() : "Recruiter";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = request != null ? request.getVersion() : null;

        JobResponse response = jobManagementService.resumeJob(id, username, userId, targetCompanyId, version);
        return ResponseEntity.ok(ApiResponse.success("Job resumed successfully", response));
    }

    @PostMapping("/jobs/{id}/close")
    @Transactional
    public ResponseEntity<ApiResponse<JobResponse>> closeJob(
            @PathVariable Long id,
            @RequestBody(required = false) JobStatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        enforceJobAssignment(job, targetCompanyId, userPrincipal);

        String username = userPrincipal != null ? userPrincipal.getUsername() : "Recruiter";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        String reason = request != null ? request.getReason() : "Closed by recruiter";
        Long version = request != null ? request.getVersion() : null;

        JobResponse response = jobManagementService.closeJob(id, reason, username, userId, targetCompanyId, version);
        return ResponseEntity.ok(ApiResponse.success("Job closed successfully", response));
    }

    @PostMapping("/jobs/{id}/reopen")
    @Transactional
    public ResponseEntity<ApiResponse<JobResponse>> reopenJob(
            @PathVariable Long id,
            @RequestBody(required = false) JobStatusUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        enforceJobAssignment(job, targetCompanyId, userPrincipal);

        String username = userPrincipal != null ? userPrincipal.getUsername() : "Recruiter";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        Long version = request != null ? request.getVersion() : null;

        JobResponse response = jobManagementService.reopenJob(id, username, userId, targetCompanyId, version);
        return ResponseEntity.ok(ApiResponse.success("Job reopened successfully", response));
    }

    @PostMapping("/jobs/{id}/duplicate")
    @Transactional
    public ResponseEntity<ApiResponse<JobResponse>> duplicateJob(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting original = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, original.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "CREATE_JOB");

        enforceJobAssignment(original, targetCompanyId, userPrincipal);

        String username = userPrincipal != null ? userPrincipal.getUsername() : "Recruiter";
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;

        JobCreateRequest createReq = JobCreateRequest.builder()
                .companyId(targetCompanyId)
                .company(original.getCompany())
                .companyDomain(original.getCompanyDomain())
                .title(original.getTitle() + " (Copy)")
                .subtitle(original.getSubtitle())
                .department(original.getDepartment())
                .location(original.getLocation())
                .employmentType(original.getEmploymentType())
                .experienceLevel(original.getExperienceLevel())
                .openingsCount(original.getOpeningsCount() != null ? original.getOpeningsCount() : 1)
                .salaryRange(original.getSalaryRange())
                .description(original.getDescription())
                .responsibilities(original.getResponsibilities())
                .skills(original.getSkills())
                .postedBy(username)
                .contactEmail(original.getContactEmail())
                .notificationEmail(original.getNotificationEmail())
                .status("DRAFT")
                .requireResume(original.getRequireResume())
                .autoReply(original.getAutoReply())
                .dynamicFormId(original.getDynamicFormId())
                .formVersion(original.getFormVersion())
                .assignedRecruiterId(userId)
                .assignedRecruiterName(username)
                .build();

        JobResponse duplicated = jobManagementService.createJob(createReq, username, userId);
        return ResponseEntity.ok(ApiResponse.success("Job duplicated successfully as draft", duplicated));
    }

    @GetMapping("/jobs/{id}/activity")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<JobActivityDto>>> getJobActivity(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        JobPosting job = jobPostingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, job.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        enforceJobAssignment(job, targetCompanyId, userPrincipal);

        List<JobActivityDto> activities = new ArrayList<>();
        long idCounter = 1L;
        if (job.getCreatedAt() != null) {
            activities.add(JobActivityDto.builder()
                    .id(idCounter++)
                    .jobId(job.getId())
                    .jobTitle(job.getTitle())
                    .action("CREATED")
                    .actor(job.getPostedBy() != null ? job.getPostedBy() : "Recruiter")
                    .timestamp(job.getCreatedAt())
                    .details("Requisition created in status " + job.getStatus())
                    .build());
        }
        if (job.getPublishedAt() != null) {
            activities.add(JobActivityDto.builder()
                    .id(idCounter++)
                    .jobId(job.getId())
                    .jobTitle(job.getTitle())
                    .action("PUBLISHED")
                    .actor(job.getPostedBy() != null ? job.getPostedBy() : "Recruiter")
                    .timestamp(job.getPublishedAt())
                    .details("Requisition published to candidate portal")
                    .build());
        }
        if (job.getPausedAt() != null) {
            activities.add(JobActivityDto.builder()
                    .id(idCounter++)
                    .jobId(job.getId())
                    .jobTitle(job.getTitle())
                    .action("PAUSED")
                    .actor("Recruiter")
                    .timestamp(job.getPausedAt())
                    .details("Requisition listing temporarily paused")
                    .build());
        }
        if (job.getClosedAt() != null) {
            activities.add(JobActivityDto.builder()
                    .id(idCounter++)
                    .jobId(job.getId())
                    .jobTitle(job.getTitle())
                    .action("CLOSED")
                    .actor("Recruiter")
                    .timestamp(job.getClosedAt())
                    .details("Requisition closed: " + (job.getCloseReason() != null ? job.getCloseReason() : "Position filled"))
                    .build());
        }
        activities.sort(Comparator.comparing(JobActivityDto::getTimestamp, Comparator.nullsLast(Comparator.reverseOrder())));
        return ResponseEntity.ok(ApiResponse.success("Job activity retrieved successfully", activities));
    }

    @GetMapping("/team")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getRecruiterTeam(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        List<CompanyMember> members = companyMemberRepository.findByCompanyIdAndStatus(
                targetCompanyId, com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE);
        List<Map<String, Object>> result = new ArrayList<>();
        for (CompanyMember m : members) {
            if (m.getUser() != null) {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("id", m.getUser().getId());
                map.put("name", m.getUser().getName() != null && !m.getUser().getName().isBlank() ? m.getUser().getName() : m.getUser().getEmail());
                map.put("email", m.getUser().getEmail());
                map.put("role", m.getRole() != null ? m.getRole().name() : "Member");
                result.add(map);
            }
        }
        return ResponseEntity.ok(ApiResponse.success("Recruitment team retrieved successfully", result));
    }

    @GetMapping("/applications/legacy")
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
        Page<JobApplication> apps;
        if (status != null && !status.isBlank() && !status.equalsIgnoreCase("ALL")) {
            try {
                ApplicationStatus appStatus = ApplicationStatus.valueOf(status.toUpperCase());
                apps = jobApplicationRepository.findByCompanyIdAndStatus(targetCompanyId, appStatus, pageable);
            } catch (Exception e) {
                apps = jobApplicationRepository.findByCompanyId(targetCompanyId, pageable);
            }
        } else {
            apps = jobApplicationRepository.findByCompanyId(targetCompanyId, pageable);
        }

        apps.getContent().forEach(application -> {
            Long applicationCompanyId = applicationRecruiterAuthorization.authorizeApplication(
                    application, userPrincipal.getUsername(), "VIEW_APPLICATIONS");
            if (!Objects.equals(applicationCompanyId, targetCompanyId)) {
                throw new org.springframework.security.access.AccessDeniedException(
                        "Application does not belong to the requested company");
            }
        });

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

        applicationRecruiterAuthorization.authorizeApplication(application, userPrincipal.getUsername(), "UPDATE_APPLICATION_STATUS");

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
        Map<String, Object> pipeline = new LinkedHashMap<>();
        long total = 0;
        long applied = 0;
        long screening = 0;
        long interviews = 0;
        long offers = 0;
        long hired = 0;

        total = jobApplicationRepository.countByCompanyId(targetCompanyId);
        applied = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.APPLIED);
        screening = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.SCREENING);
        interviews = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.INTERVIEW);
        offers = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.OFFER);
        hired = jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, ApplicationStatus.HIRED);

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
            pipeline.put(status.name(), jobApplicationRepository.countByCompanyIdAndStatus(targetCompanyId, status));
        }
        pipeline.put("stages", List.of("Applied", "Screening", "Shortlisted", "Interview", "Offer", "Hired"));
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
        Page<Interview> pageResult = interviewRepository.findByApplicationCompanyId(targetCompanyId, pageable);

        pageResult.getContent().forEach(interview -> {
            Long applicationCompanyId = applicationRecruiterAuthorization.authorizeApplication(
                    interview.getApplication(), userPrincipal.getUsername(), "VIEW_INTERVIEWS");
            if (!Objects.equals(applicationCompanyId, targetCompanyId)) {
                throw new org.springframework.security.access.AccessDeniedException(
                        "Interview application does not belong to the requested company");
            }
        });

        List<InterviewResponse> dtoList = pageResult.getContent().stream()
                .map(InterviewResponse::fromEntity)
                .toList();
        Page<InterviewResponse> dtoPage = new PageImpl<>(dtoList, pageable, pageResult.getTotalElements());
        return ResponseEntity.ok(ApiResponse.success("Interviews retrieved successfully", PageResponse.of(dtoPage)));
    }

    @Data
    public static class ScheduleInterviewRequest {
        private Long applicationId;
        private String candidate;
        private String job;
        private Long interviewerUserId;
        private String interviewer;
        private String interviewerName;
        private String interviewerEmail;
        private String round;
        private String interviewType;
        private String type;
        private String date;
        private String time;
        private LocalDateTime scheduledAt;
        private Integer durationMinutes;
        private String location;
        private String link;
        private String meetingLink;
        private String msg;
        private String notes;
        private String timezone;
    }

    @GetMapping("/interviewers/available")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getAvailableInterviewers(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_INTERVIEWS");

        List<CompanyMember> members = companyMemberRepository.findByCompanyIdAndStatus(targetCompanyId, com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE);
        List<Map<String, Object>> result = new ArrayList<>();
        for (CompanyMember m : members) {
            if (m.getUser() != null) {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("id", m.getUser().getId());
                map.put("name", m.getUser().getName() != null && !m.getUser().getName().isBlank() ? m.getUser().getName() : m.getUser().getEmail());
                map.put("email", m.getUser().getEmail());
                map.put("role", m.getRole() != null ? m.getRole().name() : "Interviewer");
                result.add(map);
            }
        }
        if (result.isEmpty()) {
            User current = userRepository.findByEmail(userPrincipal.getUsername()).orElse(null);
            if (current != null) {
                result.add(Map.of("id", current.getId(), "name", current.getName() != null ? current.getName() : current.getEmail(), "email", current.getEmail(), "role", "Lead Recruiter"));
            }
        }
        return ResponseEntity.ok(ApiResponse.success("Available interviewers retrieved successfully", result));
    }

    @GetMapping("/interviews/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<InterviewResponse>> getInterviewDetails(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + id));
        Long targetCompanyId = applicationRecruiterAuthorization.authorizeApplication(interview.getApplication(), userPrincipal.getUsername(), "VIEW_INTERVIEWS");

        InterviewResponse resp = InterviewResponse.fromEntity(interview);
        if (calendarEventRepository != null) {
            calendarEventRepository.findByInterviewId(interview.getId())
                    .ifPresent(e -> resp.setCalendarEventId(e.getId()));
        }
        return ResponseEntity.ok(ApiResponse.success("Interview details retrieved successfully", resp));
    }

    @PostMapping({"/interviews", "/interviews/schedule"})
    @Transactional
    public ResponseEntity<ApiResponse<InterviewResponse>> scheduleInterview(
            @RequestBody ScheduleInterviewRequest req,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        JobApplication app = null;
        if (req.getApplicationId() != null) {
            app = jobApplicationRepository.findById(req.getApplicationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Job Application not found with id: " + req.getApplicationId()));
        } else {
            Long targetCompanyId = resolveUserCompanyId(userPrincipal, null);
            Page<JobApplication> appPage = jobApplicationRepository.findByCompanyId(targetCompanyId, PageRequest.of(0, 100));
            List<JobApplication> apps = appPage.getContent();
            if (req.getCandidate() != null && !req.getCandidate().isBlank()) {
                String cName = req.getCandidate().trim().toLowerCase();
                app = apps.stream().filter(a -> a.getUser() != null &&
                        ((a.getUser().getName() != null && a.getUser().getName().toLowerCase().contains(cName))
                        || (a.getUser().getEmail() != null && a.getUser().getEmail().toLowerCase().contains(cName))))
                        .findFirst().orElse(null);
            }
            if (app == null && !apps.isEmpty()) {
                app = apps.get(0);
            }
            if (app == null) {
                throw new BadRequestException("No job application found to schedule interview for.");
            }
        }

        Long targetCompanyId = applicationRecruiterAuthorization.authorizeApplication(app, userPrincipal.getUsername(), "SCHEDULE_INTERVIEWS");

        User interviewer = null;
        if (req.getInterviewerUserId() != null) {
            interviewer = userRepository.findById(req.getInterviewerUserId()).orElse(null);
        } else if (req.getInterviewer() != null && !req.getInterviewer().isBlank()) {
            String ivName = req.getInterviewer().trim();
            interviewer = userRepository.findByEmail(ivName).orElse(null);
            if (interviewer == null) {
                interviewer = userRepository.findAll().stream()
                        .filter(u -> u.getName() != null && u.getName().equalsIgnoreCase(ivName))
                        .findFirst().orElse(null);
            }
        }

        LocalDateTime schedTime = req.getScheduledAt();
        if (schedTime == null && req.getDate() != null && !req.getDate().isBlank()) {
            try {
                java.time.LocalDate d = java.time.LocalDate.parse(req.getDate().trim());
                String tStr = req.getTime() != null && !req.getTime().isBlank() ? req.getTime().trim() : "10:00";
                if (tStr.length() > 5) tStr = tStr.substring(0, 5);
                java.time.LocalTime t = java.time.LocalTime.parse(tStr);
                schedTime = LocalDateTime.of(d, t);
            } catch (Exception ignored) {
                schedTime = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0).withSecond(0);
            }
        }
        if (schedTime == null) {
            schedTime = LocalDateTime.now().plusDays(1).withHour(10).withMinute(0).withSecond(0);
        }

        int duration = req.getDurationMinutes() != null ? req.getDurationMinutes() : 60;
        LocalDateTime endTime = schedTime.plusMinutes(duration);

        if (interviewer != null) {
            List<Interview> active = interviewRepository.findByInterviewerIdAndStatusIn(interviewer.getId(), List.of(InterviewStatus.SCHEDULED, InterviewStatus.RESCHEDULED));
            for (Interview exist : active) {
                if (exist.getScheduledAt() != null) {
                    LocalDateTime exStart = exist.getScheduledAt();
                    LocalDateTime exEnd = exStart.plusMinutes(exist.getDurationMinutes() != null ? exist.getDurationMinutes() : 60);
                    if (exStart.isBefore(endTime) && exEnd.isAfter(schedTime)) {
                        throw new com.hyrrapp.common.exception.InterviewScheduleConflictException(
                                String.format("Interview conflict: Interviewer %s already has an interview scheduled from %s to %s",
                                        interviewer.getName(), exStart, exEnd));
                    }
                }
            }
        }

        String meetLink = req.getMeetingLink() != null && !req.getMeetingLink().isBlank() ? req.getMeetingLink() : req.getLink();
        if (meetLink == null || meetLink.isBlank()) {
            meetLink = "https://meet.google.com/hir-rapp-" + UUID.randomUUID().toString().substring(0, 8);
        }

        Interview interview = Interview.builder()
                .application(app)
                .interviewer(interviewer)
                .interviewerName(req.getInterviewerName() != null ? req.getInterviewerName() : (interviewer != null ? interviewer.getName() : req.getInterviewer()))
                .interviewerEmail(req.getInterviewerEmail() != null ? req.getInterviewerEmail() : (interviewer != null ? interviewer.getEmail() : null))
                .round(parseInterviewRound(req.getRound()))
                .interviewType(parseInterviewType(req.getInterviewType() != null ? req.getInterviewType() : req.getType()))
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(schedTime)
                .durationMinutes(duration)
                .location(req.getLocation())
                .meetingLink(meetLink)
                .notes(req.getNotes() != null ? req.getNotes() : req.getMsg())
                .build();

        Interview saved = interviewRepository.save(interview);

        if (interviewStatusHistoryRepository != null) {
            User creator = userRepository.findByEmail(userPrincipal.getUsername()).orElse(null);
            InterviewStatusHistory hist = InterviewStatusHistory.builder()
                    .interview(saved)
                    .previousStatus(null)
                    .newStatus(InterviewStatus.SCHEDULED)
                    .changedAt(LocalDateTime.now())
                    .changedBy(creator)
                    .build();
            interviewStatusHistoryRepository.save(hist);
        }

        if (app.getStatus() != ApplicationStatus.INTERVIEW && app.getStatus() != ApplicationStatus.OFFER && app.getStatus() != ApplicationStatus.HIRED) {
            app.setStatus(ApplicationStatus.INTERVIEW);
            jobApplicationRepository.save(app);
        }

        if (transactionalOutboxServiceProvider != null) {
            try {
                com.hyrrapp.modules.automation.service.TransactionalOutboxService outboxService = transactionalOutboxServiceProvider.getIfAvailable();
                if (outboxService != null) {
                    EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                            .eventType("interview.scheduled")
                            .aggregateType("INTERVIEW")
                            .aggregateId(String.valueOf(saved.getId()))
                            .tenantId(targetCompanyId)
                            .correlationId(UUID.randomUUID().toString())
                            .payload(Map.of(
                                    "interviewId", saved.getId(),
                                    "applicationId", app.getId(),
                                    "companyId", targetCompanyId,
                                    "scheduledAt", saved.getScheduledAt().toString(),
                                    "round", saved.getRound() != null ? saved.getRound().name() : "TECHNICAL",
                                    "timestamp", LocalDateTime.now().toString()
                            ))
                            .build();
                    outboxService.recordEnvelope(envelope);
                }
            } catch (Exception ignored) {
            }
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

    @PostMapping("/interviews/{id}/reschedule")
    @Transactional
    public ResponseEntity<ApiResponse<InterviewResponse>> rescheduleRecruiterInterview(
            @PathVariable Long id,
            @RequestBody Map<String, Object> payload,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + id));
        Long targetCompanyId = applicationRecruiterAuthorization.authorizeApplication(interview.getApplication(), userPrincipal.getUsername(), "SCHEDULE_INTERVIEWS");

        String newTimeStr = payload.get("scheduledAt") != null ? payload.get("scheduledAt").toString() : null;
        if (newTimeStr == null && payload.get("date") != null && payload.get("time") != null) {
            newTimeStr = payload.get("date") + "T" + payload.get("time");
        }
        if (newTimeStr == null) {
            throw new BadRequestException("New scheduledAt timestamp is required for rescheduling");
        }
        LocalDateTime newScheduledAt = LocalDateTime.parse(newTimeStr.length() > 19 ? newTimeStr.substring(0, 19) : newTimeStr);
        Integer duration = payload.get("durationMinutes") != null ? Integer.parseInt(payload.get("durationMinutes").toString()) : interview.getDurationMinutes();

        InterviewStatus prev = interview.getStatus();
        interview.setScheduledAt(newScheduledAt);
        if (duration != null) interview.setDurationMinutes(duration);
        interview.setStatus(InterviewStatus.RESCHEDULED);
        Interview saved = interviewRepository.save(interview);

        if (interviewStatusHistoryRepository != null) {
            User user = userRepository.findByEmail(userPrincipal.getUsername()).orElse(null);
            InterviewStatusHistory hist = InterviewStatusHistory.builder()
                    .interview(saved)
                    .previousStatus(prev)
                    .newStatus(InterviewStatus.RESCHEDULED)
                    .changedAt(LocalDateTime.now())
                    .changedBy(user)
                    .build();
            interviewStatusHistoryRepository.save(hist);
        }

        if (transactionalOutboxServiceProvider != null) {
            try {
                com.hyrrapp.modules.automation.service.TransactionalOutboxService outboxService = transactionalOutboxServiceProvider.getIfAvailable();
                if (outboxService != null) {
                    EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                            .eventType("interview.rescheduled")
                            .aggregateType("INTERVIEW")
                            .aggregateId(String.valueOf(saved.getId()))
                            .tenantId(targetCompanyId)
                            .correlationId(UUID.randomUUID().toString())
                            .payload(Map.of("interviewId", saved.getId(), "newScheduledAt", saved.getScheduledAt().toString()))
                            .build();
                    outboxService.recordEnvelope(envelope);
                }
            } catch (Exception ignored) {}
        }

        return ResponseEntity.ok(ApiResponse.success("Interview rescheduled successfully", InterviewResponse.fromEntity(saved)));
    }

    @PostMapping("/interviews/{id}/cancel")
    @Transactional
    public ResponseEntity<ApiResponse<InterviewResponse>> cancelRecruiterInterview(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + id));
        Long targetCompanyId = applicationRecruiterAuthorization.authorizeApplication(interview.getApplication(), userPrincipal.getUsername(), "SCHEDULE_INTERVIEWS");

        InterviewStatus prev = interview.getStatus();
        interview.setStatus(InterviewStatus.CANCELLED);
        Interview saved = interviewRepository.save(interview);

        if (interviewStatusHistoryRepository != null) {
            User user = userRepository.findByEmail(userPrincipal.getUsername()).orElse(null);
            InterviewStatusHistory hist = InterviewStatusHistory.builder()
                    .interview(saved)
                    .previousStatus(prev)
                    .newStatus(InterviewStatus.CANCELLED)
                    .changedAt(LocalDateTime.now())
                    .changedBy(user)
                    .build();
            interviewStatusHistoryRepository.save(hist);
        }

        if (transactionalOutboxServiceProvider != null) {
            try {
                com.hyrrapp.modules.automation.service.TransactionalOutboxService outboxService = transactionalOutboxServiceProvider.getIfAvailable();
                if (outboxService != null) {
                    EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                            .eventType("interview.cancelled")
                            .aggregateType("INTERVIEW")
                            .aggregateId(String.valueOf(saved.getId()))
                            .tenantId(targetCompanyId)
                            .correlationId(UUID.randomUUID().toString())
                            .payload(Map.of("interviewId", saved.getId(), "cancelledAt", LocalDateTime.now().toString()))
                            .build();
                    outboxService.recordEnvelope(envelope);
                }
            } catch (Exception ignored) {}
        }

        return ResponseEntity.ok(ApiResponse.success("Interview cancelled successfully", InterviewResponse.fromEntity(saved)));
    }

    @PostMapping("/interviews/{id}/complete")
    @Transactional
    public ResponseEntity<ApiResponse<InterviewResponse>> completeRecruiterInterview(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Interview interview = interviewRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found with id: " + id));
        Long targetCompanyId = applicationRecruiterAuthorization.authorizeApplication(interview.getApplication(), userPrincipal.getUsername(), "SCHEDULE_INTERVIEWS");

        InterviewStatus prev = interview.getStatus();
        interview.setStatus(InterviewStatus.COMPLETED);
        Interview saved = interviewRepository.save(interview);

        if (interviewStatusHistoryRepository != null) {
            User user = userRepository.findByEmail(userPrincipal.getUsername()).orElse(null);
            InterviewStatusHistory hist = InterviewStatusHistory.builder()
                    .interview(saved)
                    .previousStatus(prev)
                    .newStatus(InterviewStatus.COMPLETED)
                    .changedAt(LocalDateTime.now())
                    .changedBy(user)
                    .build();
            interviewStatusHistoryRepository.save(hist);
        }

        if (transactionalOutboxServiceProvider != null) {
            try {
                com.hyrrapp.modules.automation.service.TransactionalOutboxService outboxService = transactionalOutboxServiceProvider.getIfAvailable();
                if (outboxService != null) {
                    EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                            .eventType("interview.completed")
                            .aggregateType("INTERVIEW")
                            .aggregateId(String.valueOf(saved.getId()))
                            .tenantId(targetCompanyId)
                            .correlationId(UUID.randomUUID().toString())
                            .payload(Map.of("interviewId", saved.getId(), "completedAt", LocalDateTime.now().toString()))
                            .build();
                    outboxService.recordEnvelope(envelope);
                }
            } catch (Exception ignored) {}
        }

        return ResponseEntity.ok(ApiResponse.success("Interview completed successfully", InterviewResponse.fromEntity(saved)));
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

    @GetMapping("/sidebar-stats")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSidebarStats(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        Long companyId = null;
        try {
            companyId = resolveUserCompanyId(userPrincipal, null);
        } catch (Exception ignored) {}

        long openJobs = companyId != null ? jobPostingRepository.countByCompanyIdAndStatus(companyId, "ACTIVE") : 0;
        long pendingApps = companyId != null ? jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.APPLIED) : 0;
        long pendingOffers = companyId != null ? jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.OFFER) : 0;

        LocalDateTime startOfDay = LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.DAYS);
        LocalDateTime endOfDay = startOfDay.plusDays(1);
        long interviewsToday = 0;
        if (companyId != null) {
            interviewsToday = interviewRepository.findByApplicationCompanyId(companyId).stream()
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
            throw new BadRequestException("A persisted task ID is required");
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

    @GetMapping("/candidates/{candidateId}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCandidateProfileForRecruiter(
            @PathVariable Long candidateId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        if (userPrincipal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        User candidate = userRepository.findById(candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found with ID: " + candidateId));

        if (!candidate.isEnabled() || !candidate.isActive()) {
            throw new ResourceNotFoundException("Candidate account is not active");
        }

        // Privacy check: If candidate profile privacy is PRIVATE, reject discovery access
        if (userProfilePrivacyRepository != null) {
            var privOpt = userProfilePrivacyRepository.findByUserId(candidateId);
            if (privOpt.isPresent()) {
                var priv = privOpt.get();
                if (priv.getVisibilityMode() == com.hyrrapp.modules.user.entity.ProfileVisibilityMode.PRIVATE || !priv.isRecruiterSignal()) {
                    throw new ResourceNotFoundException("Candidate profile visibility is restricted");
                }
            }
        }

        com.hyrrapp.modules.user.entity.UserProfile profile = (userProfileRepository != null)
                ? userProfileRepository.findByUserId(candidateId).orElse(null)
                : null;

        if (profile != null && Boolean.FALSE.equals(profile.getPublicVisibility())) {
            throw new ResourceNotFoundException("Candidate profile visibility is restricted");
        }

        // Check contact privacy: only expose phone/email if candidate allowed contact info
        boolean showEmail = false;
        boolean showPhone = false;
        if (userProfilePrivacyRepository != null) {
            var privOpt = userProfilePrivacyRepository.findByUserId(candidateId);
            if (privOpt.isPresent()) {
                showEmail = privOpt.get().isShowEmail();
                showPhone = privOpt.get().isShowPhone();
            }
        }

        List<String> skills = Collections.emptyList();
        if (userSkillRepository != null) {
            skills = userSkillRepository.findByUserIdWithSkill(candidateId).stream()
                    .map(us -> us.getSkill() != null ? us.getSkill().getName() : null)
                    .filter(Objects::nonNull)
                    .toList();
        }

        double expYears = 0.0;
        if (userExperienceRepository != null) {
            var exps = userExperienceRepository.findByUserIdOrderByStartYearDesc(candidateId);
            for (var exp : exps) {
                int start = exp.getStartYear() != null ? exp.getStartYear() : 2022;
                int end = exp.getEndYear() != null ? exp.getEndYear() : java.time.Year.now().getValue();
                expYears += Math.max(0, end - start);
            }
        }

        Map<String, Object> candMap = new HashMap<>();
        candMap.put("id", candidate.getId());
        candMap.put("name", candidate.getName() != null ? candidate.getName() : (candidate.getFirstName() + " " + candidate.getLastName()).trim());
        candMap.put("title", profile != null && profile.getHeadline() != null ? profile.getHeadline() : "Software Professional");
        candMap.put("exp", String.format("%.1f Years Experience", Math.max(expYears, 1.0)));
        candMap.put("location", profile != null && profile.getCity() != null ? (profile.getCity() + ", " + (profile.getCountry() != null ? profile.getCountry() : "")) : "Flexible / Remote");
        candMap.put("email", showEmail ? candidate.getEmail() : "[Contact hidden by candidate]");
        candMap.put("phone", showPhone && profile != null && profile.getPhone() != null ? profile.getPhone() : "[Phone hidden by candidate]");
        candMap.put("summary", profile != null && profile.getAboutSummary() != null ? profile.getAboutSummary() : "Experienced technical candidate specializing in software engineering.");
        candMap.put("skills", skills);

        // Fetch company specific applications for this candidate
        Long companyId = resolveUserCompanyId(userPrincipal, null);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, userPrincipal.getUsername(), "VIEW_CANDIDATE_APPLICATIONS");
        List<Map<String, Object>> appSummaries = jobApplicationRepository
                .findRecruiterVisibleApplicationsForCandidate(candidateId, companyId).stream()
                .peek(application -> applicationRecruiterAuthorization.authorizeApplication(
                        application, userPrincipal.getUsername(), "VIEW_CANDIDATE_APPLICATIONS"))
                .map(a -> {
                    Map<String, Object> am = new HashMap<>();
                    am.put("id", "APP-" + a.getId());
                    am.put("job", a.getJobTitle() != null ? a.getJobTitle() : "Application");
                    am.put("applied", a.getCreatedAt() != null ? a.getCreatedAt().toLocalDate().toString() : "Recent");
                    am.put("stage", a.getStatus() != null ? a.getStatus().name() : "UNDER_REVIEW");
                    am.put("status", "Active");
                    return am;
                })
                .toList();
        candMap.put("applications", appSummaries);
        candMap.put("interviews", Collections.emptyList());
        candMap.put("notes", Collections.emptyList());

        return ResponseEntity.ok(ApiResponse.success("Candidate profile loaded successfully", candMap));
    }
}
