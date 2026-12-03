package com.hyrrapp.modules.webhook.delivery;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/webhooks/{endpointId}/deliveries") @RequiredArgsConstructor @Validated
public class WebhookDeliveryController {
    private final WebhookDeliveryService service;
    @GetMapping public ResponseEntity<ApiResponse<Page<WebhookDeliveryResponse>>> list(@AuthenticationPrincipal UserPrincipal p, @PathVariable @Positive Long endpointId, @RequestParam(defaultValue="0") @Min(0) int page, @RequestParam(defaultValue="20") @Min(1) @Max(100) int size) { return ResponseEntity.ok(ApiResponse.success("Webhook delivery history retrieved", service.list(p, endpointId, page, size))); }
    @GetMapping("/{deliveryId}") public ResponseEntity<ApiResponse<WebhookDeliveryResponse>> get(@AuthenticationPrincipal UserPrincipal p, @PathVariable @Positive Long endpointId, @PathVariable @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 64) String deliveryId) { return ResponseEntity.ok(ApiResponse.success("Webhook delivery retrieved", service.get(p, endpointId, deliveryId))); }
}
