package com.hyrrapp.modules.integration.communication;
import com.hyrrapp.common.api.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/integrations/instances/{instanceId}/deliveries") @RequiredArgsConstructor
public class IntegrationCommunicationController {
 private final IntegrationDeliveryService service;
 @PostMapping("/test-email") public ResponseEntity<ApiResponse<DeliveryResponse>> email(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long instanceId,@Valid @RequestBody TestEmailRequest r){return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success("Test email queued",service.queueTestEmail(p,instanceId,r)));}
 @PostMapping("/test-message") public ResponseEntity<ApiResponse<DeliveryResponse>> message(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long instanceId,@Valid @RequestBody TestMessageRequest r){return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success("Test message queued",service.queueTestMessage(p,instanceId,r)));}
 @GetMapping public ResponseEntity<ApiResponse<PageResponse<DeliveryResponse>>> history(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long instanceId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){Page<DeliveryResponse> result=service.history(p,instanceId,PageRequest.of(Math.max(0,page),Math.min(100,Math.max(1,size)))); return ResponseEntity.ok(ApiResponse.success(PageResponse.of(result)));}
 @GetMapping("/{deliveryId}") public ResponseEntity<ApiResponse<DeliveryResponse>> get(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long instanceId,@PathVariable Long deliveryId){return ResponseEntity.ok(ApiResponse.success(service.get(p,instanceId,deliveryId)));}
}
