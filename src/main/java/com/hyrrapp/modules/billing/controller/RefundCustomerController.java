package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.BillingAccountType;
import com.hyrrapp.modules.billing.entity.PaymentTransactionEntity;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.permission.BillingPermission;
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
import java.util.regex.Pattern;

@Slf4j
@RestController
@RequestMapping({"/api/v1/billing/refunds", "/api/v1/refunds"})
@RequiredArgsConstructor
public class RefundCustomerController {

    private static final Pattern IDEMPOTENCY_KEY_PATTERN = Pattern.compile("^[A-Za-z0-9._:-]{1,128}$");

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

        validateTransactionAccess(tx, auth, user, BillingPermission.BILLING_REFUND_REQUEST);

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
        String headerKey = normalizeIdempotencyKey(idempotencyKeyHeader);
        String bodyKey = normalizeIdempotencyKey(requestDto.getIdempotencyKey());
        if (headerKey != null && !headerKey.isBlank() && bodyKey != null && !bodyKey.isBlank() && !headerKey.equals(bodyKey)) {
            throw new IllegalArgumentException("Idempotency-Key header must match the request idempotencyKey");
        }
        requestDto.setIdempotencyKey(headerKey != null && !headerKey.isBlank() ? headerKey : bodyKey);
        if (requestDto.getIdempotencyKey() == null || requestDto.getIdempotencyKey().isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key is required for a refund request");
        }
        // Administrative notes are never accepted from a customer-controlled request.
        requestDto.setAdminNotes(null);

        User user = billingOwnershipGuard.resolvePrincipal(auth);
        PaymentTransactionEntity tx = transactionRepository.findById(requestDto.getTransactionId())
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + requestDto.getTransactionId()));

        validateTransactionAccess(tx, auth, user, BillingPermission.BILLING_REFUND_REQUEST);

        requestDto.setBillingAccountId(tx.getBillingAccountId());
        String clientIp = request.getRemoteAddr();

        RefundResponseDto response = refundService.requestRefund(requestDto, user.getId(), user.getEmail(), clientIp);
        return ResponseEntity.ok(ApiResponse.success("Refund operation created", sanitizeCustomerRefund(response)));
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
            assertRefundViewAccess(auth, refund.getBillingAccountId());
        } else if (refund.getRequestedByUserId() != null && !refund.getRequestedByUserId().equals(user.getId())) {
            throw new TenantAccessViolationException("Access denied to requested refund record");
        }

        return ResponseEntity.ok(ApiResponse.success("Refund retrieved", sanitizeCustomerRefund(refund)));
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
            billingOwnershipGuard.assertCompanyBillingPermission(auth, companyId, BillingPermission.BILLING_REFUND_VIEW);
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

        List<RefundResponseDto> history = refundService.getRefundsByBillingAccount(effectiveAccountId)
                .stream().map(this::sanitizeCustomerRefund).toList();
        return ResponseEntity.ok(ApiResponse.success("Customer refund history retrieved", history));
    }

    public ResponseEntity<ApiResponse<List<RefundResponseDto>>> getRefundHistory(
            Long billingAccountId,
            Authentication auth) {
        return getRefundHistory(billingAccountId, null, auth);
    }

    private void validateTransactionAccess(PaymentTransactionEntity tx, Authentication auth, User user, BillingPermission permission) {
        if (tx.getCustomerType() == PlanAudience.COMPANY && tx.getCustomerId() != null) {
            billingOwnershipGuard.assertCompanyBillingPermission(auth, tx.getCustomerId(), permission);
        } else if (tx.getBillingAccountId() != null) {
            billingOwnershipGuard.assertCanAccessBillingAccount(auth, tx.getBillingAccountId());
        } else if (tx.getCustomerId() != null && !tx.getCustomerId().equals(user.getId())) {
            throw new TenantAccessViolationException("Access denied to transaction " + tx.getTransactionNo());
        }
    }

    private void assertRefundViewAccess(Authentication auth, Long billingAccountId) {
        BillingAccountEntity account = billingAccountRepository.findById(billingAccountId)
                .orElseThrow(() -> new TenantAccessViolationException("Billing account not found or access denied"));
        if (account.getCompanyId() != null) {
            billingOwnershipGuard.assertCompanyBillingPermission(auth, account.getCompanyId(), BillingPermission.BILLING_REFUND_VIEW);
            return;
        }
        billingOwnershipGuard.assertCanAccessBillingAccount(auth, billingAccountId);
    }

    private RefundResponseDto sanitizeCustomerRefund(RefundResponseDto refund) {
        refund.setCustomerId(null);
        refund.setCustomerName(null);
        refund.setCustomerEmail(null);
        refund.setProviderReference(null);
        refund.setIdempotencyKey(null);
        refund.setAdminNotes(null);
        refund.setFailureCategory(null);
        refund.setReconciliationNotes(null);
        refund.setApprovedBy(null);
        refund.setRejectedBy(null);
        refund.setInitiatedBy(null);
        refund.setProcessedBy(null);
        return refund;
    }

    private String normalizeIdempotencyKey(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (!IDEMPOTENCY_KEY_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Idempotency-Key must be 1-128 characters using letters, numbers, '.', '_', ':' or '-'");
        }
        return normalized;
    }
}
