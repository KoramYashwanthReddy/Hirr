package com.hyrrapp.modules.webhook.recovery;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/webhooks/{endpointId}/recovery") @RequiredArgsConstructor
public class WebhookRecoveryController {
 private final WebhookRecoveryService service;
 @GetMapping("/failed") public ResponseEntity<ApiResponse<Page<WebhookRecoveryResponse>>> failed(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long endpointId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return ResponseEntity.ok(ApiResponse.success("Failed webhook deliveries retrieved",service.failed(p,endpointId,page,size)));}
 @GetMapping("/dead-letters") public ResponseEntity<ApiResponse<Page<WebhookRecoveryResponse>>> dead(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long endpointId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return ResponseEntity.ok(ApiResponse.success("Dead-letter records retrieved",service.deadLetters(p,endpointId,page,size)));}
 @GetMapping("/history") public ResponseEntity<ApiResponse<Page<WebhookRecoveryAuditResponse>>> history(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long endpointId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return ResponseEntity.ok(ApiResponse.success("Webhook recovery history retrieved",service.history(p,endpointId,page,size)));}
 @GetMapping("/{deliveryId}") public ResponseEntity<ApiResponse<WebhookRecoveryResponse>> details(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long endpointId,@PathVariable String deliveryId){return ResponseEntity.ok(ApiResponse.success("Webhook recovery details retrieved",service.details(p,endpointId,deliveryId)));}
 @PostMapping("/{deliveryId}/replay") public ResponseEntity<ApiResponse<WebhookRecoveryResponse>> replay(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long endpointId,@PathVariable String deliveryId){return ResponseEntity.ok(ApiResponse.success("Webhook delivery queued for replay",service.replay(p,endpointId,deliveryId)));}
}
