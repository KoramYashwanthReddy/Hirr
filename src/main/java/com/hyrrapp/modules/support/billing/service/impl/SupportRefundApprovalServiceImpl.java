package com.hyrrapp.modules.support.billing.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.RefundApprovalPolicyDto;
import com.hyrrapp.modules.support.billing.dto.RefundApprovalResponse;
import com.hyrrapp.modules.support.billing.dto.SubmitRefundApprovalRequest;
import com.hyrrapp.modules.support.billing.entity.SupportRefundApprovalEntity;
import com.hyrrapp.modules.support.billing.entity.SupportRefundApprovalPolicyEntity;
import com.hyrrapp.modules.support.billing.entity.SupportRefundRequestEntity;
import com.hyrrapp.modules.support.billing.repository.SupportRefundApprovalPolicyRepository;
import com.hyrrapp.modules.support.billing.repository.SupportRefundApprovalRepository;
import com.hyrrapp.modules.support.billing.repository.SupportRefundRequestRepository;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.SupportRefundApprovalService;
import com.hyrrapp.modules.support.billing.service.SupportRefundAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class SupportRefundApprovalServiceImpl implements SupportRefundApprovalService {

    private final SupportRefundRequestRepository refundRequestRepository;
    private final SupportRefundApprovalRepository approvalRepository;
    private final SupportRefundApprovalPolicyRepository policyRepository;
    private final SupportRefundAuditService auditService;
    private final BillingSecretSanitizer sanitizer;

    @Override
    @Transactional
    public RefundApprovalResponse submitApproval(Long refundRequestId, SubmitRefundApprovalRequest request, UserPrincipal principal) {
        SupportRefundRequestEntity refundRequest = refundRequestRepository.findById(refundRequestId)
                .orElseThrow(() -> new IllegalArgumentException("Refund request not found with ID: " + refundRequestId));

        if (!"AWAITING_APPROVAL".equalsIgnoreCase(refundRequest.getStatus()) &&
            !"UNDER_INVESTIGATION".equalsIgnoreCase(refundRequest.getStatus())) {
            throw new IllegalStateException("Refund request is not awaiting approval. Current status: " + refundRequest.getStatus());
        }

        String actorId = principal != null ? String.valueOf(principal.getId()) : "102";
        String actorName = principal != null ? principal.getUsername() : "Billing Approver";
        String actorRole = principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority()
                : "ROLE_BILLING_SUPPORT_SPECIALIST";

        // Separation of duties check 1: Requester cannot approve their own refund request
        if (actorId.equalsIgnoreCase(refundRequest.getRequestedByUserId())) {
            log.warn("Separation of duties violation: Requester {} attempted to approve refund request {}",
                    actorId, refundRequest.getRefundRequestReference());
            throw new SecurityException("Separation of duties violation: Requester cannot approve their own refund request");
        }

        // Separation of duties check 2: Same approver cannot approve multiple levels
        Optional<SupportRefundApprovalEntity> prior = approvalRepository.findByRefundRequestIdAndApproverId(refundRequestId, actorId);
        if (prior.isPresent()) {
            log.warn("Separation of duties violation: Approver {} has already approved a level for refund request {}",
                    actorId, refundRequest.getRefundRequestReference());
            throw new SecurityException("Separation of duties violation: Approver has already participated in this approval workflow");
        }

        String decision = request.getDecision().toUpperCase().trim();
        String reference = String.format("RAPPR-%d-%04d", LocalDate.now().getYear(),
                (int) (Math.random() * 9000) + 1000);

        String policyCode = resolvePolicyCode(refundRequest.getApprovalPolicyId());
        String fromStatus = refundRequest.getStatus();

        if ("REJECTED".equals(decision)) {
            refundRequest.setStatus("REJECTED");
            refundRequest.setRejectionReason(sanitizer.sanitize(request.getDecisionReason()));
            refundRequest.setUpdatedAt(LocalDateTime.now());
            refundRequestRepository.save(refundRequest);

            SupportRefundApprovalEntity approvalEntity = SupportRefundApprovalEntity.builder()
                    .approvalReference(reference)
                    .refundRequestId(refundRequestId)
                    .approvalLevel(refundRequest.getCurrentApprovalLevel() + 1)
                    .approverId(actorId)
                    .approverName(actorName)
                    .approverRole(actorRole)
                    .decision("REJECTED")
                    .decisionReason(sanitizer.sanitize(request.getDecisionReason()))
                    .policyApplied(policyCode)
                    .decidedAt(LocalDateTime.now())
                    .build();
            SupportRefundApprovalEntity savedApproval = approvalRepository.save(approvalEntity);

            auditService.logRefundEvent(refundRequestId, null, "REFUND_REJECTED",
                    fromStatus, "REJECTED", actorId, actorName,
                    "Refund request rejected at level " + approvalEntity.getApprovalLevel() + ": " + request.getDecisionReason(),
                    null);

            return toDto(savedApproval);
        } else if ("APPROVED".equals(decision)) {
            int nextLevel = refundRequest.getCurrentApprovalLevel() + 1;
            refundRequest.setCurrentApprovalLevel(nextLevel);

            boolean fullyApproved = nextLevel >= refundRequest.getRequiredApprovalLevels();
            if (fullyApproved) {
                refundRequest.setStatus("APPROVED");
                refundRequest.setApprovedAmount(refundRequest.getRequestedAmount());
            } else {
                refundRequest.setStatus("AWAITING_APPROVAL");
            }
            refundRequest.setUpdatedAt(LocalDateTime.now());
            refundRequestRepository.save(refundRequest);

            SupportRefundApprovalEntity approvalEntity = SupportRefundApprovalEntity.builder()
                    .approvalReference(reference)
                    .refundRequestId(refundRequestId)
                    .approvalLevel(nextLevel)
                    .approverId(actorId)
                    .approverName(actorName)
                    .approverRole(actorRole)
                    .decision("APPROVED")
                    .decisionReason(sanitizer.sanitize(request.getDecisionReason()))
                    .policyApplied(policyCode)
                    .decidedAt(LocalDateTime.now())
                    .build();
            SupportRefundApprovalEntity savedApproval = approvalRepository.save(approvalEntity);

            String eventType = fullyApproved ? "REFUND_FULLY_APPROVED" : "REFUND_LEVEL_APPROVED";
            auditService.logRefundEvent(refundRequestId, null, eventType,
                    fromStatus, refundRequest.getStatus(), actorId, actorName,
                    "Approved level " + nextLevel + " of " + refundRequest.getRequiredApprovalLevels() +
                            (fullyApproved ? " (Fully Approved)" : ""),
                    null);

            return toDto(savedApproval);
        } else {
            throw new IllegalArgumentException("Invalid decision: " + decision + ". Must be APPROVED or REJECTED.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundApprovalResponse> getApprovalsForRequest(Long refundRequestId, UserPrincipal principal) {
        return approvalRepository.findByRefundRequestIdOrderByApprovalLevelAsc(refundRequestId)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<RefundApprovalPolicyDto> getApprovalPolicies(UserPrincipal principal) {
        return policyRepository.findByActiveTrueOrderByMinAmountAsc()
                .stream()
                .map(this::toPolicyDto)
                .collect(Collectors.toList());
    }

    private String resolvePolicyCode(Long policyId) {
        if (policyId == null) return "POL-REFUND-TIER-1";
        return policyRepository.findById(policyId)
                .map(SupportRefundApprovalPolicyEntity::getPolicyCode)
                .orElse("POL-REFUND-TIER-1");
    }

    private RefundApprovalResponse toDto(SupportRefundApprovalEntity entity) {
        return RefundApprovalResponse.builder()
                .id(entity.getId())
                .approvalReference(entity.getApprovalReference())
                .refundRequestId(entity.getRefundRequestId())
                .approvalLevel(entity.getApprovalLevel())
                .approverId(entity.getApproverId())
                .approverName(entity.getApproverName())
                .approverRole(entity.getApproverRole())
                .decision(entity.getDecision())
                .decisionReason(entity.getDecisionReason())
                .policyApplied(entity.getPolicyApplied())
                .decidedAt(entity.getDecidedAt())
                .build();
    }

    private RefundApprovalPolicyDto toPolicyDto(SupportRefundApprovalPolicyEntity entity) {
        return RefundApprovalPolicyDto.builder()
                .id(entity.getId())
                .policyCode(entity.getPolicyCode())
                .name(entity.getName())
                .currency(entity.getCurrency())
                .minAmount(entity.getMinAmount())
                .maxAmount(entity.getMaxAmount())
                .requiredApprovalLevels(entity.getRequiredApprovalLevels())
                .requiredRole(entity.getRequiredRole())
                .separationOfDutiesEnforced(entity.getSeparationOfDutiesEnforced())
                .active(entity.getActive())
                .build();
    }
}
