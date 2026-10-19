package com.hyrrapp.modules.billing.refund;

import com.hyrrapp.modules.billing.entity.BillingAuditLogEntity;
import com.hyrrapp.modules.billing.entity.RefundApprovalStatus;
import com.hyrrapp.modules.billing.entity.RefundEntity;
import com.hyrrapp.modules.billing.entity.RefundStatus;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import com.hyrrapp.modules.billing.repository.RefundRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class RefundApprovalServiceImpl implements RefundApprovalService {

    private final RefundRepository refundRepository;
    private final BillingAuditLogRepository auditLogRepository;

    @Override
    @Transactional
    public RefundEntity approveRefund(Long refundId, String notes, Long actorUserId, String actorEmail) {
        if (refundId == null) {
            throw new IllegalArgumentException("Refund ID is required");
        }

        RefundEntity refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new IllegalArgumentException("Refund with ID " + refundId + " not found"));

        if (refund.getStatus() != RefundStatus.PENDING_APPROVAL) {
            throw new IllegalStateException("Only refunds in PENDING_APPROVAL status can be approved. Current status: " + refund.getStatus());
        }

        // Enforce Separation of Duties: Requestor cannot approve their own refund
        if (refund.getRequestedByUserId() != null && actorUserId != null && refund.getRequestedByUserId().equals(actorUserId)) {
            log.warn("Separation of duties violation: user {} attempted to approve self-requested refund {}", actorUserId, refund.getRefundNo());
            throw new SecurityException("Separation of duties violation: Requesting user cannot approve their own refund request.");
        }

        if (actorEmail != null && refund.getInitiatedBy() != null && actorEmail.equalsIgnoreCase(refund.getInitiatedBy())) {
            log.warn("Separation of duties violation: email {} attempted to approve self-initiated refund {}", actorEmail, refund.getRefundNo());
            throw new SecurityException("Separation of duties violation: Requesting administrator cannot approve their own refund request.");
        }

        String approver = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "USER-" + actorUserId;

        refund.setStatus(RefundStatus.APPROVED);
        refund.setApprovalStatus(RefundApprovalStatus.APPROVED);
        refund.setApprovedBy(approver);
        refund.setApprovedAt(LocalDateTime.now());
        if (notes != null && !notes.isBlank()) {
            refund.setAdminNotes(notes);
        }

        RefundEntity saved = refundRepository.save(refund);

        auditLogRepository.save(BillingAuditLogEntity.builder()
                .actorId(actorUserId)
                .actorEmail(approver)
                .action("REFUND_APPROVED")
                .targetEntity("RefundEntity")
                .targetEntityId(saved.getId().toString())
                .safeSummary("Refund " + saved.getRefundNo() + " of " + saved.getAmount() + " " + saved.getCurrency() + " approved by " + approver)
                .reason(notes)
                .outcome("SUCCESS")
                .build());

        log.info("Refund {} approved by {}", saved.getRefundNo(), approver);
        return saved;
    }

    @Override
    @Transactional
    public RefundEntity rejectRefund(Long refundId, String reason, Long actorUserId, String actorEmail) {
        if (refundId == null) {
            throw new IllegalArgumentException("Refund ID is required");
        }

        RefundEntity refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new IllegalArgumentException("Refund with ID " + refundId + " not found"));

        if (refund.getStatus() != RefundStatus.PENDING_APPROVAL &&
            refund.getStatus() != RefundStatus.REQUESTED &&
            refund.getStatus() != RefundStatus.ELIGIBILITY_CHECKED) {
            throw new IllegalStateException("Only pending refunds can be rejected. Current status: " + refund.getStatus());
        }

        String rejector = (actorEmail != null && !actorEmail.isBlank()) ? actorEmail : "USER-" + actorUserId;

        refund.setStatus(RefundStatus.REJECTED);
        refund.setApprovalStatus(RefundApprovalStatus.REJECTED);
        refund.setRejectedBy(rejector);
        refund.setRejectedAt(LocalDateTime.now());
        refund.setRejectionReason(reason != null && !reason.isBlank() ? reason : "Rejected by administrator");

        RefundEntity saved = refundRepository.save(refund);

        auditLogRepository.save(BillingAuditLogEntity.builder()
                .actorId(actorUserId)
                .actorEmail(rejector)
                .action("REFUND_REJECTED")
                .targetEntity("RefundEntity")
                .targetEntityId(saved.getId().toString())
                .safeSummary("Refund " + saved.getRefundNo() + " rejected by " + rejector + ": " + saved.getRejectionReason())
                .reason(reason)
                .outcome("SUCCESS")
                .build());

        log.info("Refund {} rejected by {}: {}", saved.getRefundNo(), rejector, reason);
        return saved;
    }
}
