package com.hyrrapp.modules.webhook.recovery;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/webhooks/{endpointId}/recovery") @RequiredArgsConstructor @Validated
public class WebhookRecoveryController {
 private final WebhookRecoveryService service;
 @GetMapping("/failed") public ResponseEntity<ApiResponse<Page<WebhookRecoveryResponse>>> failed(@AuthenticationPrincipal UserPrincipal p,@PathVariable @Positive Long endpointId,@RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size){return ResponseEntity.ok(ApiResponse.success("Failed webhook deliveries retrieved",service.failed(p,endpointId,page,size)));}
 @GetMapping("/dead-letters") public ResponseEntity<ApiResponse<Page<WebhookRecoveryResponse>>> dead(@AuthenticationPrincipal UserPrincipal p,@PathVariable @Positive Long endpointId,@RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size){return ResponseEntity.ok(ApiResponse.success("Dead-letter records retrieved",service.deadLetters(p,endpointId,page,size)));}
 @GetMapping("/history") public ResponseEntity<ApiResponse<Page<WebhookRecoveryAuditResponse>>> history(@AuthenticationPrincipal UserPrincipal p,@PathVariable @Positive Long endpointId,@RequestParam(defaultValue="0") @Min(0) int page,@RequestParam(defaultValue="20") @Min(1) @Max(100) int size){return ResponseEntity.ok(ApiResponse.success("Webhook recovery history retrieved",service.history(p,endpointId,page,size)));}
 @GetMapping("/{deliveryId}") public ResponseEntity<ApiResponse<WebhookRecoveryResponse>> details(@AuthenticationPrincipal UserPrincipal p,@PathVariable @Positive Long endpointId,@PathVariable @NotBlank @Size(max=64) String deliveryId){return ResponseEntity.ok(ApiResponse.success("Webhook recovery details retrieved",service.details(p,endpointId,deliveryId)));}
 @PostMapping("/{deliveryId}/replay") public ResponseEntity<ApiResponse<WebhookRecoveryResponse>> replay(@AuthenticationPrincipal UserPrincipal p,@PathVariable @Positive Long endpointId,@PathVariable @NotBlank @Size(max=64) String deliveryId){return ResponseEntity.ok(ApiResponse.success("Webhook delivery queued for replay",service.replay(p,endpointId,deliveryId)));}
}
