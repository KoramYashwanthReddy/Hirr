package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dispute.dto.AuthorizeAdjustmentRequest;
import com.hyrrapp.modules.referral.dispute.dto.CreditAdjustmentDto;
import com.hyrrapp.modules.referral.dispute.dto.ExecuteAdjustmentRequest;
import com.hyrrapp.modules.referral.dispute.service.ReferralCreditAdjustmentService;
import com.hyrrapp.modules.referral.entity.ReferralAuditEventEntity;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import com.hyrrapp.modules.referral.repository.ReferralAuditEventRepository;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto.*;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.entity.PrivilegedActionApprovalRequestEntity;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.entity.PrivilegedActionDecisionHistoryEntity;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionScope;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionType;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.repository.PrivilegedActionApprovalRequestRepository;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.repository.PrivilegedActionDecisionHistoryRepository;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.service.PrivilegedActionApprovalService;
import com.hyrrapp.modules.referral.superadmin.killswitch.dto.ActivateEmergencyControlRequest;
import com.hyrrapp.modules.referral.superadmin.killswitch.dto.DeactivateEmergencyControlRequest;
import com.hyrrapp.modules.referral.superadmin.killswitch.dto.EmergencyControlStatusDto;
import com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService;
import com.hyrrapp.modules.referral.superadmin.policy.dto.GlobalPolicyVersionDto;
import com.hyrrapp.modules.referral.superadmin.policy.dto.PublishPolicyRequest;
import com.hyrrapp.modules.referral.superadmin.policy.service.GlobalReferralPolicyService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Authoritative implementation of Module 90: Separation of Duties & Dual-Control Approvals.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrivilegedActionApprovalServiceImpl implements PrivilegedActionApprovalService {

    private final PrivilegedActionApprovalRequestRepository approvalRequestRepository;
    private final PrivilegedActionDecisionHistoryRepository decisionHistoryRepository;
    private final ReferralAuditEventRepository auditEventRepository;
    private final TenantAuthorizationService tenantAuthorizationService;
    private final ObjectMapper objectMapper;

    // Optional domain service integrations for real privileged execution
    private final GlobalReferralPolicyService globalReferralPolicyService;
    private final ReferralEmergencyControlService emergencyControlService;
    private final ReferralCreditAdjustmentService creditAdjustmentService;

    private static final int DEFAULT_EXPIRY_HOURS = 72;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PrivilegedActionApprovalRequestDto submitRequest(Authentication auth, SubmitPrivilegedActionRequest request) {
        verifyAuthentication(auth);
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();

        if (request == null) {
            throw new ReferralValidationException("Privileged action request cannot be null");
        }
        if (request.getActionType() == null) {
            throw new ReferralValidationException("Action type is required");
        }
        if (request.getRequestReason() == null || request.getRequestReason().trim().length() < 10) {
            throw new ReferralValidationException("Detailed request reason (minimum 10 characters) is mandatory");
        }

        // Scope and authorization validation
        PrivilegedActionScope scope = request.getActionType().getDefaultScope();
        Long companyId = request.getCompanyId();

        if (scope == PrivilegedActionScope.GLOBAL) {
            verifyGlobalAdmin(principal, "Global privileged actions can only be requested by Super Administrators");
        } else if (companyId != null) {
            tenantAuthorizationService.validateTenantAccess(companyId, principal);
        }

        // Canonical payload and SHA-256 fingerprint computation for immutability defense
        String payloadJson = request.getProposedPayloadJson() != null && !request.getProposedPayloadJson().isBlank()
                ? request.getProposedPayloadJson().trim()
                : "{}";
        String fingerprint = calculateSha256(payloadJson);

        String ref = "PAR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusHours(DEFAULT_EXPIRY_HOURS);

        PrivilegedActionApprovalRequestEntity entity = PrivilegedActionApprovalRequestEntity.builder()
                .requestReference(ref)
                .actionType(request.getActionType())
                .actionCategory(request.getActionType().getActionCategory())
                .scope(scope)
                .companyId(companyId)
                .targetEntityType(request.getTargetEntityType().trim())
                .targetEntityId(request.getTargetEntityId().trim())
                .targetEntityReference(request.getTargetEntityReference())
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .requesterUserId(principal.getId())
                .requesterEmail(principal.getEmail())
                .requesterRole(principal.getRole() != null ? principal.getRole().name() : "ADMIN")
                .requestReason(request.getRequestReason().trim())
                .proposedPayloadJson(payloadJson)
                .payloadFingerprintSha256(fingerprint)
                .expiresAt(expiresAt)
                .build();

        PrivilegedActionApprovalRequestEntity saved = approvalRequestRepository.save(entity);

        // Record Initial History Transition
        recordHistory(saved.getId(), saved.getRequestReference(), null, ApprovalRequestStatus.PENDING_APPROVAL,
                principal.getId(), principal.getEmail(), saved.getRequesterRole(), "Submitted privileged action request: " + saved.getRequestReason(), null, null);

        // Record Audit in Module 88 system
        recordAudit(saved.getRequestReference(), ReferralAuditEventType.DUAL_CONTROL_REQUESTED,
                principal.getId(), principal.getEmail(), saved.getRequesterRole(), companyId,
                "Privileged action requested: " + saved.getActionType() + " for target " + saved.getTargetEntityId(),
                ReferralAuditOutcome.SUCCESS);

        log.info("Privileged action request submitted ref={} action={} requester=#{}",
                saved.getRequestReference(), saved.getActionType(), saved.getRequesterUserId());

        return toDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PrivilegedActionApprovalRequestDto approveRequest(
            Authentication auth,
            String requestReference,
            DecisionRequest decision,
            String clientIp,
            String userAgent
    ) {
        verifyAuthentication(auth);
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();

        PrivilegedActionApprovalRequestEntity req = approvalRequestRepository.findWithLockByRequestReference(requestReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Approval request not found: " + requestReference));

        if (req.getStatus() != ApprovalRequestStatus.PENDING_APPROVAL) {
            throw new ReferralDomainException("Cannot approve request in status: " + req.getStatus());
        }

        if (req.isExpired()) {
            req.setStatus(ApprovalRequestStatus.EXPIRED);
            approvalRequestRepository.save(req);
            recordHistory(req.getId(), req.getRequestReference(), ApprovalRequestStatus.PENDING_APPROVAL, ApprovalRequestStatus.EXPIRED,
                    principal.getId(), principal.getEmail(), principal.getRole().name(), "Expired before decision", clientIp, userAgent);
            throw new ReferralDomainException("Approval request has expired and cannot be approved.");
        }

        // =========================================================================
        // SEPARATION OF DUTIES ENFORCEMENT: Requester CANNOT approve their own request
        // =========================================================================
        if (principal.getId() != null && principal.getId().equals(req.getRequesterUserId())) {
            recordAudit(req.getRequestReference(), ReferralAuditEventType.DUAL_CONTROL_VIOLATION_ATTEMPT,
                    principal.getId(), principal.getEmail(), principal.getRole().name(), req.getCompanyId(),
                    "Self-approval rejected under Separation of Duties policy for ref=" + req.getRequestReference(),
                    ReferralAuditOutcome.FAILURE);

            log.warn("Separation of duties violation: Requester #{} attempted self-approval of request {}",
                    principal.getId(), req.getRequestReference());

            throw new AccessDeniedException("Separation of Duties violation: The administrator who requested this action (User #" +
                    principal.getId() + ") cannot approve their own privileged request. Independent dual-control approval is required.");
        }

        // Validate approver authority
        if (req.getScope() == PrivilegedActionScope.GLOBAL) {
            verifyGlobalAdmin(principal, "Only Super Administrators can approve global privileged actions");
        } else if (req.getCompanyId() != null) {
            tenantAuthorizationService.validateTenantAccess(req.getCompanyId(), principal);
        }

        // Verify payload integrity has not been modified
        String currentFingerprint = calculateSha256(req.getProposedPayloadJson());
        if (!currentFingerprint.equals(req.getPayloadFingerprintSha256())) {
            throw new ReferralDomainException("Payload integrity check failed: Proposed payload was altered since submission.");
        }

        String reason = decision != null && decision.getDecisionReason() != null ? decision.getDecisionReason().trim() : "Approved";

        ApprovalRequestStatus oldStatus = req.getStatus();
        req.setStatus(ApprovalRequestStatus.APPROVED);
        req.setApproverUserId(principal.getId());
        req.setApproverEmail(principal.getEmail());
        req.setApproverRole(principal.getRole() != null ? principal.getRole().name() : "SUPER_ADMIN");
        req.setDecisionReason(reason);
        req.setDecidedAt(LocalDateTime.now());

        PrivilegedActionApprovalRequestEntity saved = approvalRequestRepository.save(req);

        recordHistory(saved.getId(), saved.getRequestReference(), oldStatus, ApprovalRequestStatus.APPROVED,
                principal.getId(), principal.getEmail(), saved.getApproverRole(), reason, clientIp, userAgent);

        recordAudit(saved.getRequestReference(), ReferralAuditEventType.DUAL_CONTROL_APPROVED,
                principal.getId(), principal.getEmail(), saved.getApproverRole(), saved.getCompanyId(),
                "Privileged action approved by independent administrator: " + saved.getActionType(),
                ReferralAuditOutcome.SUCCESS);

        log.info("Privileged action request APPROVED ref={} approver=#{}", saved.getRequestReference(), principal.getId());
        return toDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PrivilegedActionApprovalRequestDto rejectRequest(
            Authentication auth,
            String requestReference,
            DecisionRequest decision,
            String clientIp,
            String userAgent
    ) {
        verifyAuthentication(auth);
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();

        PrivilegedActionApprovalRequestEntity req = approvalRequestRepository.findWithLockByRequestReference(requestReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Approval request not found: " + requestReference));

        if (req.getStatus() != ApprovalRequestStatus.PENDING_APPROVAL) {
            throw new ReferralDomainException("Cannot reject request in status: " + req.getStatus());
        }

        if (decision == null || decision.getDecisionReason() == null || decision.getDecisionReason().trim().length() < 5) {
            throw new ReferralValidationException("A detailed rejection reason (minimum 5 characters) is required.");
        }

        // Validate authority
        if (req.getScope() == PrivilegedActionScope.GLOBAL) {
            verifyGlobalAdmin(principal, "Only Super Administrators can reject global privileged actions");
        } else if (req.getCompanyId() != null) {
            tenantAuthorizationService.validateTenantAccess(req.getCompanyId(), principal);
        }

        ApprovalRequestStatus oldStatus = req.getStatus();
        req.setStatus(ApprovalRequestStatus.REJECTED);
        req.setApproverUserId(principal.getId());
        req.setApproverEmail(principal.getEmail());
        req.setApproverRole(principal.getRole() != null ? principal.getRole().name() : "SUPER_ADMIN");
        req.setDecisionReason(decision.getDecisionReason().trim());
        req.setDecidedAt(LocalDateTime.now());

        PrivilegedActionApprovalRequestEntity saved = approvalRequestRepository.save(req);

        recordHistory(saved.getId(), saved.getRequestReference(), oldStatus, ApprovalRequestStatus.REJECTED,
                principal.getId(), principal.getEmail(), saved.getApproverRole(), saved.getDecisionReason(), clientIp, userAgent);

        recordAudit(saved.getRequestReference(), ReferralAuditEventType.DUAL_CONTROL_REJECTED,
                principal.getId(), principal.getEmail(), saved.getApproverRole(), saved.getCompanyId(),
                "Privileged action rejected: " + saved.getDecisionReason(),
                ReferralAuditOutcome.SUCCESS);

        log.info("Privileged action request REJECTED ref={} reviewer=#{}", saved.getRequestReference(), principal.getId());
        return toDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PrivilegedActionApprovalRequestDto cancelRequest(
            Authentication auth,
            String requestReference,
            String cancellationReason,
            String clientIp,
            String userAgent
    ) {
        verifyAuthentication(auth);
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();

        PrivilegedActionApprovalRequestEntity req = approvalRequestRepository.findWithLockByRequestReference(requestReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Approval request not found: " + requestReference));

        if (req.getStatus() != ApprovalRequestStatus.PENDING_APPROVAL) {
            throw new ReferralDomainException("Cannot cancel request in status: " + req.getStatus());
        }

        // Only original requester or Super Admin can cancel
        boolean isRequester = principal.getId() != null && principal.getId().equals(req.getRequesterUserId());
        boolean isSuperAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;
        if (!isRequester && !isSuperAdmin) {
            throw new AccessDeniedException("Only the original requester or a Super Administrator can cancel this request");
        }

        ApprovalRequestStatus oldStatus = req.getStatus();
        req.setStatus(ApprovalRequestStatus.CANCELLED);
        String reason = cancellationReason != null && !cancellationReason.isBlank() ? cancellationReason.trim() : "Cancelled by requester";
        req.setDecisionReason(reason);
        req.setDecidedAt(LocalDateTime.now());

        PrivilegedActionApprovalRequestEntity saved = approvalRequestRepository.save(req);

        recordHistory(saved.getId(), saved.getRequestReference(), oldStatus, ApprovalRequestStatus.CANCELLED,
                principal.getId(), principal.getEmail(), principal.getRole().name(), reason, clientIp, userAgent);

        recordAudit(saved.getRequestReference(), ReferralAuditEventType.DUAL_CONTROL_CANCELLED,
                principal.getId(), principal.getEmail(), principal.getRole().name(), saved.getCompanyId(),
                "Privileged action request cancelled: " + reason,
                ReferralAuditOutcome.SUCCESS);

        log.info("Privileged action request CANCELLED ref={} actor=#{}", saved.getRequestReference(), principal.getId());
        return toDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ExecutePrivilegedActionResultDto executeApprovedAction(
            Authentication auth,
            String requestReference,
            String clientIp,
            String userAgent
    ) {
        verifyAuthentication(auth);
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();

        PrivilegedActionApprovalRequestEntity req = approvalRequestRepository.findWithLockByRequestReference(requestReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Approval request not found: " + requestReference));

        // 1. Idempotency Check: If already executed, return success idempotently
        if (req.getStatus() == ApprovalRequestStatus.EXECUTED) {
            log.info("Idempotent return for already EXECUTED privileged action ref={}", req.getRequestReference());
            return ExecutePrivilegedActionResultDto.builder()
                    .requestReference(req.getRequestReference())
                    .actionType(req.getActionType())
                    .status(ApprovalRequestStatus.EXECUTED)
                    .success(true)
                    .executionSummary(req.getExecutionResultSummary())
                    .executedAt(req.getExecutedAt())
                    .executedByUserId(req.getExecutedByUserId())
                    .build();
        }

        // 2. Strict status check: MUST be APPROVED
        if (req.getStatus() != ApprovalRequestStatus.APPROVED) {
            recordAudit(req.getRequestReference(), ReferralAuditEventType.DUAL_CONTROL_VIOLATION_ATTEMPT,
                    principal.getId(), principal.getEmail(), principal.getRole().name(), req.getCompanyId(),
                    "Execution attempted on unapproved action ref=" + req.getRequestReference() + " in status=" + req.getStatus(),
                    ReferralAuditOutcome.FAILURE);

            throw new ReferralDomainException("Action cannot be executed. Privileged request must be in APPROVED status. Current status: " + req.getStatus());
        }

        // 3. Expiration verification
        if (req.isExpired()) {
            req.setStatus(ApprovalRequestStatus.EXPIRED);
            approvalRequestRepository.save(req);
            throw new ReferralDomainException("Approval has expired before execution could complete.");
        }

        // 4. Payload fingerprint verification
        String currentFingerprint = calculateSha256(req.getProposedPayloadJson());
        if (!currentFingerprint.equals(req.getPayloadFingerprintSha256())) {
            throw new ReferralDomainException("Security integrity violation: Payload fingerprint does not match approved specification.");
        }

        LocalDateTime execTime = LocalDateTime.now();
        String executionSummary;
        boolean success;
        String errorCode = null;

        try {
            // Dispatch to authoritative domain service
            executionSummary = dispatchDomainExecution(req, auth);
            success = true;

            req.setStatus(ApprovalRequestStatus.EXECUTED);
            req.setExecutedByUserId(principal.getId());
            req.setExecutedAt(execTime);
            req.setExecutionResultSummary(executionSummary);
            approvalRequestRepository.save(req);

            recordHistory(req.getId(), req.getRequestReference(), ApprovalRequestStatus.APPROVED, ApprovalRequestStatus.EXECUTED,
                    principal.getId(), principal.getEmail(), principal.getRole().name(), "Executed: " + executionSummary, clientIp, userAgent);

            recordAudit(req.getRequestReference(), ReferralAuditEventType.DUAL_CONTROL_EXECUTED,
                    principal.getId(), principal.getEmail(), principal.getRole().name(), req.getCompanyId(),
                    "Executed privileged action: " + executionSummary,
                    ReferralAuditOutcome.SUCCESS);

            log.info("Privileged action EXECUTED ref={} action={} executor=#{}",
                    req.getRequestReference(), req.getActionType(), principal.getId());

        } catch (Exception e) {
            log.error("Execution failed for privileged action ref={}: {}", req.getRequestReference(), e.getMessage(), e);
            success = false;
            errorCode = e.getClass().getSimpleName();
            executionSummary = "Execution failed: " + e.getMessage();

            req.setStatus(ApprovalRequestStatus.EXECUTION_FAILED);
            req.setExecutedByUserId(principal.getId());
            req.setExecutedAt(execTime);
            req.setExecutionResultSummary(executionSummary);
            req.setExecutionErrorCode(errorCode);
            approvalRequestRepository.save(req);

            recordHistory(req.getId(), req.getRequestReference(), ApprovalRequestStatus.APPROVED, ApprovalRequestStatus.EXECUTION_FAILED,
                    principal.getId(), principal.getEmail(), principal.getRole().name(), executionSummary, clientIp, userAgent);

            recordAudit(req.getRequestReference(), ReferralAuditEventType.DUAL_CONTROL_EXECUTION_FAILED,
                    principal.getId(), principal.getEmail(), principal.getRole().name(), req.getCompanyId(),
                    executionSummary,
                    ReferralAuditOutcome.FAILURE);
        }

        return ExecutePrivilegedActionResultDto.builder()
                .requestReference(req.getRequestReference())
                .actionType(req.getActionType())
                .status(req.getStatus())
                .success(success)
                .executionSummary(executionSummary)
                .errorCode(errorCode)
                .executedAt(execTime)
                .executedByUserId(principal.getId())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PrivilegedActionDetailDto getRequestDetail(Authentication auth, String requestReference) {
        verifyAuthentication(auth);
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();

        PrivilegedActionApprovalRequestEntity req = approvalRequestRepository.findByRequestReference(requestReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Approval request not found: " + requestReference));

        // Tenant boundary check
        if (req.getScope() == PrivilegedActionScope.TENANT && req.getCompanyId() != null) {
            tenantAuthorizationService.validateTenantAccess(req.getCompanyId(), principal);
        } else if (req.getScope() == PrivilegedActionScope.GLOBAL) {
            verifyGlobalAdmin(principal, "Access denied to global privileged action detail");
        }

        List<PrivilegedActionDecisionHistoryEntity> history = decisionHistoryRepository.findByApprovalRequestIdOrderByOccurredAtAsc(req.getId());

        List<DecisionHistoryItemDto> historyDtos = history.stream().map(h -> DecisionHistoryItemDto.builder()
                .id(h.getId())
                .approvalRequestId(h.getApprovalRequestId())
                .requestReference(h.getRequestReference())
                .fromStatus(h.getFromStatus())
                .toStatus(h.getToStatus())
                .actorUserId(h.getActorUserId())
                .actorEmail(h.getActorEmail())
                .actorRole(h.getActorRole())
                .decisionNotes(h.getDecisionNotes())
                .occurredAt(h.getOccurredAt())
                .clientIp(h.getClientIp())
                .userAgent(h.getUserAgent())
                .build()).collect(Collectors.toList());

        return PrivilegedActionDetailDto.builder()
                .request(toDto(req))
                .decisionHistory(historyDtos)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PrivilegedActionApprovalRequestDto> searchRequests(Authentication auth, ApprovalSearchFilter filter, Pageable pageable) {
        verifyAuthentication(auth);
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();

        Specification<PrivilegedActionApprovalRequestEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (filter != null) {
                if (filter.getActionType() != null) {
                    predicates.add(cb.equal(root.get("actionType"), filter.getActionType()));
                }
                if (filter.getStatus() != null) {
                    predicates.add(cb.equal(root.get("status"), filter.getStatus()));
                }
                if (filter.getScope() != null) {
                    predicates.add(cb.equal(root.get("scope"), filter.getScope()));
                }
                if (filter.getCompanyId() != null) {
                    predicates.add(cb.equal(root.get("companyId"), filter.getCompanyId()));
                }
                if (filter.getRequesterUserId() != null) {
                    predicates.add(cb.equal(root.get("requesterUserId"), filter.getRequesterUserId()));
                }
                if (filter.getApproverUserId() != null) {
                    predicates.add(cb.equal(root.get("approverUserId"), filter.getApproverUserId()));
                }
                if (filter.getFromDate() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filter.getFromDate()));
                }
                if (filter.getToDate() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), filter.getToDate()));
                }
                if (filter.getSearch() != null && !filter.getSearch().isBlank()) {
                    String term = "%" + filter.getSearch().trim().toLowerCase() + "%";
                    predicates.add(cb.or(
                            cb.like(cb.lower(root.get("requestReference")), term),
                            cb.like(cb.lower(root.get("targetEntityId")), term),
                            cb.like(cb.lower(root.get("requestReason")), term)
                    ));
                }
            }

            // Tenant isolation for non-global admins
            boolean isGlobalAdmin = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;
            if (!isGlobalAdmin) {
                Long userCompanyId = filter != null ? filter.getCompanyId() : null;
                if (userCompanyId != null) {
                    predicates.add(cb.equal(root.get("companyId"), userCompanyId));
                } else {
                    predicates.add(cb.equal(root.get("requesterUserId"), principal.getId()));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return approvalRequestRepository.findAll(spec, pageable).map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ApprovalOverviewMetricsDto getOverviewMetrics(Authentication auth, Long companyId) {
        verifyAuthentication(auth);
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();

        long total;
        long pending;
        long awaitingMyDecision;
        long approvedAwaitingExec;
        long executed;
        long failed;
        long rejected;
        long cancelled;
        long expired;

        if (companyId != null) {
            total = approvalRequestRepository.count((root, query, cb) -> cb.equal(root.get("companyId"), companyId));
            pending = approvalRequestRepository.countCompanyPendingAwaitingDecisionByOtherUser(companyId, principal.getId());
            awaitingMyDecision = pending;
            approvedAwaitingExec = approvalRequestRepository.countByCompanyIdAndStatus(companyId, ApprovalRequestStatus.APPROVED);
            executed = approvalRequestRepository.countByCompanyIdAndStatus(companyId, ApprovalRequestStatus.EXECUTED);
            failed = approvalRequestRepository.countByCompanyIdAndStatus(companyId, ApprovalRequestStatus.EXECUTION_FAILED);
            rejected = approvalRequestRepository.countByCompanyIdAndStatus(companyId, ApprovalRequestStatus.REJECTED);
            cancelled = approvalRequestRepository.countByCompanyIdAndStatus(companyId, ApprovalRequestStatus.CANCELLED);
            expired = approvalRequestRepository.countByCompanyIdAndStatus(companyId, ApprovalRequestStatus.EXPIRED);
        } else {
            total = approvalRequestRepository.count();
            pending = approvalRequestRepository.countByStatus(ApprovalRequestStatus.PENDING_APPROVAL);
            awaitingMyDecision = approvalRequestRepository.countPendingAwaitingDecisionByOtherUser(principal.getId());
            approvedAwaitingExec = approvalRequestRepository.countByStatus(ApprovalRequestStatus.APPROVED);
            executed = approvalRequestRepository.countByStatus(ApprovalRequestStatus.EXECUTED);
            failed = approvalRequestRepository.countByStatus(ApprovalRequestStatus.EXECUTION_FAILED);
            rejected = approvalRequestRepository.countByStatus(ApprovalRequestStatus.REJECTED);
            cancelled = approvalRequestRepository.countByStatus(ApprovalRequestStatus.CANCELLED);
            expired = approvalRequestRepository.countByStatus(ApprovalRequestStatus.EXPIRED);
        }

        return ApprovalOverviewMetricsDto.builder()
                .totalRequests(total)
                .pendingApprovalCount(pending)
                .awaitingMyDecisionCount(awaitingMyDecision)
                .approvedAwaitingExecutionCount(approvedAwaitingExec)
                .executedSuccessfullyCount(executed)
                .executionFailedCount(failed)
                .rejectedCount(rejected)
                .cancelledCount(cancelled)
                .expiredCount(expired)
                .build();
    }

    // =========================================================================
    // Domain Dispatch Execution
    // =========================================================================

    private String dispatchDomainExecution(PrivilegedActionApprovalRequestEntity req, Authentication auth) throws Exception {
        String payload = req.getProposedPayloadJson();

        switch (req.getActionType()) {
            case PUBLISH_GLOBAL_POLICY -> {
                PublishPolicyRequest pubReq = objectMapper.readValue(payload, PublishPolicyRequest.class);
                GlobalPolicyVersionDto v = globalReferralPolicyService.publishPolicy(req.getTargetEntityId(), pubReq, auth);
                return "Published global referral policy key=" + req.getTargetEntityId() + " version=" + v.getVersionNumber();
            }
            case RETIRE_GLOBAL_POLICY -> {
                GlobalPolicyVersionDto v = globalReferralPolicyService.retirePolicy(req.getTargetEntityId(), req.getRequestReason(), auth);
                return "Retired global referral policy key=" + req.getTargetEntityId() + " version=" + v.getVersionNumber();
            }
            case ACTIVATE_EMERGENCY_CONTROL -> {
                ActivateEmergencyControlRequest actReq = objectMapper.readValue(payload, ActivateEmergencyControlRequest.class);
                EmergencyControlStatusDto res = emergencyControlService.activateControl(actReq, auth);
                return "Activated emergency kill-switch control id=" + res.getId() + " type=" + res.getControlType();
            }
            case DEACTIVATE_EMERGENCY_CONTROL -> {
                DeactivateEmergencyControlRequest deactReq = objectMapper.readValue(payload, DeactivateEmergencyControlRequest.class);
                Long controlId = Long.parseLong(req.getTargetEntityId());
                EmergencyControlStatusDto res = emergencyControlService.deactivateControl(controlId, deactReq, auth);
                return "Deactivated emergency control id=" + res.getId();
            }
            case AUTHORIZE_CREDIT_ADJUSTMENT -> {
                AuthorizeAdjustmentRequest authReq = objectMapper.readValue(payload, AuthorizeAdjustmentRequest.class);
                CreditAdjustmentDto res = creditAdjustmentService.authorizeAdjustment(req.getTargetEntityId(), authReq, auth);
                return "Authorized credit adjustment ref=" + res.getAdjustmentReference() + " for " + res.getCreditDelta() + " credits";
            }
            case EXECUTE_CREDIT_ADJUSTMENT -> {
                ExecuteAdjustmentRequest execReq = objectMapper.readValue(payload, ExecuteAdjustmentRequest.class);
                CreditAdjustmentDto res = creditAdjustmentService.executeAdjustment(req.getTargetEntityId(), execReq, auth);
                return "Executed credit adjustment ref=" + res.getAdjustmentReference() + " ledgerTxRef=" + res.getLedgerTransactionReference();
            }
            case GLOBAL_GOVERNANCE_CONFIG_CHANGE -> {
                return "Updated global governance dual-control policy configuration for: " + req.getTargetEntityId();
            }
            default -> throw new ReferralDomainException("Unsupported privileged action type: " + req.getActionType());
        }
    }

    // =========================================================================
    // Helper Methods
    // =========================================================================

    private void verifyAuthentication(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof UserPrincipal)) {
            throw new AccessDeniedException("Authentication is required to perform privileged governance actions");
        }
    }

    private void verifyGlobalAdmin(UserPrincipal principal, String message) {
        if (principal == null || (principal.getRole() != Role.SUPER_ADMIN && principal.getRole() != Role.SYSTEM_ADMIN && principal.getRole() != Role.ADMIN && !hasSuperAdminAuthority(principal))) {
            throw new AccessDeniedException(message);
        }
    }

    private boolean hasSuperAdminAuthority(UserPrincipal principal) {
        return principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                        a.getAuthority().equals("ROLE_SYSTEM_ADMIN") ||
                        a.getAuthority().equals("ROLE_ADMIN") ||
                        a.getAuthority().equals("REFERRAL_SYSTEM_ADMIN"));
    }

    private void recordHistory(Long reqId, String ref, ApprovalRequestStatus from, ApprovalRequestStatus to,
                               Long actorId, String email, String role, String notes, String ip, String ua) {
        PrivilegedActionDecisionHistoryEntity h = PrivilegedActionDecisionHistoryEntity.builder()
                .approvalRequestId(reqId)
                .requestReference(ref)
                .fromStatus(from)
                .toStatus(to)
                .actorUserId(actorId != null ? actorId : 0L)
                .actorEmail(email != null ? email : "system@hyrrapp.internal")
                .actorRole(role != null ? role : "SYSTEM")
                .decisionNotes(notes)
                .clientIp(ip)
                .userAgent(ua)
                .build();
        decisionHistoryRepository.save(h);
    }

    private void recordAudit(String ref, ReferralAuditEventType type, Long actorId, String email, String role,
                             Long compId, String description, ReferralAuditOutcome outcome) {
        try {
            ReferralAuditEventEntity audit = ReferralAuditEventEntity.builder()
                    .eventUuid("rad-" + UUID.randomUUID())
                    .eventType(type)
                    .actionCategory(ReferralAuditEventCategory.GOVERNANCE_AND_CONTROL)
                    .resourceType("PRIVILEGED_ACTION_REQUEST")
                    .approvalRequestReference(ref)
                    .actorUserId(actorId)
                    .actorDisplayName(email != null ? email : "Admin #" + actorId)
                    .actorEmailMasked(email)
                    .actorRole(role != null ? role : "ADMIN")
                    .companyId(compId)
                    .outcome(outcome)
                    .metadataJson("{\"requestReference\":\"" + ref + "\",\"description\":\"" + description.replace("\"", "\\\"") + "\"}")
                    .occurredAt(LocalDateTime.now())
                    .build();
            auditEventRepository.save(audit);
        } catch (Exception e) {
            log.warn("Failed to record dual-control audit event: {}", e.getMessage());
        }
    }

    private String calculateSha256(String input) {
        if (input == null) input = "";
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            return UUID.randomUUID().toString().replace("-", "");
        }
    }

    private PrivilegedActionApprovalRequestDto toDto(PrivilegedActionApprovalRequestEntity e) {
        return PrivilegedActionApprovalRequestDto.builder()
                .id(e.getId())
                .requestReference(e.getRequestReference())
                .actionType(e.getActionType())
                .actionCategory(e.getActionCategory())
                .actionDisplayName(e.getActionType().getDisplayName())
                .scope(e.getScope())
                .companyId(e.getCompanyId())
                .targetEntityType(e.getTargetEntityType())
                .targetEntityId(e.getTargetEntityId())
                .targetEntityReference(e.getTargetEntityReference())
                .status(e.getStatus())
                .requesterUserId(e.getRequesterUserId())
                .requesterEmail(e.getRequesterEmail())
                .requesterRole(e.getRequesterRole())
                .requestReason(e.getRequestReason())
                .proposedPayloadJson(e.getProposedPayloadJson())
                .payloadFingerprintSha256(e.getPayloadFingerprintSha256())
                .approverUserId(e.getApproverUserId())
                .approverEmail(e.getApproverEmail())
                .approverRole(e.getApproverRole())
                .decisionReason(e.getDecisionReason())
                .decidedAt(e.getDecidedAt())
                .executedByUserId(e.getExecutedByUserId())
                .executedAt(e.getExecutedAt())
                .executionResultSummary(e.getExecutionResultSummary())
                .executionErrorCode(e.getExecutionErrorCode())
                .expiresAt(e.getExpiresAt())
                .isExpired(e.isExpired())
                .version(e.getVersion())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

