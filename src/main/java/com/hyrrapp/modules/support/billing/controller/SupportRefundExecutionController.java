package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.ExecuteRefundRequestDto;
import com.hyrrapp.modules.support.billing.dto.RefundExecutionResultDto;
import com.hyrrapp.modules.support.billing.service.SupportRefundExecutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/support/billing/refund-executions")
@RequiredArgsConstructor
public class SupportRefundExecutionController {

    private final SupportRefundExecutionService executionService;

    @PostMapping("/{refundRequestId}")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteRefund()")
    public ResponseEntity<RefundExecutionResultDto> executeRefund(
            @PathVariable Long refundRequestId,
            @RequestBody(required = false) ExecuteRefundRequestDto dto,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(executionService.executeRefund(refundRequestId, dto, principal));
    }
}
