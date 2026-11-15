package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.PaymentWebhookEventDto;
import com.hyrrapp.modules.support.billing.service.PaymentWebhookInvestigationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/billing/webhooks")
@RequiredArgsConstructor
public class PaymentWebhookInvestigationController {

    private final PaymentWebhookInvestigationService webhookInvestigationService;

    @GetMapping("/tx/{transactionId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<List<PaymentWebhookEventDto>> getWebhooksForTransaction(
            @PathVariable Long transactionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(webhookInvestigationService.getWebhooksForTransaction(transactionId, principal));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewTransactions()")
    public ResponseEntity<PaymentWebhookEventDto> getWebhookDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(webhookInvestigationService.getWebhookDetail(id, principal));
    }
}

