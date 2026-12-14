package com.hyrrapp.modules.hiringmanager.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.hiringmanager.dto.*;
import com.hyrrapp.modules.hiringmanager.document.ApprovalStageSnapshot;
import com.hyrrapp.modules.hiringmanager.document.WorkflowTemplateSnapshot;
import com.hyrrapp.modules.hiringmanager.entity.*;
import com.hyrrapp.modules.hiringmanager.document.RequisitionAuditEntry;
import com.hyrrapp.modules.hiringmanager.enums.ApprovalStageStatus;
import com.hyrrapp.modules.hiringmanager.enums.RequisitionStatus;
import com.hyrrapp.modules.hiringmanager.store.WorkflowTemplateJsonStore;
import com.hyrrapp.modules.hiringmanager.store.RequisitionAuditStore;
import com.hyrrapp.modules.hiringmanager.repository.JobRequisitionRepository;
import com.hyrrapp.modules.hiringmanager.store.ApprovalChainJsonStore;
import com.hyrrapp.modules.hiringmanager.service.RequisitionApprovalWorkflowService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class RequisitionApprovalWorkflowServiceImpl implements RequisitionApprovalWorkflowService {

    private final JobRequisitionRepository requisitionRepository;
    private final RequisitionAuditStore requisitionAuditRepository;
    private final ApprovalChainJsonStore approvalStageRepository;
    private final WorkflowTemplateJsonStore workflowTemplateRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final EntitlementEvaluationService entitlementEvaluationService;
    private final ObjectMapper objectMapper;
    private final CacheInvalidationService cacheInvalidationService;

    @Override
    @Transactional
    public void initializeStagesForRequisition(JobRequisition requisition, RequisitionCreateRequest request, Long companyId, UserPrincipal principal) {
        List<RequisitionApprovalStageDto> stageDefs = new ArrayList<>();

        if (request.getCustomStages() != null && !request.getCustomStages().isEmpty()) {
            stageDefs.addAll(request.getCustomStages());
        } else if (request.getWorkflowTemplateId() != null) {
            WorkflowTemplateSnapshot template = workflowTemplateRepository.findById(request.getWorkflowTemplateId())
                    .orElseThrow(() -> new ResourceNotFoundException("Workflow template not found with ID: " + request.getWorkflowTemplateId()));
            stageDefs = parseStagesJson(template.getStagesJson());
        } else {
            // Check default template for company / department
            Optional<WorkflowTemplateSnapshot> deptTemplate = workflowTemplateRepository.findByCompanyIdAndDepartmentIgnoreCase(companyId, request.getDepartment());
            if (deptTemplate.isPresent()) {
                stageDefs = parseStagesJson(deptTemplate.get().getStagesJson());
            } else {
                Optional<WorkflowTemplateSnapshot> defaultTemplate = workflowTemplateRepository.findByCompanyIdAndIsDefaultTrue(companyId);
                if (defaultTemplate.isPresent()) {
                    stageDefs = parseStagesJson(defaultTemplate.get().getStagesJson());
                }
            }
        }

        // If multi-stage approval (stages > 1), enforce multi-stage subscription entitlement
        if (stageDefs.size() > 1) {
            enforceFeatureAccess(companyId, "recruiter.requisitions.multistage_approval", "Multi-stage approval workflow");
        }

        // Fallback default single-stage review if none configured
        if (stageDefs.isEmpty()) {
            stageDefs.add(RequisitionApprovalStageDto.builder()
                    .stageOrder(1)
                    .stageName("Management Approval")
                    .approverRole("COMPANY_ADMIN")
                    .build());
        }

        approvalStageRepository.deleteByRequisitionId(requisition.getId());

        int order = 1;
        for (RequisitionApprovalStageDto def : stageDefs) {
            ApprovalStageSnapshot stage = ApprovalStageSnapshot.builder()
                    .requisitionId(requisition.getId())
                    .companyId(companyId)
                    .stageOrder(order++)
                    .stageName(def.getStageName() != null ? def.getStageName() : "Approval Stage " + (order - 1))
                    .approverRole(def.getApproverRole() != null ? def.getApproverRole() : "COMPANY_ADMIN")
                    .approverUserId(def.getApproverUserId())
                    .approverEmail(def.getApproverEmail())
                    .approverName(def.getApproverName())
                    .status(ApprovalStageStatus.PENDING.name())
                    .deadline(def.getDeadline())
                    .build();
            approvalStageRepository.save(stage);
        }

        requisition.setTotalApprovalStages(stageDefs.size());
        requisition.setCurrentApprovalStage(1);
        requisitionRepository.save(requisition);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RequisitionApprovalStageDto> getStagesForRequisition(Long requisitionId, Long companyId, UserPrincipal principal) {
        enforceCompanyMembership(companyId, principal);
        List<ApprovalStageSnapshot> stages = approvalStageRepository.findByRequisitionIdOrderByStageOrderAsc(requisitionId);
        return stages.stream().map(RequisitionDtoMapper::toStageDto).toList();
    }

    @Override
    @Transactional
    public RequisitionResponse approveStage(Long requisitionId, Integer stageOrder, String notes, Long companyId, UserPrincipal principal, Long version) {
        enforceCompanyMembership(companyId, principal);

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(requisitionId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + requisitionId));

        if (!RequisitionStatus.SUBMITTED.name().equalsIgnoreCase(req.getStatus())
                && !RequisitionStatus.UNDER_REVIEW.name().equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Requisition cannot be approved in current status: " + req.getStatus());
        }

        if (version != null && !version.equals(req.getVersion())) {
            throw new BadRequestException("Requisition was modified concurrently. Please refresh.");
        }

        // Separation of Duties: Requester cannot approve their own requisition
        if (principal.getId().equals(req.getHiringManagerId())) {
            CompanyRole callerRole = resolveCompanyRole(companyId, principal);
            if (callerRole != CompanyRole.COMPANY_OWNER && !isPlatformAdmin(principal)) {
                throw new AccessDeniedException("Separation of duties violation: Requisition creator cannot approve their own requisition.");
            }
        }

        // Entitlement checks
        enforceFeatureAccess(companyId, "recruiter.requisitions.approval_workflow", "Job Requisitions Approval Workflow");
        if (req.getTotalApprovalStages() != null && req.getTotalApprovalStages() > 1) {
            enforceFeatureAccess(companyId, "recruiter.requisitions.multistage_approval", "Multi-Stage Approval Chains");
        }

        ApprovalStageSnapshot stage = approvalStageRepository.findByRequisitionIdAndStageOrder(requisitionId, stageOrder)
                .orElseThrow(() -> new ResourceNotFoundException("Approval stage " + stageOrder + " not found for requisition: " + requisitionId));

        if (!ApprovalStageStatus.PENDING.name().equalsIgnoreCase(stage.getStatus())) {
            throw new BadRequestException("Stage " + stageOrder + " is already in status: " + stage.getStatus());
        }

        // Verify approver authorization
        enforceStageApproverAuthority(stage, companyId, principal);

        User approver = getUser(principal);
        stage.setStatus(ApprovalStageStatus.APPROVED.name());
        stage.setDecisionNotes(notes != null && !notes.isBlank() ? notes : "Approved at stage " + stageOrder);
        stage.setDecidedAt(LocalDateTime.now());
        stage.setApproverUserId(approver.getId());
        stage.setApproverName(approver.getName() != null ? approver.getName() : approver.getEmail());
        stage.setApproverEmail(approver.getEmail());
        approvalStageRepository.save(stage);

        String previousStatus = req.getStatus();
        Optional<ApprovalStageSnapshot> nextStageOpt = approvalStageRepository.findByRequisitionIdAndStageOrder(requisitionId, stageOrder + 1);

        if (nextStageOpt.isPresent()) {
            req.setCurrentApprovalStage(stageOrder + 1);
            req.setStatus(RequisitionStatus.UNDER_REVIEW.name());
            recordAudit(req, "STAGE_APPROVED", previousStatus, RequisitionStatus.UNDER_REVIEW.name(), principal,
                    "Stage " + stageOrder + " (" + stage.getStageName() + ") approved. Advanced to Stage " + (stageOrder + 1));
        } else {
            // Final stage approved
            req.setStatus(RequisitionStatus.APPROVED.name());
            req.setDecisionAt(LocalDateTime.now());
            req.setReviewerId(approver.getId());
            req.setReviewerName(stage.getApproverName());
            req.setReviewerNotes(stage.getDecisionNotes());
            recordAudit(req, "APPROVED", previousStatus, RequisitionStatus.APPROVED.name(), principal,
                    "Final stage " + stageOrder + " (" + stage.getStageName() + ") approved. Requisition fully approved.");
        }

        JobRequisition saved = requisitionRepository.save(req);
        invalidateCaches(companyId, saved.getJobPostingId());

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        List<ApprovalStageSnapshot> stages = approvalStageRepository.findByRequisitionIdOrderByStageOrderAsc(saved.getId());
        return RequisitionDtoMapper.toResponse(saved, stages, principal.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional
    public RequisitionResponse rejectStage(Long requisitionId, Integer stageOrder, String reason, Long companyId, UserPrincipal principal, Long version) {
        enforceCompanyMembership(companyId, principal);

        if (reason == null || reason.trim().isBlank()) {
            throw new BadRequestException("A clear rejection reason is mandatory when rejecting a requisition");
        }

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(requisitionId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + requisitionId));

        if (!RequisitionStatus.SUBMITTED.name().equalsIgnoreCase(req.getStatus())
                && !RequisitionStatus.UNDER_REVIEW.name().equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Requisition cannot be rejected in current status: " + req.getStatus());
        }

        if (version != null && !version.equals(req.getVersion())) {
            throw new BadRequestException("Requisition was modified concurrently. Please refresh.");
        }

        // Separation of duties
        if (principal.getId().equals(req.getHiringManagerId())) {
            CompanyRole callerRole = resolveCompanyRole(companyId, principal);
            if (callerRole != CompanyRole.COMPANY_OWNER && !isPlatformAdmin(principal)) {
                throw new AccessDeniedException("Separation of duties violation: Requisition creator cannot reject their own requisition.");
            }
        }

        ApprovalStageSnapshot stage = approvalStageRepository.findByRequisitionIdAndStageOrder(requisitionId, stageOrder)
                .orElseThrow(() -> new ResourceNotFoundException("Approval stage " + stageOrder + " not found for requisition: " + requisitionId));

        enforceStageApproverAuthority(stage, companyId, principal);

        User approver = getUser(principal);
        stage.setStatus(ApprovalStageStatus.REJECTED.name());
        stage.setDecisionNotes(reason.trim());
        stage.setDecidedAt(LocalDateTime.now());
        stage.setApproverUserId(approver.getId());
        stage.setApproverName(approver.getName() != null ? approver.getName() : approver.getEmail());
        stage.setApproverEmail(approver.getEmail());
        approvalStageRepository.save(stage);

        String prevStatus = req.getStatus();
        req.setStatus(RequisitionStatus.REJECTED.name());
        req.setDecisionAt(LocalDateTime.now());
        req.setReviewerId(approver.getId());
        req.setReviewerName(stage.getApproverName());
        req.setReviewerNotes(reason.trim());

        JobRequisition saved = requisitionRepository.save(req);
        recordAudit(saved, "REJECTED", prevStatus, RequisitionStatus.REJECTED.name(), principal,
                "Requisition rejected at stage " + stageOrder + " (" + stage.getStageName() + "): " + reason.trim());

        invalidateCaches(companyId, saved.getJobPostingId());

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        List<ApprovalStageSnapshot> stages = approvalStageRepository.findByRequisitionIdOrderByStageOrderAsc(saved.getId());
        return RequisitionDtoMapper.toResponse(saved, stages, principal.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional
    public RequisitionResponse requestChangesStage(Long requisitionId, Integer stageOrder, String feedback, Long companyId, UserPrincipal principal, Long version) {
        enforceCompanyMembership(companyId, principal);

        if (feedback == null || feedback.trim().isBlank()) {
            throw new BadRequestException("Actionable feedback is required when requesting changes on a requisition");
        }

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(requisitionId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + requisitionId));

        if (!RequisitionStatus.SUBMITTED.name().equalsIgnoreCase(req.getStatus())
                && !RequisitionStatus.UNDER_REVIEW.name().equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Cannot request changes in current status: " + req.getStatus());
        }

        if (version != null && !version.equals(req.getVersion())) {
            throw new BadRequestException("Requisition was modified concurrently. Please refresh.");
        }

        ApprovalStageSnapshot stage = approvalStageRepository.findByRequisitionIdAndStageOrder(requisitionId, stageOrder)
                .orElseThrow(() -> new ResourceNotFoundException("Approval stage " + stageOrder + " not found for requisition: " + requisitionId));

        enforceStageApproverAuthority(stage, companyId, principal);

        User approver = getUser(principal);
        stage.setStatus(ApprovalStageStatus.CHANGES_REQUESTED.name());
        stage.setDecisionNotes(feedback.trim());
        stage.setDecidedAt(LocalDateTime.now());
        stage.setApproverUserId(approver.getId());
        stage.setApproverName(approver.getName() != null ? approver.getName() : approver.getEmail());
        stage.setApproverEmail(approver.getEmail());
        approvalStageRepository.save(stage);

        String prevStatus = req.getStatus();
        req.setStatus(RequisitionStatus.CHANGES_REQUESTED.name());
        req.setChangesFeedback(feedback.trim());
        req.setReviewerId(approver.getId());
        req.setReviewerName(stage.getApproverName());

        JobRequisition saved = requisitionRepository.save(req);
        recordAudit(saved, "CHANGES_REQUESTED", prevStatus, RequisitionStatus.CHANGES_REQUESTED.name(), principal,
                "Changes requested at stage " + stageOrder + " (" + stage.getStageName() + "): " + feedback.trim());

        invalidateCaches(companyId, saved.getJobPostingId());

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        List<ApprovalStageSnapshot> stages = approvalStageRepository.findByRequisitionIdOrderByStageOrderAsc(saved.getId());
        return RequisitionDtoMapper.toResponse(saved, stages, principal.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional
    public RequisitionHeadcountSummaryDto getHeadcountSummary(Long requisitionId, Long companyId, UserPrincipal principal) {
        enforceCompanyMembership(companyId, principal);

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(requisitionId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + requisitionId));

        int approved = req.getHeadcountApproved() != null ? req.getHeadcountApproved() : (req.getOpeningsCount() != null ? req.getOpeningsCount() : 1);
        int filled = 0;

        if (req.getJobPostingId() != null) {
            filled = (int) jobApplicationRepository.countByCompanyIdAndJobIdAndStatus(companyId, req.getJobPostingId(), ApplicationStatus.HIRED);
        }

        if (req.getHeadcountFilled() == null || req.getHeadcountFilled() != filled) {
            req.setHeadcountFilled(filled);
            requisitionRepository.save(req);
        }

        int remaining = Math.max(0, approved - filled);
        double fillRate = approved > 0 ? ((double) filled / approved) * 100.0 : 0.0;
        boolean isFullyFilled = filled >= approved;

        return RequisitionHeadcountSummaryDto.builder()
                .requisitionId(req.getId())
                .requisitionNumber(req.getRequisitionNumber())
                .companyId(companyId)
                .jobPostingId(req.getJobPostingId())
                .title(req.getTitle())
                .department(req.getDepartment())
                .requestedHeadcount(req.getOpeningsCount())
                .approvedHeadcount(approved)
                .filledHeadcount(filled)
                .remainingHeadcount(remaining)
                .fillRatePercentage(Math.round(fillRate * 10.0) / 10.0)
                .allocatedBudget(req.getAllocatedBudget())
                .minSalary(req.getMinSalary())
                .maxSalary(req.getMaxSalary())
                .currency(req.getCurrency() != null ? req.getCurrency() : "USD")
                .status(req.getStatus())
                .isFullyFilled(isFullyFilled)
                .build();
    }

    @Override
    @Transactional
    public RequisitionResponse closeRequisition(Long requisitionId, String reason, Long companyId, UserPrincipal principal, Long version) {
        enforceCompanyMembership(companyId, principal);

        JobRequisition req = requisitionRepository.findByIdAndCompanyId(requisitionId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found with ID: " + requisitionId));

        if (version != null && !version.equals(req.getVersion())) {
            throw new BadRequestException("Requisition was modified concurrently. Please refresh.");
        }

        String prevStatus = req.getStatus();
        req.setStatus(RequisitionStatus.CLOSED.name());

        JobRequisition saved = requisitionRepository.save(req);
        String closeReason = (reason != null && !reason.isBlank()) ? reason.trim() : "Position fulfilled or closed";
        recordAudit(saved, "CLOSED", prevStatus, RequisitionStatus.CLOSED.name(), principal, closeReason);

        invalidateCaches(companyId, saved.getJobPostingId());

        CompanyRole userRole = resolveCompanyRole(companyId, principal);
        List<ApprovalStageSnapshot> stages = approvalStageRepository.findByRequisitionIdOrderByStageOrderAsc(saved.getId());
        return RequisitionDtoMapper.toResponse(saved, stages, principal.getId(), userRole, isPlatformAdmin(principal));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyRequisitionWorkflowTemplateDto> getWorkflowTemplates(Long companyId, UserPrincipal principal) {
        enforceCompanyMembership(companyId, principal);
        List<WorkflowTemplateSnapshot> templates = workflowTemplateRepository.findByCompanyId(companyId);
        return templates.stream().map(RequisitionDtoMapper::toTemplateDto).toList();
    }

    @Override
    @Transactional
    public CompanyRequisitionWorkflowTemplateDto createOrUpdateWorkflowTemplate(
            CompanyRequisitionWorkflowTemplateDto dto, Long companyId, UserPrincipal principal) {

        enforceCompanyMembership(companyId, principal);
        enforceWorkflowTemplateAuthority(companyId, principal);

        if (dto.getStagesJson() == null || dto.getStagesJson().isBlank()) {
            throw new BadRequestException("Stages JSON specification is required");
        }

        WorkflowTemplateSnapshot entity;
        if (dto.getId() != null) {
            entity = workflowTemplateRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Workflow template not found with ID: " + dto.getId()));
            if (!entity.getCompanyId().equals(companyId)) {
                throw new UnauthorizedException("Cannot modify workflow template of another tenant");
            }
        } else {
            entity = new WorkflowTemplateSnapshot();
            entity.setCompanyId(companyId);
        }

        entity.setName(dto.getName());
        entity.setDepartment(dto.getDepartment());
        entity.setIsDefault(Boolean.TRUE.equals(dto.getIsDefault()));
        entity.setStagesJson(dto.getStagesJson());

        if (Boolean.TRUE.equals(entity.getIsDefault())) {
            // Demote any existing default for this company
            List<WorkflowTemplateSnapshot> existing = workflowTemplateRepository.findByCompanyId(companyId);
            for (WorkflowTemplateSnapshot t : existing) {
                if (!t.getId().equals(entity.getId()) && Boolean.TRUE.equals(t.getIsDefault())) {
                    t.setIsDefault(false);
                    workflowTemplateRepository.save(t);
                }
            }
        }

        WorkflowTemplateSnapshot saved = workflowTemplateRepository.save(entity);
        return RequisitionDtoMapper.toTemplateDto(saved);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helper Methods
    // ─────────────────────────────────────────────────────────────────────────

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

    private void enforceStageApproverAuthority(ApprovalStageSnapshot stage, Long companyId, UserPrincipal principal) {
        if (isPlatformAdmin(principal)) {
            return;
        }

        CompanyRole callerRole = resolveCompanyRole(companyId, principal);
        if (callerRole == CompanyRole.COMPANY_OWNER) {
            return;
        }

        if (stage.getApproverUserId() != null) {
            if (!stage.getApproverUserId().equals(principal.getId())) {
                throw new AccessDeniedException("Stage " + stage.getStageOrder() + " is specifically assigned to another approver");
            }
            return;
        }

        if (stage.getApproverRole() != null) {
            String roleReq = stage.getApproverRole().trim().toUpperCase();
            if (roleReq.contains("ADMIN") && callerRole != CompanyRole.COMPANY_ADMIN && callerRole != CompanyRole.COMPANY_OWNER) {
                throw new AccessDeniedException("Stage " + stage.getStageOrder() + " requires Company Admin authority");
            }
        }
    }

    private void enforceWorkflowTemplateAuthority(Long companyId, UserPrincipal principal) {
        if (isPlatformAdmin(principal)) {
            return;
        }
        CompanyRole role = resolveCompanyRole(companyId, principal);
        if (role != CompanyRole.COMPANY_OWNER && role != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("Managing requisition workflow templates requires Company Owner or Company Admin authority");
        }
    }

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
        User user = getUser(principal);
        boolean member = companyMemberRepository.findByUserId(user.getId()).stream()
                .anyMatch(m -> m.getCompany() != null && m.getCompany().getId().equals(companyId) && m.getStatus() == CompanyMemberStatus.ACTIVE);
        if (!member) {
            throw new UnauthorizedException("Access denied: no active membership for company " + companyId);
        }
    }

    private CompanyRole resolveCompanyRole(Long companyId, UserPrincipal principal) {
        if (isPlatformAdmin(principal)) {
            return CompanyRole.COMPANY_OWNER;
        }
        User user = getUser(principal);
        return companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                .map(CompanyMember::getRole)
                .orElse(CompanyRole.HIRING_MANAGER);
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        if (principal == null) return false;
        User user = getUser(principal);
        return user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN;
    }

    private User getUser(UserPrincipal principal) {
        return userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user not found"));
    }

    private List<RequisitionApprovalStageDto> parseStagesJson(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<RequisitionApprovalStageDto>>() {});
        } catch (Exception e) {
            log.warn("Failed to parse stages JSON: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private void recordAudit(JobRequisition req, String action, String prevStatus, String newStatus, UserPrincipal principal, String notes) {
        User user = getUser(principal);
        CompanyRole role = resolveCompanyRole(req.getCompanyId(), principal);

        RequisitionAuditEntry audit = RequisitionAuditEntry.builder()
                .requisitionId(req.getId())
                .requisitionNumber(req.getRequisitionNumber())
                .companyId(req.getCompanyId())
                .action(action)
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .actorId(user.getId())
                .actorName(user.getName() != null ? user.getName() : user.getEmail())
                .actorEmail(user.getEmail())
                .actorRole(role.name())
                .notes(notes)
                .timestamp(LocalDateTime.now())
                .build();
        requisitionAuditRepository.save(audit);
    }

    private void invalidateCaches(Long companyId, Long jobPostingId) {
        try {
            if (companyId != null) {
                cacheInvalidationService.invalidateCompanyDashboard(companyId);
                if (jobPostingId != null) {
                    cacheInvalidationService.invalidateJobCache(companyId, jobPostingId);
                }
            }
        } catch (Exception ex) {
            log.warn("Failed cache invalidation: {}", ex.getMessage());
        }
    }
}
