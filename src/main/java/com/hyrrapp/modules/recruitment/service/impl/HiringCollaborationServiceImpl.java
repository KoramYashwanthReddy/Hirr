package com.hyrrapp.modules.recruitment.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.HiringDecision;
import com.hyrrapp.modules.recruitment.enums.ApprovalStatus;
import com.hyrrapp.modules.recruitment.enums.HiringDecisionStatus;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionRepository;
import com.hyrrapp.modules.recruitment.service.HiringCollaborationService;
import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class HiringCollaborationServiceImpl implements HiringCollaborationService {

    private final HiringDecisionRepository hiringDecisionRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final ObjectProvider<NotificationService> notificationServiceProvider;
    private final ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider;

    private User getAuthenticatedUser(String username) {
        return userRepository.findByEmail(username)
                .orElseThrow(() -> new UnauthorizedException("User not authenticated or does not exist"));
    }

    private boolean isCompanyApprover(User user, Long companyId) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        return memberships.stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .filter(m -> m.getCompany() != null && m.getCompany().getId().equals(companyId))
                .anyMatch(m -> m.getRole() == CompanyRole.COMPANY_OWNER || m.getRole() == CompanyRole.COMPANY_ADMIN);
    }

    @Override
    @Transactional
    public HiringDecisionDto recordDecision(Long companyId, HiringDecisionRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        JobApplication application = jobApplicationRepository.findById(request.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + request.getApplicationId()));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        boolean approver = isCompanyApprover(user, companyId);
        boolean requiresApproval = Boolean.TRUE.equals(request.getRequiresApproval()) || !approver;

        ApprovalStatus initialApproval = requiresApproval ? ApprovalStatus.PENDING_APPROVAL : ApprovalStatus.APPROVED;
        LocalDateTime decidedAt = requiresApproval ? null : LocalDateTime.now();

        HiringDecision decision = hiringDecisionRepository.findByApplicationId(application.getId())
                .orElse(HiringDecision.builder()
                        .applicationId(application.getId())
                        .jobId(application.getJobId())
                        .companyId(companyId)
                        .decisionMakerId(user.getId())
                        .decisionMakerName(user.getName() != null ? user.getName() : user.getEmail())
                        .build());

        decision.setDecision(request.getDecision());
        decision.setRecommendation(request.getRecommendation());
        decision.setRationale(request.getRationale());
        decision.setNotes(request.getNotes());
        decision.setRequiresApproval(requiresApproval);
        decision.setApprovalStatus(initialApproval);
        decision.setApproverId(request.getApproverId());
        decision.setDecidedAt(decidedAt);

        HiringDecision saved = hiringDecisionRepository.save(decision);

        // If auto-approved (decision maker is company owner/admin), update application status immediately
        if (!requiresApproval) {
            updateApplicationStatusOnDecision(application, request.getDecision(), request.getRationale(), user);
        }

        // Notification dispatch
        NotificationService notificationService = notificationServiceProvider.getIfAvailable();
        if (notificationService != null) {
            try {
                if (requiresApproval && request.getApproverId() != null) {
                    notificationService.createNotification(CreateNotificationCommand.builder()
                            .userId(request.getApproverId())
                            .type(NotificationType.GENERAL)
                            .title("Hiring Decision Approval Required")
                            .message("Hiring Manager " + user.getEmail() + " submitted a hiring decision for application #" + application.getId() + " requiring your approval.")
                            .relatedResourceType(RelatedResourceType.APPLICATION)
                            .relatedResourceId(application.getId())
                            .build());
                } else if (application.getAssignedRecruiterId() != null) {
                    notificationService.createNotification(CreateNotificationCommand.builder()
                            .userId(application.getAssignedRecruiterId())
                            .type(NotificationType.APPLICATION_STATUS_CHANGED)
                            .title("Hiring Decision Recorded")
                            .message("Hiring decision recorded for application #" + application.getId() + ": " + request.getDecision())
                            .relatedResourceType(RelatedResourceType.APPLICATION)
                            .relatedResourceId(application.getId())
                            .build());
                }
            } catch (Exception e) {
                log.warn("Failed to dispatch hiring decision notification: {}", e.getMessage());
            }
        }

        recordAuditLog("RECORD_HIRING_DECISION", companyId, "JOB_APPLICATION", application.getId(), user,
                "Hiring decision recorded: decision=" + request.getDecision() + ", requiresApproval=" + requiresApproval);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public HiringDecisionDto approveDecision(Long companyId, Long decisionId, HiringApprovalRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        if (!isCompanyApprover(user, companyId)) {
            throw new UnauthorizedException("Access denied: only Company Owners or Admins can approve hiring decisions");
        }

        HiringDecision decision = hiringDecisionRepository.findById(decisionId)
                .orElseThrow(() -> new ResourceNotFoundException("Hiring decision not found with id: " + decisionId));

        if (!companyId.equals(decision.getCompanyId())) {
            throw new UnauthorizedException("Access denied: decision does not belong to specified company");
        }

        JobApplication application = jobApplicationRepository.findById(decision.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + decision.getApplicationId()));

        boolean approved = Boolean.TRUE.equals(request.getApproved());
        if (approved) {
            decision.setApprovalStatus(ApprovalStatus.APPROVED);
            decision.setApprovedAt(LocalDateTime.now());
            decision.setApproverId(user.getId());
            decision.setApproverName(user.getName() != null ? user.getName() : user.getEmail());
            decision.setApprovalNotes(request.getApprovalNotes());
            decision.setDecidedAt(LocalDateTime.now());

            updateApplicationStatusOnDecision(application, decision.getDecision(), decision.getRationale(), user);
        } else {
            decision.setApprovalStatus(ApprovalStatus.REJECTED);
            decision.setApprovalNotes(request.getApprovalNotes());
            decision.setDecision(HiringDecisionStatus.ADDITIONAL_REVIEW_REQUIRED);
        }

        HiringDecision saved = hiringDecisionRepository.save(decision);

        // Notify original decision maker
        NotificationService notificationService = notificationServiceProvider.getIfAvailable();
        if (notificationService != null && decision.getDecisionMakerId() != null) {
            try {
                notificationService.createNotification(CreateNotificationCommand.builder()
                        .userId(decision.getDecisionMakerId())
                        .type(NotificationType.GENERAL)
                        .title("Hiring Decision " + (approved ? "Approved" : "Returned for Review"))
                        .message("Your hiring decision for application #" + application.getId() + " was " +
                                (approved ? "approved by " : "returned for review by ") + user.getEmail())
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(application.getId())
                        .build());
            } catch (Exception e) {
                log.warn("Failed to dispatch approval notification: {}", e.getMessage());
            }
        }

        recordAuditLog("APPROVE_HIRING_DECISION", companyId, "HIRING_DECISION", decisionId, user,
                "Hiring decision approval evaluated: approved=" + approved + ", notes=" + request.getApprovalNotes());

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public HiringDecisionDto overrideDecision(Long companyId, Long decisionId, HiringDecisionOverrideRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        if (!isCompanyApprover(user, companyId)) {
            throw new UnauthorizedException("Access denied: only Company Owners or Admins can override hiring decisions");
        }

        HiringDecision decision = hiringDecisionRepository.findById(decisionId)
                .orElseThrow(() -> new ResourceNotFoundException("Hiring decision not found with id: " + decisionId));

        if (!companyId.equals(decision.getCompanyId())) {
            throw new UnauthorizedException("Access denied: decision does not belong to specified company");
        }

        if (request.getOverrideReason() == null || request.getOverrideReason().isBlank()) {
            throw new BadRequestException("Documented override reason is required");
        }

        JobApplication application = jobApplicationRepository.findById(decision.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + decision.getApplicationId()));

        String originalDecisionStr = decision.getDecision() != null ? decision.getDecision().name() : "NONE";

        decision.setIsOverride(true);
        decision.setOriginalDecision(originalDecisionStr);
        decision.setOverrideReason(request.getOverrideReason());
        decision.setOverrideActorId(user.getId());
        decision.setDecision(request.getNewDecision());
        decision.setApprovalStatus(ApprovalStatus.APPROVED);
        decision.setDecidedAt(LocalDateTime.now());
        if (request.getNotes() != null) {
            decision.setNotes((decision.getNotes() != null ? decision.getNotes() + "\n" : "") +
                    "[Executive Override by " + user.getEmail() + "]: " + request.getNotes());
        }

        HiringDecision saved = hiringDecisionRepository.save(decision);

        updateApplicationStatusOnDecision(application, request.getNewDecision(), "Override: " + request.getOverrideReason(), user);

        recordAuditLog("OVERRIDE_HIRING_DECISION", companyId, "HIRING_DECISION", decisionId, user,
                "Executive override applied: from=" + originalDecisionStr + " to=" + request.getNewDecision() + ", reason=" + request.getOverrideReason());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public HiringDecisionDto getDecisionByApplication(Long companyId, Long applicationId) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + applicationId));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        HiringDecision decision = hiringDecisionRepository.findByApplicationId(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("No hiring decision recorded for application id: " + applicationId));

        return mapToDto(decision);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<HiringDecisionDto> getDecisions(Long companyId, HiringDecisionStatus decision, ApprovalStatus approvalStatus, Pageable pageable) {
        Page<HiringDecision> page;
        if (approvalStatus != null) {
            page = hiringDecisionRepository.findByCompanyIdAndApprovalStatus(companyId, approvalStatus, pageable);
        } else if (decision != null) {
            page = hiringDecisionRepository.findByCompanyIdAndDecision(companyId, decision, pageable);
        } else {
            page = hiringDecisionRepository.findByCompanyId(companyId, pageable);
        }

        return PageResponse.of(page.map(this::mapToDto));
    }

    private void updateApplicationStatusOnDecision(JobApplication application, HiringDecisionStatus decision, String rationale, User actor) {
        ApplicationStatus previousStatus = application.getStatus();
        ApplicationStatus newStatus = null;

        if (decision == HiringDecisionStatus.APPROVED) {
            newStatus = ApplicationStatus.OFFER;
        } else if (decision == HiringDecisionStatus.REJECTED) {
            newStatus = ApplicationStatus.REJECTED;
            application.setRejectionReason(rationale != null ? rationale : "Candidate rejected after collaborative review");
        }

        if (newStatus != null && newStatus != previousStatus) {
            application.setStatus(newStatus);
            ApplicationStatusHistory history = ApplicationStatusHistory.builder()
                    .application(application)
                    .previousStatus(previousStatus)
                    .newStatus(newStatus)
                    .changedAt(LocalDateTime.now())
                    .changedBy(actor)
                    .reason("Hiring decision executed: " + decision + (rationale != null ? " (" + rationale + ")" : ""))
                    .build();
            application.getStatusHistory().add(history);
            jobApplicationRepository.save(application);
        }
    }

    private void recordAuditLog(String action, Long companyId, String targetType, Long targetId, User actor, String details) {
        SuperAdminAuditLogRepository auditRepo = auditLogRepositoryProvider.getIfAvailable();
        if (auditRepo != null) {
            try {
                SuperAdminAuditLog audit = SuperAdminAuditLog.builder()
                        .action(action)
                        .category(AuditCategory.APPLICATION_LIFECYCLE.name())
                        .severity(AuditSeverity.INFO)
                        .actorEmail(actor.getEmail())
                        .actorId(actor.getId())
                        .tenantId(companyId)
                        .targetId(targetId)
                        .details(details)
                        .build();
                auditRepo.save(audit);
            } catch (Exception e) {
                log.warn("Failed to persist recruitment audit log: {}", e.getMessage());
            }
        }
    }

    private HiringDecisionDto mapToDto(HiringDecision d) {
        return HiringDecisionDto.builder()
                .id(d.getId())
                .applicationId(d.getApplicationId())
                .jobId(d.getJobId())
                .companyId(d.getCompanyId())
                .decisionMakerId(d.getDecisionMakerId())
                .decisionMakerName(d.getDecisionMakerName())
                .decision(d.getDecision())
                .recommendation(d.getRecommendation())
                .rationale(d.getRationale())
                .notes(d.getNotes())
                .requiresApproval(d.getRequiresApproval())
                .approvalStatus(d.getApprovalStatus())
                .approverId(d.getApproverId())
                .approverName(d.getApproverName())
                .approvalNotes(d.getApprovalNotes())
                .approvedAt(d.getApprovedAt())
                .isOverride(d.getIsOverride())
                .isOverridden(d.getIsOverride())
                .overrideReason(d.getOverrideReason())
                .originalDecision(d.getOriginalDecision())
                .overrideActorId(d.getOverrideActorId())
                .decidedAt(d.getDecidedAt())
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .build();
    }
}
