package com.hyrrapp.modules.webhook.delivery;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.vault.crypto.EncryptedPayload;
import com.hyrrapp.modules.integration.vault.crypto.VaultEncryptionService;
import com.hyrrapp.modules.integration.resilience.OutboundNetworkSecurityService;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.webhook.security.WebhookDestinationValidator;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetter;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetterRepository;
import com.hyrrapp.modules.webhook.recovery.WebhookRecoveryAudit;
import com.hyrrapp.modules.webhook.recovery.WebhookRecoveryAuditRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.InputStream;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.beans.factory.annotation.Autowired;

@Service @Slf4j
public class WebhookDeliveryServiceImpl implements WebhookDeliveryService {
    private static final int MAX_RESPONSE_BYTES = 64 * 1024;
    private final WebhookDeliveryRepository deliveryRepository;
    private final WebhookConfigRepository endpointRepository;
    private final VaultEncryptionService vaultEncryptionService;
    private final WebhookDestinationValidator destinationValidator;
    private final WebhookDeadLetterRepository deadLetterRepository;
    private final WebhookRecoveryAuditRepository recoveryAuditRepository;
    private final PlatformTransactionManager transactionManager;
    private final OutboundNetworkSecurityService outboundNetworkSecurityService;
    private final HttpClient httpClient;

    @Value("${hyrrapp.webhooks.delivery.max-attempts:5}") private int configuredMaxAttempts;
    @Value("${hyrrapp.webhooks.delivery.connect-timeout-seconds:5}") private long connectTimeoutSeconds;
    @Value("${hyrrapp.webhooks.delivery.request-timeout-seconds:10}") private long requestTimeoutSeconds;

    public WebhookDeliveryServiceImpl(
            WebhookDeliveryRepository deliveryRepository,
            WebhookConfigRepository endpointRepository,
            VaultEncryptionService vaultEncryptionService,
            WebhookDestinationValidator destinationValidator,
            WebhookDeadLetterRepository deadLetterRepository,
            WebhookRecoveryAuditRepository recoveryAuditRepository,
            PlatformTransactionManager transactionManager
    ) {
        this(deliveryRepository, endpointRepository, vaultEncryptionService, destinationValidator,
                deadLetterRepository, recoveryAuditRepository, transactionManager, null, null);
    }

    /**
     * Compatibility constructor for callers that provide the shared HTTP client
     * but predate the outbound network security service dependency.
     */
    public WebhookDeliveryServiceImpl(
            WebhookDeliveryRepository deliveryRepository,
            WebhookConfigRepository endpointRepository,
            VaultEncryptionService vaultEncryptionService,
            WebhookDestinationValidator destinationValidator,
            WebhookDeadLetterRepository deadLetterRepository,
            WebhookRecoveryAuditRepository recoveryAuditRepository,
            PlatformTransactionManager transactionManager,
            HttpClient httpClient
    ) {
        this(deliveryRepository, endpointRepository, vaultEncryptionService, destinationValidator,
                deadLetterRepository, recoveryAuditRepository, transactionManager, httpClient, null);
    }

