package com.hyrrapp.modules.billing.refund;

import com.hyrrapp.modules.billing.entity.BillingSettingEntity;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.RefundEntity;
import com.hyrrapp.modules.billing.entity.RefundStatus;
import com.hyrrapp.modules.billing.entity.TransactionStatus;
import com.hyrrapp.modules.billing.refund.dto.RefundEligibilityResponseDto;
import com.hyrrapp.modules.billing.repository.BillingSettingRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.repository.RefundRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class RefundEligibilityServiceImpl implements RefundEligibilityService {

    private final PaymentTransactionRepository transactionRepository;
    private final RefundRepository refundRepository;
    private final BillingSettingRepository settingRepository;
    private final com.hyrrapp.modules.billing.repository.InvoiceRepository invoiceRepository;

    private static final BigDecimal DEFAULT_APPROVAL_THRESHOLD = new BigDecimal("5000.00");

    @Override
    @Transactional(readOnly = true)
    public RefundEligibilityResponseDto evaluateEligibility(Long transactionId, Long billingAccountId, BigDecimal requestedAmount) {
        List<String> rejectionReasons = new ArrayList<>();

        if (transactionId == null) {
            rejectionReasons.add("Transaction ID is required");
            return buildIneligibleDto(transactionId, billingAccountId, rejectionReasons);
        }

        Optional<PaymentTransactionEntity> txOpt = transactionRepository.findById(transactionId);
        if (txOpt.isEmpty()) {
            rejectionReasons.add("Transaction with ID " + transactionId + " not found");
            return buildIneligibleDto(transactionId, billingAccountId, rejectionReasons);
        }

        PaymentTransactionEntity tx = txOpt.get();

        // Check billing account ownership if supplied
        if (billingAccountId != null && tx.getBillingAccountId() != null && !billingAccountId.equals(tx.getBillingAccountId())) {
            rejectionReasons.add("Transaction " + tx.getTransactionNo() + " does not belong to billing account " + billingAccountId);
            return buildIneligibleDto(transactionId, billingAccountId, rejectionReasons);
        }

        // Check transaction status
        if (tx.getStatus() != TransactionStatus.SUCCEEDED && tx.getStatus() != TransactionStatus.PARTIALLY_REFUNDED) {
            rejectionReasons.add("Transaction status " + tx.getStatus() + " is not eligible for refunds. Only SUCCEEDED or PARTIALLY_REFUNDED payments can be refunded.");
        }

        // Authoritative balance calculations
        BigDecimal originalAmount = tx.getAmount() != null ? tx.getAmount() : BigDecimal.ZERO;
        List<RefundEntity> allRefunds = refundRepository.findByTransactionId(transactionId);

        BigDecimal succeededRefundedSum = allRefunds.stream()
                .filter(r -> r.getStatus() == RefundStatus.SUCCEEDED)
                .map(RefundEntity::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal inFlightReservedSum = allRefunds.stream()
                .filter(r -> r.getStatus() == RefundStatus.REQUESTED ||
                             r.getStatus() == RefundStatus.ELIGIBILITY_CHECKED ||
                             r.getStatus() == RefundStatus.PENDING_APPROVAL ||
                             r.getStatus() == RefundStatus.APPROVED ||
                             r.getStatus() == RefundStatus.SUBMISSION_PENDING ||
                             r.getStatus() == RefundStatus.SUBMITTED ||
                             r.getStatus() == RefundStatus.PROCESSING ||
                             r.getStatus() == RefundStatus.REQUIRES_RECONCILIATION)
                .map(RefundEntity::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal remainingRefundable = originalAmount.subtract(succeededRefundedSum).subtract(inFlightReservedSum).max(BigDecimal.ZERO);

        if (remainingRefundable.compareTo(BigDecimal.ZERO) <= 0) {
            rejectionReasons.add("Transaction " + tx.getTransactionNo() + " has zero remaining refundable balance (already refunded or reserved by active requests).");
        }

        BigDecimal effectiveRequestedAmount = requestedAmount;
        if (effectiveRequestedAmount != null) {
            if (effectiveRequestedAmount.compareTo(BigDecimal.ZERO) <= 0) {
                rejectionReasons.add("Requested refund amount must be strictly positive");
            } else if (effectiveRequestedAmount.compareTo(remainingRefundable) > 0) {
                rejectionReasons.add("Requested amount (" + effectiveRequestedAmount + " " + tx.getCurrency() + ") exceeds remaining refundable balance (" + remainingRefundable + " " + tx.getCurrency() + ")");
            }
        } else {
            effectiveRequestedAmount = remainingRefundable;
        }

        BigDecimal threshold = getApprovalThreshold();
        boolean requiresApproval = effectiveRequestedAmount != null && effectiveRequestedAmount.compareTo(threshold) > 0;

        boolean eligible = rejectionReasons.isEmpty();

        return RefundEligibilityResponseDto.builder()
                .eligible(eligible)
                .transactionId(tx.getId())
                .transactionNo(tx.getTransactionNo())
                .billingAccountId(tx.getBillingAccountId())
                .subscriptionId(tx.getSubscriptionId())
                .invoiceId(invoiceRepository.findByTransactionId(tx.getId()).map(com.hyrrapp.modules.billing.entity.InvoiceEntity::getId).orElse(null))
                .originalAmount(originalAmount)
                .currency(tx.getCurrency() != null ? tx.getCurrency() : "INR")
                .priorRefundedAmount(succeededRefundedSum)
                .reservedAmount(inFlightReservedSum)
                .remainingRefundableAmount(remainingRefundable.setScale(2, RoundingMode.HALF_UP))
                .provider(tx.getProvider())
                .requiresApproval(requiresApproval)
                .approvalThreshold(threshold)
                .rejectionReasons(rejectionReasons)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getRemainingRefundableAmount(Long transactionId) {
        if (transactionId == null) return BigDecimal.ZERO;
        Optional<PaymentTransactionEntity> txOpt = transactionRepository.findById(transactionId);
        if (txOpt.isEmpty()) return BigDecimal.ZERO;

        PaymentTransactionEntity tx = txOpt.get();
        if (tx.getStatus() != TransactionStatus.SUCCEEDED && tx.getStatus() != TransactionStatus.PARTIALLY_REFUNDED) {
            return BigDecimal.ZERO;
        }

        BigDecimal totalRefundedOrReserved = refundRepository.sumRefundsForTransaction(transactionId);
        return tx.getAmount().subtract(totalRefundedOrReserved).max(BigDecimal.ZERO);
    }

    @Override
    public BigDecimal getApprovalThreshold() {
        return settingRepository.findBySettingKey("refund_approval_threshold")
                .map(BillingSettingEntity::getSettingValue)
                .filter(val -> !val.isBlank())
                .map(val -> {
                    try {
                        return new BigDecimal(val.trim());
                    } catch (Exception e) {
                        return DEFAULT_APPROVAL_THRESHOLD;
                    }
                })
                .orElse(DEFAULT_APPROVAL_THRESHOLD);
    }

    private RefundEligibilityResponseDto buildIneligibleDto(Long txId, Long billingAccountId, List<String> reasons) {
        return RefundEligibilityResponseDto.builder()
                .eligible(false)
                .transactionId(txId)
                .billingAccountId(billingAccountId)
                .rejectionReasons(reasons)
                .originalAmount(BigDecimal.ZERO)
                .remainingRefundableAmount(BigDecimal.ZERO)
                .currency("INR")
                .build();
    }
}
