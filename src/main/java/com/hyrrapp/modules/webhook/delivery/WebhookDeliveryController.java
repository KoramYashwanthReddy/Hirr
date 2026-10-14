package com.hyrrapp.modules.webhook.delivery;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/webhooks/{endpointId}/deliveries") @RequiredArgsConstructor
public class WebhookDeliveryController {
    private final WebhookDeliveryService service;
    @GetMapping public ResponseEntity<ApiResponse<Page<WebhookDeliveryResponse>>> list(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long endpointId, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) { return ResponseEntity.ok(ApiResponse.success("Webhook delivery history retrieved", service.list(p, endpointId, page, size))); }
    @GetMapping("/{deliveryId}") public ResponseEntity<ApiResponse<WebhookDeliveryResponse>> get(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long endpointId, @PathVariable String deliveryId) { return ResponseEntity.ok(ApiResponse.success("Webhook delivery retrieved", service.get(p, endpointId, deliveryId))); }
}
