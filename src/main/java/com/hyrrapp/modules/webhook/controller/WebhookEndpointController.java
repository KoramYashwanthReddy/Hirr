package com.hyrrapp.modules.webhook.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.webhook.dto.*;
import com.hyrrapp.modules.webhook.service.WebhookEndpointService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/webhooks")
@RequiredArgsConstructor
@Validated
public class WebhookEndpointController {
    private final WebhookEndpointService service;

    @GetMapping("/events")
    public ResponseEntity<ApiResponse<WebhookEventCatalogResponse>> events() { return ResponseEntity.ok(ApiResponse.success("Webhook event catalog retrieved", service.catalog())); }
    @PostMapping
    public ResponseEntity<ApiResponse<WebhookEndpointResponse>> create(@AuthenticationPrincipal UserPrincipal p, @Valid @RequestBody CreateWebhookEndpointRequest r) { return ResponseEntity.ok(ApiResponse.success("Webhook endpoint created", service.create(p, r))); }
    @GetMapping
    public ResponseEntity<ApiResponse<Page<WebhookEndpointResponse>>> list(@AuthenticationPrincipal UserPrincipal p, @RequestParam(defaultValue = "0") @Min(0) int page, @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) { return ResponseEntity.ok(ApiResponse.success("Webhook endpoints retrieved", service.list(p, page, size))); }
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<WebhookEndpointResponse>> get(@AuthenticationPrincipal UserPrincipal p, @PathVariable @Positive Long id) { return ResponseEntity.ok(ApiResponse.success("Webhook endpoint retrieved", service.get(p, id))); }
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<WebhookEndpointResponse>> update(@AuthenticationPrincipal UserPrincipal p, @PathVariable @Positive Long id, @Valid @RequestBody UpdateWebhookEndpointRequest r) { return ResponseEntity.ok(ApiResponse.success("Webhook endpoint updated", service.update(p, id, r))); }
    @PostMapping("/{id}/activate")
    public ResponseEntity<ApiResponse<WebhookEndpointResponse>> activate(@AuthenticationPrincipal UserPrincipal p, @PathVariable @Positive Long id) { return ResponseEntity.ok(ApiResponse.success("Webhook endpoint activated", service.activate(p, id))); }
    @PostMapping("/{id}/disable")
    public ResponseEntity<ApiResponse<WebhookEndpointResponse>> disable(@AuthenticationPrincipal UserPrincipal p, @PathVariable @Positive Long id) { return ResponseEntity.ok(ApiResponse.success("Webhook endpoint disabled", service.disable(p, id))); }
    @PostMapping("/{id}/rotate-secret")
    public ResponseEntity<ApiResponse<WebhookEndpointResponse>> rotate(@AuthenticationPrincipal UserPrincipal p, @PathVariable @Positive Long id) { return ResponseEntity.ok(ApiResponse.success("Webhook signing secret rotated; store it securely", service.rotateSecret(p, id))); }
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> archive(@AuthenticationPrincipal UserPrincipal p, @PathVariable @Positive Long id) { service.archive(p, id); return ResponseEntity.ok(ApiResponse.success("Webhook endpoint archived", null)); }
}
