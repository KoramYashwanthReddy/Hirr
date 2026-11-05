package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.BillingAccountType;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.refund.RefundOrchestrationService;
import com.hyrrapp.modules.billing.refund.dto.RefundEligibilityResponseDto;
import com.hyrrapp.modules.billing.refund.dto.RefundRequestDto;
import com.hyrrapp.modules.billing.refund.dto.RefundResponseDto;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.PaymentTransactionRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/v1/billing/refunds", "/api/v1/refunds"})
@RequiredArgsConstructor
public class RefundCustomerController {

    private final RefundOrchestrationService refundService;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final BillingAccountRepository billingAccountRepository;
    private final PaymentTransactionRepository transactionRepository;

    @GetMapping("/eligibility")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RefundEligibilityResponseDto>> checkEligibility(
            @RequestParam Long transactionId,
            @RequestParam(required = false) BigDecimal amount,
            Authentication auth) {
        User user = billingOwnershipGuard.resolvePrincipal(auth);
        PaymentTransactionEntity tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + transactionId));

        validateTransactionAccess(tx, auth, user);

        RefundEligibilityResponseDto dto = refundService.evaluateEligibility(transactionId, tx.getBillingAccountId(), amount);
        return ResponseEntity.ok(ApiResponse.success("Refund eligibility evaluated", dto));
    }

    @PostMapping("/request")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RefundResponseDto>> requestRefund(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKeyHeader,
            @Valid @RequestBody RefundRequestDto requestDto,
            Authentication auth,
            HttpServletRequest request) {
        if (requestDto.getIdempotencyKey() == null && idempotencyKeyHeader != null && !idempotencyKeyHeader.isBlank()) {
            requestDto.setIdempotencyKey(idempotencyKeyHeader.trim());
        }

        User user = billingOwnershipGuard.resolvePrincipal(auth);
        PaymentTransactionEntity tx = transactionRepository.findById(requestDto.getTransactionId())
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + requestDto.getTransactionId()));

        validateTransactionAccess(tx, auth, user);

        requestDto.setBillingAccountId(tx.getBillingAccountId());
        String clientIp = request.getRemoteAddr();

        RefundResponseDto response = refundService.requestRefund(requestDto, user.getId(), user.getEmail(), clientIp);
        return ResponseEntity.ok(ApiResponse.success("Refund operation created", response));
    }

    public ResponseEntity<ApiResponse<RefundResponseDto>> requestRefund(
            RefundRequestDto requestDto,
            Authentication auth,
            HttpServletRequest request) {
        return requestRefund(null, requestDto, auth, request);
    }

    @GetMapping("/{refundNo}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RefundResponseDto>> getRefund(
            @PathVariable String refundNo,
            Authentication auth) {
        User user = billingOwnershipGuard.resolvePrincipal(auth);
        RefundResponseDto refund = refundService.getRefundByRefundNo(refundNo);

        if (refund.getBillingAccountId() != null) {
            billingOwnershipGuard.assertCanAccessBillingAccount(auth, refund.getBillingAccountId());
        } else if (refund.getRequestedByUserId() != null && !refund.getRequestedByUserId().equals(user.getId())) {
            throw new TenantAccessViolationException("Access denied to requested refund record");
        }

        return ResponseEntity.ok(ApiResponse.success("Refund retrieved", refund));
    }

    @GetMapping("/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<RefundResponseDto>>> getRefundHistory(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            Authentication auth) {
        User user = billingOwnershipGuard.resolvePrincipal(auth);

        Long effectiveAccountId = billingAccountId;
        if (effectiveAccountId == null && companyId != null) {
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
            effectiveAccountId = billingAccountRepository.findByCompanyId(companyId)
                    .map(BillingAccountEntity::getId)
                    .orElse(null);
        } else if (effectiveAccountId == null) {
            effectiveAccountId = billingAccountRepository.findByUserIdAndAccountType(user.getId(), BillingAccountType.INDIVIDUAL)
                    .map(BillingAccountEntity::getId)
                    .orElse(null);
        } else {
            billingOwnershipGuard.assertCanAccessBillingAccount(auth, effectiveAccountId);
        }

        if (effectiveAccountId == null) {
            return ResponseEntity.ok(ApiResponse.success("Customer refund history retrieved", List.of()));
        }

        List<RefundResponseDto> history = refundService.getRefundsByBillingAccount(effectiveAccountId);
        return ResponseEntity.ok(ApiResponse.success("Customer refund history retrieved", history));
    }

    public ResponseEntity<ApiResponse<List<RefundResponseDto>>> getRefundHistory(
            Long billingAccountId,
            Authentication auth) {
        return getRefundHistory(billingAccountId, null, auth);
    }

    private void validateTransactionAccess(PaymentTransactionEntity tx, Authentication auth, User user) {
        if (tx.getBillingAccountId() != null) {
            billingOwnershipGuard.assertCanAccessBillingAccount(auth, tx.getBillingAccountId());
        } else if (tx.getCustomerId() != null && !tx.getCustomerId().equals(user.getId())) {
            throw new TenantAccessViolationException("Access denied to transaction " + tx.getTransactionNo());
        }
    }
}