    @Autowired
    public WebhookDeliveryServiceImpl(
            WebhookDeliveryRepository deliveryRepository,
            WebhookConfigRepository endpointRepository,
            VaultEncryptionService vaultEncryptionService,
            WebhookDestinationValidator destinationValidator,
            WebhookDeadLetterRepository deadLetterRepository,
            WebhookRecoveryAuditRepository recoveryAuditRepository,
            PlatformTransactionManager transactionManager,
            @Autowired(required = false) HttpClient httpClient,
            @Autowired(required = false) OutboundNetworkSecurityService outboundNetworkSecurityService
    ) {
        this.deliveryRepository = deliveryRepository;
        this.endpointRepository = endpointRepository;
        this.vaultEncryptionService = vaultEncryptionService;
        this.destinationValidator = destinationValidator;
        this.deadLetterRepository = deadLetterRepository;
        this.recoveryAuditRepository = recoveryAuditRepository;
        this.transactionManager = transactionManager;
        this.outboundNetworkSecurityService = outboundNetworkSecurityService != null
                ? outboundNetworkSecurityService
                : new OutboundNetworkSecurityService(false);
        HttpClient.Builder builder = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5));
        this.outboundNetworkSecurityService.configureHttpClientBuilder(builder);
        this.httpClient = httpClient != null ? httpClient : builder.build();
    }

    @Override @Transactional(readOnly = true)
    public Page<WebhookDeliveryResponse> list(UserPrincipal p, Long endpointId, int page, int size) {
        WebhookConfig endpoint = owned(p, endpointId);
        return deliveryRepository.findByEndpointIdOrderByCreatedAtDesc(endpoint.getId(), PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100))).map(WebhookDeliveryResponse::from);
    }

    @Override @Transactional(readOnly = true)
    public WebhookDeliveryResponse get(UserPrincipal p, Long endpointId, String deliveryId) {
        owned(p, endpointId);
        WebhookDelivery d = deliveryRepository.findByDeliveryId(deliveryId).filter(x -> Objects.equals(x.getEndpointId(), endpointId)).orElseThrow(() -> new ResourceNotFoundException("Webhook delivery not found"));
        return WebhookDeliveryResponse.from(d);
    }

    @Override @Scheduled(fixedDelayString = "${hyrrapp.webhooks.delivery.poll-ms:1000}")
    public void dispatchBatch() {
        for (int i = 0; i < 10; i++) {
            Claim claim = claimNext();
            if (claim == null) return;
            dispatch(claim);
        }
    }

    @Transactional
    Claim claimNext() {
        return new TransactionTemplate(transactionManager).execute(status -> claimNextInTransaction());
    }

    private Claim claimNextInTransaction() {
        LocalDateTime now = LocalDateTime.now();
        Optional<WebhookDelivery> optional = deliveryRepository.lockNextEligible(now);
        if (optional.isEmpty()) return null;
        WebhookDelivery d = optional.get();
        String token = UUID.randomUUID().toString();
        d.setStatus(WebhookDeliveryStatus.DELIVERING); d.setClaimToken(token); d.setClaimedAt(now); d.setClaimUntil(now.plusMinutes(2)); d.setAttemptCount((d.getAttemptCount() == null ? 0 : d.getAttemptCount()) + 1); d.setMaxAttempts(Math.max(1, configuredMaxAttempts)); deliveryRepository.save(d);
        return new Claim(d.getDeliveryId(), token, d.getEndpointId(), d.getPayload(), d.getEventId(), d.getEventType());
    }

    private void dispatch(Claim claim) {
        WebhookConfig endpoint = endpointRepository.findById(claim.endpointId()).orElse(null);
        if (endpoint == null || !"ACTIVE".equals(endpoint.getStatus()) || !Boolean.TRUE.equals(endpoint.getActive())) { finish(claim, false, null, "ENDPOINT_INACTIVE", "Endpoint is not active", false); return; }
        if (!Objects.equals(endpoint.getConfigVersion(), deliveryRepository.findByDeliveryId(claim.deliveryId()).map(WebhookDelivery::getEndpointConfigVersion).orElse(-1))) { finish(claim, false, null, "ENDPOINT_CONFIG_CHANGED", "Endpoint configuration changed before delivery", false); return; }
        try {
            destinationValidator.validate(endpoint.getUrl());
            String secret = decrypt(endpoint);
            String signature = WebhookSignature.headerValue(secret, claim.payload().getBytes(StandardCharsets.UTF_8));
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint.getUrl())).timeout(Duration.ofSeconds(Math.max(1, requestTimeoutSeconds))).header("Content-Type", "application/json").header("User-Agent", "HirrApp-Webhook/1").header("X-Hyrr-Event-Id", claim.eventId()).header("X-Hyrr-Delivery-Id", claim.deliveryId()).header("X-Hyrr-Event-Type", claim.eventType()).header("X-Hyrr-Signature", "v1=" + signature).POST(HttpRequest.BodyPublishers.ofString(claim.payload(), StandardCharsets.UTF_8)).build();
            HttpResponse<InputStream> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) { readBounded(body); }
            int code = response.statusCode();
            if (code >= 200 && code < 300) finish(claim, true, code, null, null, false, 0);
            else if (code == 408 || code == 429 || code >= 500) finish(claim, false, code, "HTTP_RETRYABLE", "Remote endpoint returned a retryable HTTP status", true, retryAfterSeconds(response));
            else finish(claim, false, code, code >= 300 && code < 400 ? "REDIRECT_REJECTED" : "HTTP_PERMANENT", "Remote endpoint returned a non-success HTTP status", false);
        } catch (Exception ex) {
            boolean responseLimit = ex instanceof java.io.IOException && ex.getMessage() != null && ex.getMessage().contains("64 KiB");
            boolean permanent = responseLimit || ex instanceof BusinessException || ex instanceof IllegalArgumentException || ex instanceof IllegalStateException || ex instanceof SecurityException || ex.getClass().getName().contains("SSL");
            finish(claim, false, null, responseLimit ? "RESPONSE_TOO_LARGE" : permanent ? "DELIVERY_CONFIGURATION" : "NETWORK_RETRYABLE", safeMessage(ex), !permanent, 0);
        }
    }

    private byte[] readBounded(InputStream input) throws java.io.IOException {
        byte[] buffer = new byte[4096]; int total = 0; int read;
        while ((read = input.read(buffer)) != -1) { total += read; if (total > MAX_RESPONSE_BYTES) throw new java.io.IOException("Response body exceeded 64 KiB"); }
        return new byte[0];
    }

    @Transactional
    void finish(Claim claim, boolean success, Integer status, String code, String message, boolean retryable) {
        finish(claim, success, status, code, message, retryable, 0);
    }

    void finish(Claim claim, boolean success, Integer status, String code, String message, boolean retryable, long retryAfterSeconds) {
        new TransactionTemplate(transactionManager).execute(tx -> { finishInTransaction(claim, success, status, code, message, retryable, retryAfterSeconds); return null; });
    }

    private void finishInTransaction(Claim claim, boolean success, Integer status, String code, String message, boolean retryable, long retryAfterSeconds) {
        WebhookDelivery d = deliveryRepository.lockByDeliveryId(claim.deliveryId()).orElse(null);
        if (d == null || !Objects.equals(d.getClaimToken(), claim.token()) || d.getStatus() != WebhookDeliveryStatus.DELIVERING) return;
        d.setLastHttpStatus(status); d.setClaimToken(null); d.setClaimUntil(null);
        if (success) { d.setStatus(WebhookDeliveryStatus.SUCCEEDED); d.setCompletedAt(LocalDateTime.now()); }
        else if (retryable && d.getAttemptCount() < d.getMaxAttempts()) { d.setStatus(WebhookDeliveryStatus.RETRY_SCHEDULED); d.setNextAttemptAt(LocalDateTime.now().plusSeconds(retryAfterSeconds > 0 ? Math.min(3600, retryAfterSeconds) : backoffSeconds(d.getAttemptCount()))); d.setFailureCode(code); d.setFailureMessage(message); }
        else {
            d.setStatus(code != null && code.startsWith("ENDPOINT_") ? WebhookDeliveryStatus.CANCELLED : retryable ? WebhookDeliveryStatus.DEAD_LETTERED : WebhookDeliveryStatus.FAILED);
            d.setCompletedAt(LocalDateTime.now()); d.setLastFailureAt(LocalDateTime.now()); d.setFailureCode(code); d.setFailureMessage(message);
            if (d.getStatus() == WebhookDeliveryStatus.DEAD_LETTERED && !deadLetter(d)) { d.setStatus(WebhookDeliveryStatus.FAILED); d.setFailureCode("RECOVERY_OWNER_UNAVAILABLE"); d.setFailureMessage("Delivery owner is unavailable"); }
        }
        deliveryRepository.save(d);
    }

    private boolean deadLetter(WebhookDelivery d) {
        WebhookConfig endpoint = endpointRepository.findById(d.getEndpointId()).orElse(null);
        if (endpoint == null || endpoint.getOwnerUserId() == null) return false;
        WebhookDeadLetter record = deadLetterRepository.findByDeliveryIdAndOwnerUserId(d.getDeliveryId(), endpoint.getOwnerUserId()).orElseGet(() -> WebhookDeadLetter.builder().deliveryId(d.getDeliveryId()).endpointId(d.getEndpointId()).ownerUserId(endpoint.getOwnerUserId()).eventId(d.getEventId()).eventType(d.getEventType()).replayCount(0).build());
        record.setFailureCode(d.getFailureCode()); record.setFailureMessage(d.getFailureMessage()); record.setLastHttpStatus(d.getLastHttpStatus()); record.setAttemptCount(d.getAttemptCount());
        if(record.getFirstFailedAt()==null)record.setFirstFailedAt(d.getLastFailureAt()); if(record.getDeadLetteredAt()==null)record.setDeadLetteredAt(d.getCompletedAt());
        deadLetterRepository.save(record);
        recoveryAuditRepository.save(WebhookRecoveryAudit.builder().ownerUserId(endpoint.getOwnerUserId()).deliveryId(d.getDeliveryId()).endpointId(d.getEndpointId()).action("AUTOMATIC_DEAD_LETTER").outcome("RECORDED").failureCode(d.getFailureCode()).detail("Retry policy exhausted").build());
        return true;
    }

    private long backoffSeconds(int attempt) { long base = Math.min(3600, 5L << Math.min(Math.max(attempt - 1, 0), 9)); return Math.min(3600, base + ThreadLocalRandom.current().nextLong(Math.max(1, base / 4 + 1))); }
    private long retryAfterSeconds(HttpResponse<?> response) {
        String value = response.headers().firstValue("Retry-After").orElse("").trim();
        try { return value.isBlank() ? 0 : Math.max(0, Long.parseLong(value)); }
        catch (NumberFormatException ignored) { return 0; }
    }
    private WebhookConfig owned(UserPrincipal p, Long id) { if (p == null || p.getId() == null) throw new org.springframework.security.access.AccessDeniedException("Authentication is required"); return endpointRepository.findByIdAndOwnerUserId(id, p.getId()).orElseThrow(() -> new ResourceNotFoundException("Webhook endpoint not found")); }
    private String decrypt(WebhookConfig c) { String[] v = c.getSecretToken().split("\\|", -1); if (v.length != 4) throw new IllegalStateException("Webhook secret is unavailable"); return vaultEncryptionService.decrypt(new EncryptedPayload(v[0], v[1], v[2], v[3]), "webhook:" + c.getId()); }
    private String safeMessage(Exception ex) { String m = ex.getMessage(); if (m == null) return "Delivery failed"; String sanitized=m.replaceAll("(?i)(secret|authorization|token)\\s*[:=]\\s*[^, ]+", "$1=[redacted]"); return sanitized.substring(0, Math.min(500, sanitized.length())); }
    private record Claim(String deliveryId, String token, Long endpointId, String payload, String eventId, String eventType) {}
}
