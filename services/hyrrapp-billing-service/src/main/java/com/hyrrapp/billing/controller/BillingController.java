package com.hyrrapp.billing.controller;

import com.hyrrapp.billing.dto.*;
import com.hyrrapp.billing.entity.CompanySubscription;
import com.hyrrapp.billing.entity.PaymentRecord;
import com.hyrrapp.billing.entity.SubscriptionPlan;
import com.hyrrapp.billing.security.BillingPrincipal;
import com.hyrrapp.billing.service.BillingService;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalHmacSigner;
import com.hyrrapp.common.communication.InternalTenantContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@RestController
@Profile("billing-compatibility")
@ConditionalOnProperty(
        prefix = "hyrrapp.billing.compatibility-api",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = false
)
@RequestMapping({"/api/v1/billing", "/api/billing"})
@RequiredArgsConstructor
public class BillingController {

    private final BillingService billingService;

    @Value("${hyrrapp.billing.webhook-secret:}")
    private String webhookSigningSecret;

    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<SubscriptionPlan>>> getPlans() {
        List<SubscriptionPlan> plans = billingService.getAllPlans();
        return ResponseEntity.ok(ApiResponse.success("Billing plans retrieved successfully", plans));
    }

    @GetMapping(value = {"/subscription", "/subscriptions/lifecycle/current", "/subscriptions/current", "/current"})
    public ResponseEntity<ApiResponse<SubscriptionResponseDto>> getSubscription(
            @RequestParam(name = "companyId", required = false) Long companyId) {
        Long targetCompanyId = resolveAndVerifyCompanyId(companyId);
        return billingService.getSubscriptionSummary(targetCompanyId)
                .map(sub -> ResponseEntity.ok(ApiResponse.success("Subscription retrieved successfully", sub)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping(value = {"/subscription/history", "/subscriptions/lifecycle/history"})
    public ResponseEntity<ApiResponse<List<SubscriptionLifecycleHistoryDto>>> getSubscriptionHistory(
            @RequestParam(name = "companyId", required = false) Long companyId) {
        Long targetCompanyId = resolveAndVerifyCompanyId(companyId);
        List<SubscriptionLifecycleHistoryDto> history = billingService.getSubscriptionHistory(targetCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Subscription history retrieved successfully", history));
    }

    @PostMapping("/checkout")
    public ResponseEntity<ApiResponse<CompanySubscription>> checkout(@Valid @RequestBody CheckoutRequest request) {
        Long targetCompanyId = resolveAndVerifyCompanyId(request.getCompanyId());
        request.setCompanyId(targetCompanyId);

        CompanySubscription sub = billingService.checkout(request);
        return ResponseEntity.ok(ApiResponse.success("Checkout processed successfully", sub));
    }

    @PostMapping(value = {"/subscription/cancel", "/subscriptions/lifecycle/cancel"})
    public ResponseEntity<ApiResponse<SubscriptionResponseDto>> cancelSubscription(
            @RequestBody CancelSubscriptionRequest request) {
        Long targetCompanyId = resolveAndVerifyCompanyId(request != null ? request.getCompanyId() : null);
        billingService.cancelSubscription(targetCompanyId, request != null && request.isImmediate(), request != null ? request.getReason() : null, "USER");
        SubscriptionResponseDto summary = billingService.getSubscriptionSummary(targetCompanyId)
                .orElse(null);

        return ResponseEntity.ok(ApiResponse.success("Subscription cancellation processed successfully", summary));
    }

    @PostMapping(value = {"/subscription/cancel-reverse", "/subscriptions/lifecycle/cancel/reverse"})
    public ResponseEntity<ApiResponse<SubscriptionResponseDto>> reverseCancellation(
            @RequestBody(required = false) ReverseCancellationRequest request,
            @RequestParam(name = "companyId", required = false) Long queryCompanyId) {
        Long requestedCompanyId = request != null && request.getCompanyId() != null
                ? request.getCompanyId()
                : queryCompanyId;
        Long targetCompanyId = resolveAndVerifyCompanyId(requestedCompanyId);

        billingService.reverseCancellation(targetCompanyId, "USER");
        SubscriptionResponseDto summary = billingService.getSubscriptionSummary(targetCompanyId)
                .orElse(null);

        return ResponseEntity.ok(ApiResponse.success("Subscription cancellation reversed successfully", summary));
    }

    @PostMapping("/subscriptions/lifecycle/resume")
    public ResponseEntity<ApiResponse<SubscriptionResponseDto>> resumeSubscription(
            @RequestParam(name = "companyId", required = false) Long companyId) {
        Long targetCompanyId = resolveAndVerifyCompanyId(companyId);
        billingService.resumeSubscription(targetCompanyId, "USER");
        SubscriptionResponseDto summary = billingService.getSubscriptionSummary(targetCompanyId).orElse(null);
        return ResponseEntity.ok(ApiResponse.success("Subscription resumed successfully", summary));
    }

    @PostMapping("/subscription/change-plan")
    public ResponseEntity<ApiResponse<SubscriptionResponseDto>> changePlan(
            @Valid @RequestBody ChangePlanRequest request) {
        Long targetCompanyId = resolveAndVerifyCompanyId(request.getCompanyId());

        billingService.changePlan(targetCompanyId, request.getNewPlanCode(), request.isImmediate(), "USER");
        SubscriptionResponseDto summary = billingService.getSubscriptionSummary(targetCompanyId).orElse(null);
        return ResponseEntity.ok(ApiResponse.success("Subscription plan changed successfully", summary));
    }

    @PostMapping(value = {"/webhook/razorpay", "/webhook"})
    public ResponseEntity<ApiResponse<Map<String, Object>>> handleRazorpayWebhook(
            @RequestBody(required = false) byte[] rawBodyBytes,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String headerEventId,
            @RequestHeader(value = "X-Razorpay-Event", required = false) String eventTypeHeader) {

        // 1. Raw Payload Validation (Fail-Closed)
        if (rawBodyBytes == null || rawBodyBytes.length == 0) {
            log.warn("FAIL-CLOSED: Razorpay webhook rejected: empty or null payload");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("BAD_REQUEST", "Webhook payload is missing or empty"));
        }

        if (rawBodyBytes.length > 262144) { // 256 KB limit
            log.warn("FAIL-CLOSED: Razorpay webhook payload exceeds 256KB limit ({} bytes)", rawBodyBytes.length);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("BAD_REQUEST", "Webhook payload exceeds 256KB limit"));
        }

        // 2. Signature Validation
        if (!StringUtils.hasText(signature)) {
            log.warn("FAIL-CLOSED: Razorpay webhook rejected: missing X-Razorpay-Signature header");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("BAD_REQUEST", "Missing required X-Razorpay-Signature header"));
        }

        String trimmedSig = signature.trim();
        if (!trimmedSig.matches("^[a-fA-F0-9]{64}$")) {
            log.warn("FAIL-CLOSED: Razorpay webhook rejected: malformed signature format (length: {})", trimmedSig.length());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("BAD_REQUEST", "Invalid or malformed signature format"));
        }

        // 3. Secret Resolution
        if (!StringUtils.hasText(webhookSigningSecret)) {
            log.error("FAIL-CLOSED: Webhook secret not configured in billing service");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("BAD_REQUEST", "Webhook secret not configured"));
        }

