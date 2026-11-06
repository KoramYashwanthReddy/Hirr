package com.hyrrapp.modules.billing.refund;

import com.hyrrapp.modules.billing.entity.RefundEntity;
import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import com.hyrrapp.modules.billing.refund.dto.*;

import java.math.BigDecimal;
import java.util.List;

public interface RefundOrchestrationService {

    RefundEligibilityResponseDto evaluateEligibility(Long transactionId, Long billingAccountId, BigDecimal requestedAmount);

    RefundResponseDto requestRefund(RefundRequestDto request, Long actorUserId, String actorEmail, String ipAddress);

    RefundResponseDto submitApprovedRefund(Long refundId, Long actorUserId, String actorEmail);

    RefundResponseDto reconcileRefund(Long refundId, Long actorUserId, String actorEmail);

    boolean processWebhookRefund(PaymentProviderType provider, Long paymentTransactionId, String providerPaymentId,
                                 String providerRefundId, String eventType, BigDecimal amount,
                                 String currency, String failureReason);

    RefundResponseDto getRefundByRefundNo(String refundNo);

    RefundResponseDto getRefundById(Long id);

    List<RefundResponseDto> getRefundsByBillingAccount(Long billingAccountId);

    List<RefundResponseDto> filterRefunds(String status, String customerType, String search);

    RefundMetricsDto getMetrics();

    RefundResponseDto toDto(RefundEntity entity);
}
