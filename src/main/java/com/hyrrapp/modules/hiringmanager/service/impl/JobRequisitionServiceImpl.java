package com.hyrrapp.modules.hiringmanager.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.quota.QuotaExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.hiringmanager.dto.*;
import com.hyrrapp.modules.hiringmanager.entity.JobRequisition;
import com.hyrrapp.modules.hiringmanager.entity.JobRequisitionAudit;
import com.hyrrapp.modules.hiringmanager.entity.RequisitionApprovalStage;
import com.hyrrapp.modules.hiringmanager.enums.RequisitionPriority;
import com.hyrrapp.modules.hiringmanager.enums.RequisitionStatus;
import com.hyrrapp.modules.hiringmanager.repository.JobRequisitionAuditRepository;
import com.hyrrapp.modules.hiringmanager.repository.JobRequisitionRepository;
import com.hyrrapp.modules.hiringmanager.repository.RequisitionApprovalStageRepository;
import com.hyrrapp.modules.hiringmanager.service.JobRequisitionService;
import com.hyrrapp.modules.hiringmanager.service.RequisitionApprovalWorkflowService;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.dto.JobCreateRequest;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class JobRequisitionServiceImpl implements JobRequisitionService {

    private final JobRequisitionRepository requisitionRepository;
    private final JobRequisitionAuditRepository requisitionAuditRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final JobManagementService jobManagementService;
    private final CacheInvalidationService cacheInvalidationService;
    private final BillingAccountRepository billingAccountRepository;
    private final EntitlementEvaluationService entitlementEvaluationService;
    private final RequisitionApprovalWorkflowService approvalWorkflowService;
    private final RequisitionApprovalStageRepository approvalStageRepository;

    @Override
    @Transactional(readOnly = true)
    public RequisitionDashboardDto getDashboard(Long companyId, Long hiringManagerId, UserPrincipal principal) {
        enforceCompanyMembership(companyId, principal);

        long totalRequisitions = requisitionRepository.countByCompanyId(companyId);
        long myOpenRequisitions = (hiringManagerId != null)
                ? requisitionRepository.countByCompanyIdAndHiringManagerId(companyId, hiringManagerId)
                : 0L;
        long draftRequisitions = requisitionRepository.countByCompanyIdAndStatusIgnoreCase(companyId, RequisitionStatus.DRAFT.name());
        long awaitingApproval = requisitionRepository.countAwaitingApproval(companyId);
        long changesRequested = requisitionRepository.countByCompanyIdAndStatusIgnoreCase(companyId, RequisitionStatus.CHANGES_REQUESTED.name());
        long approvedRequisitions = requisitionRepository.countByCompanyIdAndStatusIgnoreCase(companyId, RequisitionStatus.APPROVED.name());
        long publishedJobs = requisitionRepository.findByCompanyIdAndJobPostingIdNotNull(companyId).size();

        LocalDate today = LocalDate.now();
        long targetApproaching = requisitionRepository.countByCompanyIdAndTargetHiringDateBetween(companyId, today, today.plusDays(14));

        // Company-scoped talent pipeline metrics
        long openPositions = jobPostingRepository.countByCompanyIdAndStatus(companyId, "ACTIVE");
        long pendingReviews = jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.SCREENING);
        long totalInterviews = interviewRepository.countByCompanyId(companyId);
        long totalCandidates = jobApplicationRepository.countByCompanyId(companyId);

        Map<String, Long> pipeline = new LinkedHashMap<>();
        pipeline.put("APPLIED", jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.APPLIED));
        pipeline.put("SCREENING", pendingReviews);
        pipeline.put("INTERVIEW", jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.INTERVIEW));
        pipeline.put("OFFER", jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.OFFER));
        pipeline.put("REJECTED", jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.REJECTED));
        pipeline.put("WITHDRAWN", jobApplicationRepository.countByCompanyIdAndStatus(companyId, ApplicationStatus.WITHDRAWN));

        return RequisitionDashboardDto.builder()
                .totalRequisitions(totalRequisitions)
                .myOpenRequisitions(myOpenRequisitions)
                .draftRequisitions(draftRequisitions)
                .awaitingApproval(awaitingApproval)
                .changesRequested(changesRequested)
                .approvedRequisitions(approvedRequisitions)
                .publishedJobs(publishedJobs)
                .targetHiringDateApproaching(targetApproaching)
                .openPositions(openPositions)
                .pendingReviews(pendingReviews)
                .totalInterviews(totalInterviews)
                .totalCandidates(totalCandidates)
                .pipeline(pipeline)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RequisitionResponse> searchRequisitions(
            Long companyId,
            Long hiringManagerId,
            Boolean myOnly,
            String query,
            String status,
            String department,
            String priority,
            Pageable pageable,
            UserPrincipal principal) {

        enforceCompanyMembership(companyId, principal);

        Long filterHmId = (Boolean.TRUE.equals(myOnly) && principal != null) ? principal.getId() : hiringManagerId;

        Page<JobRequisition> page = requisitionRepository.searchRequisitions(
                companyId, filterHmId, query, status, department, priority, pageable);

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        boolean isPlatformAdmin = isPlatformAdmin(principal);
        Long currentUserId = principal != null ? principal.getId() : null;

        List<RequisitionResponse> content = page.getContent().stream()
                .map(r -> RequisitionDtoMapper.toResponse(r, currentUserId, userRole, isPlatformAdmin))
                .toList();

        return PageResponse.<RequisitionResponse>builder()
                .content(content)
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .last(page.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public RequisitionResponse getRequisitionById(Long id, Long companyId, UserPrincipal principal) {
        enforceCompanyMembership(companyId, principal);

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Job requisition not found with ID: " + id));

        if (req.getJobPostingId() != null) {
            int filled = (int) jobApplicationRepository.countByCompanyIdAndJobIdAndStatus(companyId, req.getJobPostingId(), ApplicationStatus.HIRED);
            req.setHeadcountFilled(filled);
        }

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        boolean isPlatformAdmin = isPlatformAdmin(principal);
        Long currentUserId = principal != null ? principal.getId() : null;

        List<RequisitionApprovalStage> stages = approvalStageRepository.findByRequisitionIdOrderByStageOrderAsc(id);
        return RequisitionDtoMapper.toResponse(req, stages, currentUserId, userRole, isPlatformAdmin);
    }

    @Override
    @Transactional
    public RequisitionResponse createRequisition(RequisitionCreateRequest request, Long companyId, UserPrincipal principal) {
        enforceCompanyMembership(companyId, principal);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, principal.getUsername(), "CREATE_JOB");

        // Module 61 Subscription Entitlement Enforcement
        enforceFeatureAccess(companyId, "recruiter.requisitions.access", "Job Requisitions Management");
        enforceRequisitionsConcurrencyQuota(companyId);
        if (request.getAllocatedBudget() != null || request.getMinSalary() != null || request.getMaxSalary() != null) {
            enforceFeatureAccess(companyId, "recruiter.requisitions.budget_tracking", "Requisition Budget & Salary Tracking");
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        User user = getUser(principal);

        String reqNumber = generateRequisitionNumber(companyId);
        int openings = request.getOpeningsCount() != null ? request.getOpeningsCount() : 1;
        int headcount = request.getHeadcountApproved() != null ? request.getHeadcountApproved() : openings;

        JobRequisition requisition = JobRequisition.builder()
                .requisitionNumber(reqNumber)
                .companyId(companyId)
                .companyName(company.getName())
                .department(request.getDepartment())
                .hiringManagerId(user.getId())
                .hiringManagerName(user.getName() != null && !user.getName().isBlank() ? user.getName() : user.getEmail())
                .hiringManagerEmail(user.getEmail())
                .title(request.getTitle())
                .justification(request.getJustification())
                .employmentType(request.getEmploymentType() != null ? request.getEmploymentType() : "Full-time")
                .workArrangement(request.getWorkArrangement() != null ? request.getWorkArrangement() : "Hybrid")
                .location(request.getLocation())
                .openingsCount(openings)
                .headcountApproved(headcount)
                .headcountFilled(0)
                .allocatedBudget(request.getAllocatedBudget())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .minSalary(request.getMinSalary())
                .maxSalary(request.getMaxSalary())
                .minExperienceYears(request.getMinExperienceYears())
                .maxExperienceYears(request.getMaxExperienceYears())
                .educationRequirements(request.getEducationRequirements())
                .team(request.getTeam())
                .experienceLevel(request.getExperienceLevel())
                .salaryRange(request.getSalaryRange())
                .requiredSkills(request.getRequiredSkills())
                .preferredQualifications(request.getPreferredQualifications())
                .targetHiringDate(request.getTargetHiringDate())
                .priority(request.getPriority() != null ? request.getPriority().toUpperCase() : "MEDIUM")
                .status(RequisitionStatus.DRAFT.name())
                .approvalPolicy(request.getApprovalPolicy() != null ? request.getApprovalPolicy() : "STANDARD")
                .assignedRecruiterId(request.getAssignedRecruiterId())
                .assignedRecruiterName(request.getAssignedRecruiterName())
                .build();

        JobRequisition saved = requisitionRepository.save(requisition);

        // Initialize approval stages via workflow service
        approvalWorkflowService.initializeStagesForRequisition(saved, request, companyId, principal);

        recordAudit(saved, "CREATED", null, RequisitionStatus.DRAFT.name(), principal, "Requisition draft created");
        invalidateCompanyRequisitionCaches(companyId, null);

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        List<RequisitionApprovalStage> stages = approvalStageRepository.findByRequisitionIdOrderByStageOrderAsc(saved.getId());
        return RequisitionDtoMapper.toResponse(saved, stages, user.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional
    public RequisitionResponse updateDraftRequisition(Long id, RequisitionUpdateRequest request, Long companyId, UserPrincipal principal) {
        enforceCompanyMembership(companyId, principal);

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + id));

        if (!RequisitionStatus.DRAFT.name().equalsIgnoreCase(req.getStatus())
                && !RequisitionStatus.CHANGES_REQUESTED.name().equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Only requisitions in DRAFT or CHANGES_REQUESTED status can be edited");
        }

        if (request.getVersion() != null && !request.getVersion().equals(req.getVersion())) {
            throw new BadRequestException("Requisition was modified concurrently. Please refresh and try again.");
        }

        if (request.getAllocatedBudget() != null || request.getMinSalary() != null || request.getMaxSalary() != null) {
            enforceFeatureAccess(companyId, "recruiter.requisitions.budget_tracking", "Requisition Budget & Salary Tracking");
        }

        req.setTitle(request.getTitle());
        req.setDepartment(request.getDepartment());
        req.setJustification(request.getJustification());
        if (request.getEmploymentType() != null) req.setEmploymentType(request.getEmploymentType());
        if (request.getWorkArrangement() != null) req.setWorkArrangement(request.getWorkArrangement());
        if (request.getLocation() != null) req.setLocation(request.getLocation());
        if (request.getOpeningsCount() != null) req.setOpeningsCount(request.getOpeningsCount());
        if (request.getHeadcountApproved() != null) req.setHeadcountApproved(request.getHeadcountApproved());
        if (request.getAllocatedBudget() != null) req.setAllocatedBudget(request.getAllocatedBudget());
        if (request.getCurrency() != null) req.setCurrency(request.getCurrency());
        if (request.getMinSalary() != null) req.setMinSalary(request.getMinSalary());
        if (request.getMaxSalary() != null) req.setMaxSalary(request.getMaxSalary());
        if (request.getMinExperienceYears() != null) req.setMinExperienceYears(request.getMinExperienceYears());
        if (request.getMaxExperienceYears() != null) req.setMaxExperienceYears(request.getMaxExperienceYears());
        if (request.getEducationRequirements() != null) req.setEducationRequirements(request.getEducationRequirements());
        if (request.getTeam() != null) req.setTeam(request.getTeam());
        if (request.getExperienceLevel() != null) req.setExperienceLevel(request.getExperienceLevel());
        if (request.getSalaryRange() != null) req.setSalaryRange(request.getSalaryRange());
        if (request.getRequiredSkills() != null) req.setRequiredSkills(request.getRequiredSkills());
        if (request.getPreferredQualifications() != null) req.setPreferredQualifications(request.getPreferredQualifications());
        if (request.getTargetHiringDate() != null) req.setTargetHiringDate(request.getTargetHiringDate());
        if (request.getPriority() != null) req.setPriority(request.getPriority().toUpperCase());
        if (request.getAssignedRecruiterId() != null) req.setAssignedRecruiterId(request.getAssignedRecruiterId());
        if (request.getAssignedRecruiterName() != null) req.setAssignedRecruiterName(request.getAssignedRecruiterName());

        JobRequisition saved = requisitionRepository.save(req);

        recordAudit(saved, "UPDATED", saved.getStatus(), saved.getStatus(), principal, "Requisition details updated");
        invalidateCompanyRequisitionCaches(companyId, null);

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        List<RequisitionApprovalStage> stages = approvalStageRepository.findByRequisitionIdOrderByStageOrderAsc(saved.getId());
        return RequisitionDtoMapper.toResponse(saved, stages, principal.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional
    public RequisitionResponse submitRequisition(Long id, Long companyId, UserPrincipal principal, Long version) {
        enforceCompanyMembership(companyId, principal);

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + id));

        if (!RequisitionStatus.DRAFT.name().equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Only requisitions in DRAFT status can be submitted for approval");
        }

        if (version != null && !version.equals(req.getVersion())) {
            throw new BadRequestException("Requisition was modified concurrently. Please refresh.");
        }

        validateRequisitionComplete(req);

        String prev = req.getStatus();
        req.setStatus(RequisitionStatus.SUBMITTED.name());
        req.setSubmittedAt(LocalDateTime.now());

        JobRequisition saved = requisitionRepository.save(req);

        recordAudit(saved, "SUBMITTED", prev, RequisitionStatus.SUBMITTED.name(), principal, "Submitted for executive/administrative approval");
        invalidateCompanyRequisitionCaches(companyId, null);

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        return RequisitionDtoMapper.toResponse(saved, principal.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional
    public RequisitionResponse resubmitRequisition(Long id, RequisitionUpdateRequest request, Long companyId, UserPrincipal principal) {
        enforceCompanyMembership(companyId, principal);

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + id));

        if (!RequisitionStatus.CHANGES_REQUESTED.name().equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Only requisitions with CHANGES_REQUESTED status can be resubmitted");
        }

        if (request != null) {
            updateDraftRequisition(id, request, companyId, principal);
        }

        String prev = req.getStatus();
        req.setStatus(RequisitionStatus.SUBMITTED.name());
        req.setSubmittedAt(LocalDateTime.now());
        req.setChangesFeedback(null); // Clear previous feedback

        JobRequisition saved = requisitionRepository.save(req);

        recordAudit(saved, "RESUBMITTED", prev, RequisitionStatus.SUBMITTED.name(), principal, "Resubmitted after addressing requested changes");
        invalidateCompanyRequisitionCaches(companyId, null);

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        return RequisitionDtoMapper.toResponse(saved, principal.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional
    public RequisitionResponse startReview(Long id, Long companyId, UserPrincipal principal, Long version) {
        enforceCompanyMembership(companyId, principal);
        enforceApproverAuthority(companyId, principal, "claim review for");

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + id));

        if (!RequisitionStatus.SUBMITTED.name().equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Only requisitions in SUBMITTED status can be placed under review");
        }

        if (version != null && !version.equals(req.getVersion())) {
            throw new BadRequestException("Requisition was modified concurrently. Please refresh.");
        }

        User reviewer = getUser(principal);
        String prev = req.getStatus();
        req.setStatus(RequisitionStatus.UNDER_REVIEW.name());
        req.setReviewerId(reviewer.getId());
        req.setReviewerName(reviewer.getName() != null ? reviewer.getName() : reviewer.getEmail());

        JobRequisition saved = requisitionRepository.save(req);

        recordAudit(saved, "REVIEW_STARTED", prev, RequisitionStatus.UNDER_REVIEW.name(), principal, "Review started by " + req.getReviewerName());
        invalidateCompanyRequisitionCaches(companyId, null);

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        return RequisitionDtoMapper.toResponse(saved, principal.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional
    public RequisitionResponse approveRequisition(Long id, String notes, Long companyId, UserPrincipal principal, Long version) {
        enforceCompanyMembership(companyId, principal);
        enforceApproverAuthority(companyId, principal, "approve");

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + id));

        if (!RequisitionStatus.SUBMITTED.name().equalsIgnoreCase(req.getStatus())
                && !RequisitionStatus.UNDER_REVIEW.name().equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Requisition cannot be approved from current status: " + req.getStatus());
        }

        if (version != null && !version.equals(req.getVersion())) {
            throw new BadRequestException("Requisition was modified concurrently. Please refresh.");
        }

        // Separation of Duties: Requester cannot approve their own requisition when acting as Hiring Manager
        CompanyRole callerRole = resolveCompanyRole(companyId, principal);
        if (principal.getId().equals(req.getHiringManagerId()) && callerRole == CompanyRole.HIRING_MANAGER) {
            throw new AccessDeniedException("Separation of duties violation: Hiring Managers cannot approve their own requisitions. Approval requires Company Owner or Company Admin authority.");
        }

        User approver = getUser(principal);
        String prev = req.getStatus();
        req.setStatus(RequisitionStatus.APPROVED.name());
        req.setReviewerId(approver.getId());
        req.setReviewerName(approver.getName() != null ? approver.getName() : approver.getEmail());
        req.setReviewerNotes(notes != null && !notes.isBlank() ? notes : "Approved by " + req.getReviewerName());
        req.setDecisionAt(LocalDateTime.now());

        JobRequisition saved = requisitionRepository.save(req);

        recordAudit(saved, "APPROVED", prev, RequisitionStatus.APPROVED.name(), principal, req.getReviewerNotes());
        invalidateCompanyRequisitionCaches(companyId, null);

        return RequisitionDtoMapper.toResponse(saved, principal.getId(), callerRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional
    public RequisitionResponse rejectRequisition(Long id, String reason, Long companyId, UserPrincipal principal, Long version) {
        enforceCompanyMembership(companyId, principal);
        enforceApproverAuthority(companyId, principal, "reject");

        if (reason == null || reason.trim().isBlank()) {
            throw new BadRequestException("A clear rejection reason is mandatory when rejecting a requisition");
        }

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + id));

        if (!RequisitionStatus.SUBMITTED.name().equalsIgnoreCase(req.getStatus())
                && !RequisitionStatus.UNDER_REVIEW.name().equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Requisition cannot be rejected from status: " + req.getStatus());
        }

        if (version != null && !version.equals(req.getVersion())) {
            throw new BadRequestException("Requisition was modified concurrently. Please refresh.");
        }

        User approver = getUser(principal);
        String prev = req.getStatus();
        req.setStatus(RequisitionStatus.REJECTED.name());
        req.setReviewerId(approver.getId());
        req.setReviewerName(approver.getName() != null ? approver.getName() : approver.getEmail());
        req.setReviewerNotes(reason.trim());
        req.setDecisionAt(LocalDateTime.now());

        JobRequisition saved = requisitionRepository.save(req);

        recordAudit(saved, "REJECTED", prev, RequisitionStatus.REJECTED.name(), principal, "Requisition rejected: " + reason.trim());
        invalidateCompanyRequisitionCaches(companyId, null);

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        return RequisitionDtoMapper.toResponse(saved, principal.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional
    public RequisitionResponse requestChanges(Long id, String feedback, Long companyId, UserPrincipal principal, Long version) {
        enforceCompanyMembership(companyId, principal);
        enforceApproverAuthority(companyId, principal, "request changes on");

        if (feedback == null || feedback.trim().isBlank()) {
            throw new BadRequestException("Actionable feedback is required when requesting changes on a requisition");
        }

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + id));

        if (!RequisitionStatus.SUBMITTED.name().equalsIgnoreCase(req.getStatus())
                && !RequisitionStatus.UNDER_REVIEW.name().equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Cannot request changes on requisition in status: " + req.getStatus());
        }

        if (version != null && !version.equals(req.getVersion())) {
            throw new BadRequestException("Requisition was modified concurrently. Please refresh.");
        }

        User reviewer = getUser(principal);
        String prev = req.getStatus();
        req.setStatus(RequisitionStatus.CHANGES_REQUESTED.name());
        req.setReviewerId(reviewer.getId());
        req.setReviewerName(reviewer.getName() != null ? reviewer.getName() : reviewer.getEmail());
        req.setChangesFeedback(feedback.trim());

        JobRequisition saved = requisitionRepository.save(req);

        recordAudit(saved, "CHANGES_REQUESTED", prev, RequisitionStatus.CHANGES_REQUESTED.name(), principal, "Changes requested: " + feedback.trim());
        invalidateCompanyRequisitionCaches(companyId, null);

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        return RequisitionDtoMapper.toResponse(saved, principal.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional
    public RequisitionResponse cancelRequisition(Long id, String reason, Long companyId, UserPrincipal principal, Long version) {
        enforceCompanyMembership(companyId, principal);

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + id));

        if (!RequisitionStatus.DRAFT.name().equalsIgnoreCase(req.getStatus())
                && !RequisitionStatus.SUBMITTED.name().equalsIgnoreCase(req.getStatus())
                && !RequisitionStatus.UNDER_REVIEW.name().equalsIgnoreCase(req.getStatus())
                && !RequisitionStatus.CHANGES_REQUESTED.name().equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Requisition cannot be cancelled from status: " + req.getStatus());
        }

        if (version != null && !version.equals(req.getVersion())) {
            throw new BadRequestException("Requisition was modified concurrently. Please refresh.");
        }

        String cancelNotes = (reason != null && !reason.isBlank()) ? reason.trim() : "Cancelled by requester";
        String prev = req.getStatus();
        req.setStatus(RequisitionStatus.CANCELLED.name());

        JobRequisition saved = requisitionRepository.save(req);

        recordAudit(saved, "CANCELLED", prev, RequisitionStatus.CANCELLED.name(), principal, cancelNotes);
        invalidateCompanyRequisitionCaches(companyId, null);

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        return RequisitionDtoMapper.toResponse(saved, principal.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional
    public RequisitionResponse convertToJobPosting(Long id, Long companyId, UserPrincipal principal, Boolean publishImmediately) {
        enforceCompanyMembership(companyId, principal);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, principal.getUsername(), "CREATE_JOB");

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + id));

        if (!RequisitionStatus.APPROVED.name().equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Only APPROVED requisitions can be converted to canonical job postings. Current status: " + req.getStatus());
        }

        if (req.getJobPostingId() != null) {
            throw new BadRequestException("Requisition is already linked to Job Posting #" + req.getJobPostingId());
        }

        boolean publish = Boolean.TRUE.equals(publishImmediately);
        String targetStatus = publish ? "ACTIVE" : "DRAFT";

        String description = (req.getJustification() != null ? req.getJustification() + "\n\n" : "") +
                (req.getRequiredSkills() != null ? "Required Skills:\n" + req.getRequiredSkills() + "\n\n" : "") +
                (req.getPreferredQualifications() != null ? "Preferred Qualifications:\n" + req.getPreferredQualifications() : "");

        JobCreateRequest createReq = JobCreateRequest.builder()
                .companyId(companyId)
                .company(req.getCompanyName())
                .title(req.getTitle())
                .department(req.getDepartment())
                .location(req.getLocation())
                .employmentType(req.getEmploymentType())
                .experienceLevel(req.getExperienceLevel())
                .openingsCount(req.getOpeningsCount())
                .salaryRange(req.getSalaryRange())
                .description(description)
                .skills(req.getRequiredSkills())
                .status(targetStatus)
                .postedBy(principal.getUsername())
                .assignedHiringManagerId(req.getHiringManagerId())
                .assignedHiringManagerName(req.getHiringManagerName())
                .assignedRecruiterId(req.getAssignedRecruiterId())
                .assignedRecruiterName(req.getAssignedRecruiterName())
                .build();

        JobResponse createdJob = jobManagementService.createJob(createReq, principal.getUsername(), principal.getId());

        req.setJobPostingId(createdJob.getId());
        JobRequisition saved = requisitionRepository.save(req);

        recordAudit(saved, "JOB_CONVERTED", RequisitionStatus.APPROVED.name(), RequisitionStatus.APPROVED.name(),
                principal, "Canonical job posting #" + createdJob.getId() + " created in status " + targetStatus);

        invalidateCompanyRequisitionCaches(companyId, createdJob.getId());

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        return RequisitionDtoMapper.toResponse(saved, principal.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RequisitionAuditDto> getRequisitionAudits(Long id, Long companyId, UserPrincipal principal) {
        enforceCompanyMembership(companyId, principal);

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + id));

        List<JobRequisitionAudit> audits = requisitionAuditRepository.findByRequisitionIdOrderByTimestampDesc(req.getId());
        return audits.stream().map(RequisitionDtoMapper::toAuditDto).toList();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Internal Helper Methods
    // ─────────────────────────────────────────────────────────────────────────

    private void enforceCompanyMembership(Long companyId, UserPrincipal principal) {
        if (companyId == null) {
            throw new BadRequestException("companyId is required");
        }
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        if (isPlatformAdmin(principal)) {
            return;
        }
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException("Access denied: you do not have active membership in company " + companyId));
    }

    private void enforceApproverAuthority(Long companyId, UserPrincipal principal, String actionDesc) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException("Access denied: no active company membership found"));

        if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("Access denied: you must be a Company Owner or Company Admin to " + actionDesc + " requisitions.");
        }
    }

    private CompanyRole resolveCompanyRole(Long companyId, UserPrincipal principal) {
        if (principal == null) return null;
        return companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .map(CompanyMember::getRole)
                .orElse(null);
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        return principal != null && (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN);
    }

    private User getUser(UserPrincipal principal) {
        return userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
    }

    private void validateRequisitionComplete(JobRequisition req) {
        if (req.getTitle() == null || req.getTitle().trim().isBlank()) {
            throw new BadRequestException("Job title is required to submit a requisition");
        }
        if (req.getDepartment() == null || req.getDepartment().trim().isBlank()) {
            throw new BadRequestException("Department is required to submit a requisition");
        }
        if (req.getJustification() == null || req.getJustification().trim().isBlank()) {
            throw new BadRequestException("Hiring justification is required to submit a requisition");
        }
    }

    private String generateRequisitionNumber(Long companyId) {
        int year = LocalDate.now().getYear();
        long count = requisitionRepository.countByCompanyId(companyId) + 1;
        return String.format("REQ-%d-%04d", year, count);
    }

    private void recordAudit(JobRequisition req, String action, String prevStatus, String newStatus, UserPrincipal principal, String notes) {
        User actor = principal != null ? getUser(principal) : null;
        CompanyRole role = principal != null ? resolveCompanyRole(req.getCompanyId(), principal) : null;

        JobRequisitionAudit audit = JobRequisitionAudit.builder()
                .requisitionId(req.getId())
                .requisitionNumber(req.getRequisitionNumber())
                .companyId(req.getCompanyId())
                .action(action)
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .actorId(actor != null ? actor.getId() : null)
                .actorName(actor != null ? (actor.getName() != null ? actor.getName() : actor.getEmail()) : "System")
                .actorEmail(actor != null ? actor.getEmail() : null)
                .actorRole(role != null ? role.name() : (actor != null ? actor.getRole().name() : "SYSTEM"))
                .notes(notes)
                .build();

        requisitionAuditRepository.save(audit);
    }

    private void invalidateCompanyRequisitionCaches(Long companyId, Long jobId) {
        if (companyId != null) {
            cacheInvalidationService.invalidateCompanyDashboard(companyId);
            if (jobId != null) {
                cacheInvalidationService.invalidateJobCache(companyId, jobId);
            }
        }
    }

    private void enforceFeatureAccess(Long companyId, String featureCode, String featureName) {
        Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findByCompanyId(companyId);
        if (accountOpt.isPresent()) {
            Long billingAccountId = accountOpt.get().getId();
            if (!entitlementEvaluationService.hasCapability(billingAccountId, featureCode)) {
                throw new FeatureNotEntitledException(featureCode, billingAccountId,
                        "Company subscription is not entitled to " + featureName + " [" + featureCode + "]");
            }
        }
    }

    private void enforceRequisitionsConcurrencyQuota(Long companyId) {
        Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findByCompanyId(companyId);
        if (accountOpt.isPresent()) {
            Long billingAccountId = accountOpt.get().getId();
            long limit = entitlementEvaluationService.getNumericLimit(billingAccountId, "recruiter.requisitions.active_concurrency");
            if (limit > 0) {
                long currentActive = requisitionRepository.countActiveConcurrentRequisitions(companyId);
                if (currentActive >= limit) {
                    throw new QuotaExceededException("company.requisitions.active_concurrent",
                            BigDecimal.valueOf(currentActive), BigDecimal.valueOf(limit), BigDecimal.ONE);
                }
            }
        }
    }
}