        // 4. Constant-Time HMAC-SHA256 Cryptographic Verification
        boolean validSignature = verifyHmacSha256(rawBodyBytes, trimmedSig, webhookSigningSecret);
        if (!validSignature) {
            log.warn("FAIL-CLOSED: Razorpay webhook rejected: invalid cryptographic signature");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error("BAD_REQUEST", "Invalid webhook signature"));
        }

        // 5. Payload Processing and Durable Idempotency
        String rawPayload = new String(rawBodyBytes, StandardCharsets.UTF_8);
        Map<String, Object> result = billingService.processRazorpayWebhookEvent(rawPayload, trimmedSig, headerEventId, eventTypeHeader);
        return ResponseEntity.ok(ApiResponse.success("Webhook processed successfully", result));
    }

    private boolean verifyHmacSha256(byte[] rawBytes, String expectedHex, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] rawHmac = mac.doFinal(rawBytes);
            StringBuilder sb = new StringBuilder(rawHmac.length * 2);
            for (byte b : rawHmac) {
                sb.append(String.format("%02x", b));
            }
            byte[] calculatedBytes = sb.toString().getBytes(StandardCharsets.UTF_8);
            byte[] suppliedBytes = expectedHex.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
            return MessageDigest.isEqual(calculatedBytes, suppliedBytes);
        } catch (Exception e) {
            log.error("Error verifying Razorpay HMAC SHA256", e);
            return false;
        }
    }

    @PostMapping("/webhook/payment")
    public ResponseEntity<ApiResponse<PaymentRecord>> handlePaymentWebhook(
            @RequestHeader(value = "X-Webhook-Signature", required = false) String signature,
            @RequestHeader(value = "X-Webhook-Timestamp", required = false) String timestamp,
            @Valid @RequestBody PaymentWebhookRequest request) {

        // Strict Cryptographic Webhook Authenticity Verification and Replay Protection (Fail-Closed)
        if (!StringUtils.hasText(signature) || !StringUtils.hasText(timestamp)) {
            log.warn("Payment webhook rejected: missing cryptographic signature or timestamp headers for transaction {}",
                    request != null ? request.getTransactionId() : "null");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("UNAUTHORIZED", "Missing required payment webhook cryptographic signature or timestamp"));
        }

        String payloadToVerify = String.join("\n",
                request.getIdempotencyKey(),
                request.getTransactionId(),
                request.getCompanyId().toString(),
                request.getAmountInr().toString(),
                request.getGatewayProvider(),
                request.getPlanCode());
        boolean valid = InternalHmacSigner.verify(
                signature,
                timestamp,
                request.getGatewayProvider(),
                "POST",
                payloadToVerify,
                webhookSigningSecret
        );

        if (!valid) {
            log.warn("Payment webhook rejected: invalid cryptographic signature or expired timestamp for transaction {}",
                    request.getTransactionId());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("UNAUTHORIZED", "Invalid or expired payment webhook cryptographic signature"));
        }

        PaymentRecord record = billingService.processPaymentWebhook(request);
        return ResponseEntity.ok(ApiResponse.success("Payment webhook processed successfully", record));
    }

    /**
     * Resolves the authoritative company ID for the request while enforcing strict tenant boundaries.
     * Prevents Insecure Direct Object Reference (IDOR) attacks by rejecting cross-tenant parameter tampering.
     */
    private Long resolveAndVerifyCompanyId(Long requestedCompanyId) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAuthenticated = auth != null && auth.isAuthenticated() && !"anonymousUser".equalsIgnoreCase(auth.getName());
        Long verifiedCompanyId = InternalTenantContext.getCompanyId();

        boolean isPlatformAdmin = false;

        if (isAuthenticated) {
            if (auth.getPrincipal() instanceof BillingPrincipal principal) {
                isPlatformAdmin = principal.isPlatformAdmin();
                if (principal.getCompanyId() != null) {
                    verifiedCompanyId = principal.getCompanyId();
                }
            } else if (auth.getAuthorities() != null && auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().contains("ADMIN") || a.getAuthority().contains("SUPER_ADMIN"))) {
                isPlatformAdmin = true;
            }
        }

        if (!isAuthenticated && verifiedCompanyId == null) {
            log.warn("Unauthenticated billing access attempt to company {}", requestedCompanyId);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required to access billing resources");
        }

        // 1. Platform Administrators can view or manage any company's billing
        if (isPlatformAdmin) {
            if (requestedCompanyId != null) {
                return requestedCompanyId;
            }
            if (verifiedCompanyId != null) {
                return verifiedCompanyId;
            }
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Company ID is required for administrative billing access");
        }

        // 2. Regular Company Users: Must possess a verified tenant / company context (Fail-Closed)
        if (verifiedCompanyId == null) {
            log.warn("Access denied: caller lacks verified company context");
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: Verified company context is required for billing operations");
        }

        // 3. Prevent Cross-Tenant IDOR: If caller requests a company ID, it must match verified company ID
        if (requestedCompanyId != null && !requestedCompanyId.equals(verifiedCompanyId)) {
            log.warn("SECURITY ALERT (IDOR): Caller with verifiedCompany={} attempted unauthorized access to requestedCompany={}",
                    verifiedCompanyId, requestedCompanyId);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied: Cross-tenant company access prohibited");
        }

        return verifiedCompanyId;
    }
}
