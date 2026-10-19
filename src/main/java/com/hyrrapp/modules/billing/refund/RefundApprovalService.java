package com.hyrrapp.modules.billing.refund;

import com.hyrrapp.modules.billing.entity.RefundEntity;

public interface RefundApprovalService {
    RefundEntity approveRefund(Long refundId, String notes, Long actorUserId, String actorEmail);
    RefundEntity rejectRefund(Long refundId, String reason, Long actorUserId, String actorEmail);
}
