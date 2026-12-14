package com.hyrrapp.modules.hiringmanager.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.hiringmanager.dto.*;
import com.hyrrapp.modules.hiringmanager.service.JobRequisitionService;
import com.hyrrapp.modules.hiringmanager.service.RequisitionApprovalWorkflowService;
import com.hyrrapp.modules.interview.entity.InterviewEvaluation;
import com.hyrrapp.modules.interview.repository.InterviewEvaluationRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import jakarta.validation.Valid;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/hiring-manager")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'HIRING_MANAGER')")
public class HiringManagerController {

    private final JobRequisitionService jobRequisitionService;
    private final RequisitionApprovalWorkflowService workflowService;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final InterviewEvaluationRepository interviewEvaluationRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final com.hyrrapp.config.redis.CacheInvalidationService cacheInvalidationService;

    private Long resolveUserCompanyId(UserPrincipal userPrincipal, Long explicitCompanyId) {
        if (userPrincipal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        User user = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (!user.isEnabled()) {
            throw new UnauthorizedException("This account is not active");
        }
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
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
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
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

        return memberships.get(0).getCompany().getId();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 1. DASHBOARD & POSITION OVERVIEWS
    // ─────────────────────────────────────────────────────────────────────────

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<RequisitionDashboardDto>> getDashboard(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        Long hmId = userPrincipal != null ? userPrincipal.getId() : null;
        RequisitionDashboardDto stats = jobRequisitionService.getDashboard(targetCompanyId, hmId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Hiring Manager dashboard stats retrieved successfully", stats));
    }

    @GetMapping("/positions")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PageResponse<JobPosting>>> getOpenPositions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Boolean myOnly,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        Page<JobPosting> jobs = jobPostingRepository.searchCompanyJobs(
                targetCompanyId, null, "ACTIVE", null, null, pageable);

        return ResponseEntity.ok(ApiResponse.success("Open positions retrieved successfully", PageResponse.of(jobs)));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 2. REQUISITIONS WORKSPACE & STATE MACHINE
    // ─────────────────────────────────────────────────────────────────────────

    @GetMapping("/requisitions")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PageResponse<RequisitionResponse>>> getRequisitions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) Boolean myOnly,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        PageResponse<RequisitionResponse> response = jobRequisitionService.searchRequisitions(
                targetCompanyId, userPrincipal.getId(), myOnly, query, status, department, priority, pageable, userPrincipal);

        return ResponseEntity.ok(ApiResponse.success("Requisitions retrieved successfully", response));
    }

    @GetMapping("/requisitions/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<RequisitionResponse>> getRequisitionById(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        RequisitionResponse response = jobRequisitionService.getRequisitionById(id, targetCompanyId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Requisition details retrieved successfully", response));
    }

    @PostMapping("/requisitions")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> createRequisition(
            @Valid @RequestBody RequisitionCreateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, request.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "CREATE_JOB");
        request.setCompanyId(targetCompanyId);

        RequisitionResponse created = jobRequisitionService.createRequisition(request, targetCompanyId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Job requisition draft created successfully", created));
    }

    @PutMapping("/requisitions/{id}")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> updateRequisition(
            @PathVariable Long id,
            @Valid @RequestBody RequisitionUpdateRequest request,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        RequisitionResponse updated = jobRequisitionService.updateDraftRequisition(id, request, targetCompanyId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Requisition draft updated successfully", updated));
    }

    @PostMapping("/requisitions/{id}/submit")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> submitRequisition(
            @PathVariable Long id,
            @RequestBody(required = false) RequisitionDecisionRequest request,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        Long version = request != null ? request.getVersion() : null;
        RequisitionResponse submitted = jobRequisitionService.submitRequisition(id, targetCompanyId, userPrincipal, version);
        return ResponseEntity.ok(ApiResponse.success("Requisition submitted for approval successfully", submitted));
    }

    @PostMapping("/requisitions/{id}/resubmit")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> resubmitRequisition(
            @PathVariable Long id,
            @RequestBody(required = false) RequisitionUpdateRequest request,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        RequisitionResponse resubmitted = jobRequisitionService.resubmitRequisition(id, request, targetCompanyId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Requisition resubmitted successfully", resubmitted));
    }

    @PostMapping("/requisitions/{id}/review")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> startReview(
            @PathVariable Long id,
            @RequestBody(required = false) RequisitionDecisionRequest request,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        Long version = request != null ? request.getVersion() : null;
        RequisitionResponse reviewed = jobRequisitionService.startReview(id, targetCompanyId, userPrincipal, version);
        return ResponseEntity.ok(ApiResponse.success("Requisition review commenced successfully", reviewed));
    }

    @PostMapping("/requisitions/{id}/approve")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> approveRequisition(
            @PathVariable Long id,
            @RequestBody(required = false) RequisitionDecisionRequest request,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        String notes = request != null ? request.getNotes() : null;
        Long version = request != null ? request.getVersion() : null;
        RequisitionResponse approved = jobRequisitionService.approveRequisition(id, notes, targetCompanyId, userPrincipal, version);
        return ResponseEntity.ok(ApiResponse.success("Requisition approved successfully", approved));
    }

    @PostMapping("/requisitions/{id}/reject")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> rejectRequisition(
            @PathVariable Long id,
            @Valid @RequestBody RequisitionDecisionRequest request,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        String reason = request != null ? (request.getReason() != null ? request.getReason() : request.getNotes()) : null;
        Long version = request != null ? request.getVersion() : null;
        RequisitionResponse rejected = jobRequisitionService.rejectRequisition(id, reason, targetCompanyId, userPrincipal, version);
        return ResponseEntity.ok(ApiResponse.success("Requisition rejected", rejected));
    }

    @PostMapping("/requisitions/{id}/request-changes")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> requestChanges(
            @PathVariable Long id,
            @Valid @RequestBody RequisitionDecisionRequest request,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        String feedback = request != null ? (request.getFeedback() != null ? request.getFeedback() : request.getNotes()) : null;
        Long version = request != null ? request.getVersion() : null;
        RequisitionResponse updated = jobRequisitionService.requestChanges(id, feedback, targetCompanyId, userPrincipal, version);
        return ResponseEntity.ok(ApiResponse.success("Requisition returned for changes", updated));
    }

    @PostMapping("/requisitions/{id}/cancel")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> cancelRequisition(
            @PathVariable Long id,
            @RequestBody(required = false) RequisitionDecisionRequest request,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        String reason = request != null ? (request.getReason() != null ? request.getReason() : request.getNotes()) : null;
        Long version = request != null ? request.getVersion() : null;
        RequisitionResponse cancelled = jobRequisitionService.cancelRequisition(id, reason, targetCompanyId, userPrincipal, version);
        return ResponseEntity.ok(ApiResponse.success("Requisition cancelled successfully", cancelled));
    }

    @PostMapping("/requisitions/{id}/convert-job")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> convertToJobPosting(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") Boolean publishImmediately,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "CREATE_JOB");

        RequisitionResponse converted = jobRequisitionService.convertToJobPosting(id, targetCompanyId, userPrincipal, publishImmediately);
        return ResponseEntity.ok(ApiResponse.success("Approved requisition converted into canonical job posting successfully", converted));
    }

    @GetMapping("/requisitions/{id}/activity")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<RequisitionAuditDto>>> getRequisitionAudits(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        List<RequisitionAuditDto> audits = jobRequisitionService.getRequisitionAudits(id, targetCompanyId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Requisition audit timeline retrieved successfully", audits));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 2.1 MULTI-STAGE REQUISITION APPROVALS & WORKFLOW (MODULE 61)
    // ─────────────────────────────────────────────────────────────────────────

    @GetMapping("/requisitions/{id}/approval-stages")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<RequisitionApprovalStageDto>>> getRequisitionApprovalStages(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        List<RequisitionApprovalStageDto> stages = workflowService.getStagesForRequisition(id, targetCompanyId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Approval stages retrieved successfully", stages));
    }

    @PostMapping("/requisitions/{id}/approval-stages/{stageOrder}/approve")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> approveRequisitionStage(
            @PathVariable Long id,
            @PathVariable Integer stageOrder,
            @RequestBody(required = false) RequisitionDecisionRequest request,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        String notes = request != null ? request.getNotes() : null;
        Long version = request != null ? request.getVersion() : null;

        RequisitionResponse response = workflowService.approveStage(id, stageOrder, notes, targetCompanyId, userPrincipal, version);
        return ResponseEntity.ok(ApiResponse.success("Requisition stage " + stageOrder + " approved successfully", response));
    }

    @PostMapping("/requisitions/{id}/approval-stages/{stageOrder}/reject")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> rejectRequisitionStage(
            @PathVariable Long id,
            @PathVariable Integer stageOrder,
            @RequestBody(required = false) RequisitionDecisionRequest request,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        String reason = (request != null && request.getNotes() != null) ? request.getNotes() : (request != null ? request.getReason() : null);
        Long version = request != null ? request.getVersion() : null;

        RequisitionResponse response = workflowService.rejectStage(id, stageOrder, reason, targetCompanyId, userPrincipal, version);
        return ResponseEntity.ok(ApiResponse.success("Requisition rejected at stage " + stageOrder, response));
    }

    @PostMapping("/requisitions/{id}/approval-stages/{stageOrder}/request-changes")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> requestChangesRequisitionStage(
            @PathVariable Long id,
            @PathVariable Integer stageOrder,
            @RequestBody(required = false) RequisitionDecisionRequest request,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        String feedback = (request != null && request.getNotes() != null) ? request.getNotes() : (request != null ? request.getReason() : null);
        Long version = request != null ? request.getVersion() : null;

        RequisitionResponse response = workflowService.requestChangesStage(id, stageOrder, feedback, targetCompanyId, userPrincipal, version);
        return ResponseEntity.ok(ApiResponse.success("Changes requested at stage " + stageOrder, response));
    }

    @GetMapping("/requisitions/{id}/headcount-summary")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionHeadcountSummaryDto>> getRequisitionHeadcountSummary(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        RequisitionHeadcountSummaryDto summary = workflowService.getHeadcountSummary(id, targetCompanyId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Headcount summary retrieved successfully", summary));
    }

    @PostMapping("/requisitions/{id}/close")
    @Transactional
    public ResponseEntity<ApiResponse<RequisitionResponse>> closeRequisition(
            @PathVariable Long id,
            @RequestBody(required = false) RequisitionDecisionRequest request,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        String reason = (request != null && request.getReason() != null) ? request.getReason() : (request != null ? request.getNotes() : null);
        Long version = request != null ? request.getVersion() : null;

        RequisitionResponse response = workflowService.closeRequisition(id, reason, targetCompanyId, userPrincipal, version);
        return ResponseEntity.ok(ApiResponse.success("Requisition marked as closed", response));
    }

    @GetMapping("/requisitions/workflows/templates")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<CompanyRequisitionWorkflowTemplateDto>>> getWorkflowTemplates(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        List<CompanyRequisitionWorkflowTemplateDto> templates = workflowService.getWorkflowTemplates(targetCompanyId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Company workflow templates retrieved successfully", templates));
    }

    @PostMapping("/requisitions/workflows/templates")
    @Transactional
    public ResponseEntity<ApiResponse<CompanyRequisitionWorkflowTemplateDto>> createOrUpdateWorkflowTemplate(
            @Valid @RequestBody CompanyRequisitionWorkflowTemplateDto dto,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        CompanyRequisitionWorkflowTemplateDto saved = workflowService.createOrUpdateWorkflowTemplate(dto, targetCompanyId, userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Company workflow template saved successfully", saved));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 3. CANDIDATE APPLICATION & INTERVIEW DECISIONS (COMPANY-SCOPED)
    // ─────────────────────────────────────────────────────────────────────────

    @GetMapping("/applications")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<PageResponse<JobApplicationResponse>>> getApplications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        Page<JobApplication> apps;
        if (status != null) {
            apps = jobApplicationRepository.findByCompanyIdAndStatus(targetCompanyId, status, pageable);
        } else {
            apps = jobApplicationRepository.findByCompanyId(targetCompanyId, pageable);
        }
        return ResponseEntity.ok(ApiResponse.success(
                "Applications for review retrieved successfully",
                PageResponse.of(apps, JobApplicationResponse::fromEntity)));
    }

    @Data
    public static class DecisionRequest {
        private ApplicationStatus status;
        private String feedback;
    }

    @PutMapping("/applications/{id}/decision")
    @Transactional
    public ResponseEntity<ApiResponse<JobApplicationResponse>> makeHiringDecision(
            @PathVariable Long id,
            @RequestBody DecisionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        JobApplication application = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, application.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "UPDATE_JOB");

        application.setStatus(request.getStatus());
        if (request.getFeedback() != null && !request.getFeedback().isBlank()) {
            String updatedNotes = (application.getNotes() != null ? application.getNotes() + "\n" : "") +
                    "[Hiring Manager Decision - " + request.getStatus() + "]: " + request.getFeedback();
            application.setNotes(updatedNotes);
        }

        JobApplication saved = jobApplicationRepository.save(application);
        cacheInvalidationService.invalidateInterviewPrep(null, null);
        return ResponseEntity.ok(ApiResponse.success(
                "Hiring decision submitted successfully",
                JobApplicationResponse.fromEntity(saved)));
    }

    @GetMapping("/applications/{id}/evaluations")
    @Transactional(readOnly = true)
    public ResponseEntity<ApiResponse<List<InterviewEvaluation>>> getApplicationEvaluations(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        JobApplication application = jobApplicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + id));

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, application.getCompanyId());
        companyAccessPolicyService.enforceRecruitmentAccess(targetCompanyId, userPrincipal.getUsername(), "VIEW_JOBS");

        List<InterviewEvaluation> evaluations = interviewEvaluationRepository.findAll().stream()
                .filter(eval -> eval.getInterview() != null && eval.getInterview().getApplication().getId().equals(id))
                .toList();

        return ResponseEntity.ok(ApiResponse.success("Interview evaluations retrieved successfully", evaluations));
    }
}
