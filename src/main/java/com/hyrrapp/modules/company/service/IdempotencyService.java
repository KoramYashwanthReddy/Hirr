package com.hyrrapp.modules.company.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.hyrrapp.common.exception.IdempotencyConflictException;
import com.hyrrapp.common.exception.IdempotencyInProgressException;
import com.hyrrapp.modules.company.entity.ApiIdempotencyRecord;
import com.hyrrapp.modules.company.entity.IdempotencyOperationStatus;
import com.hyrrapp.modules.company.repository.ApiIdempotencyRecordRepository;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private final ApiIdempotencyRecordRepository idempotencyRecordRepository;
    private final ObjectMapper objectMapper;
    private Clock clock = Clock.systemDefaultZone();

    void setClock(Clock clock) {
        this.clock = clock;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class IdempotencyExecutionResult {
        private boolean cached;
        private Integer statusCode;
        private String responsePayload;
        private String resourceId;
    }

    /**
     * Atomically validates idempotency key, prevents duplicate concurrent execution,
     * and returns cached result if this exact operation has already completed.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<IdempotencyExecutionResult> startOrCheckOperation(
            String idempotencyKey,
            String operationType,
            String actorEmail,
            Object requestPayload) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return Optional.empty();
        }

        String cleanKey = idempotencyKey.trim();
        String cleanOp = operationType != null ? operationType.trim().toUpperCase() : "GENERAL_OPERATION";
        String cleanActor = actorEmail != null ? actorEmail.trim().toLowerCase() : "anonymous";
        String requestHash = computeSha256Fingerprint(requestPayload);

        Optional<ApiIdempotencyRecord> existingOpt = idempotencyRecordRepository
                .findByIdempotencyKeyAndOperationTypeAndActorEmail(cleanKey, cleanOp, cleanActor);

        if (existingOpt.isPresent()) {
            ApiIdempotencyRecord existing = existingOpt.get();
            LocalDateTime now = LocalDateTime.now(clock);

            // Expiration is part of the stored key contract. Do this check on
            // access as well as scheduled cleanup so a delayed cleanup cannot
            // extend response replay beyond the configured 24-hour lifetime.
            if (existing.getExpiresAt() != null && !existing.getExpiresAt().isAfter(now)) {
                existing.setRequestHash(requestHash);
                existing.setStatus(IdempotencyOperationStatus.PENDING);
                existing.setResponseStatusCode(null);
                existing.setResponsePayload(null);
                existing.setResourceId(null);
                existing.setErrorMessage(null);
                existing.setCreatedAt(now);
                existing.setExpiresAt(now.plusHours(24));
                idempotencyRecordRepository.save(existing);
                return Optional.empty();
            }

            // 1. Same key, different payload -> Reject with 409 Conflict
            if (!existing.getRequestHash().equals(requestHash)) {
                log.warn("Idempotency conflict: key '{}' for op '{}' by '{}' reused with different payload fingerprint.",
                        cleanKey, cleanOp, cleanActor);
                throw new IdempotencyConflictException(
                        "Idempotency key '%s' has already been used with a different request payload.".formatted(cleanKey)
                );
            }

            // 2. Same key, already completed -> Return cached response
            if (existing.getStatus() == IdempotencyOperationStatus.COMPLETED) {
                log.info("Idempotent replay served for key '{}' (op: '{}', actor: '{}')", cleanKey, cleanOp, cleanActor);
                return Optional.of(IdempotencyExecutionResult.builder()
                        .cached(true)
                        .statusCode(existing.getResponseStatusCode())
                        .responsePayload(existing.getResponsePayload())
                        .resourceId(existing.getResourceId())
                        .build());
            }

            // 3. Same key, currently pending -> Check if in-progress or stale
            if (existing.getStatus() == IdempotencyOperationStatus.PENDING) {
                if (existing.getCreatedAt().isAfter(now.minusMinutes(5))) {
                    throw new IdempotencyInProgressException(
                            "A request with idempotency key '%s' is currently being processed. Please retry later.".formatted(cleanKey)
                    );
                } else {
                    // Stale pending lock - refresh lock to continue
                    log.warn("Refreshing stale idempotency lock for key '{}'", cleanKey);
                    existing.setCreatedAt(now);
                    existing.setExpiresAt(now.plusHours(24));
                    idempotencyRecordRepository.save(existing);
                    return Optional.empty();
                }
            }

            // 4. Same key, previously failed -> Allow retry
            existing.setStatus(IdempotencyOperationStatus.PENDING);
            existing.setRequestHash(requestHash);
            existing.setErrorMessage(null);
            existing.setCreatedAt(now);
            existing.setExpiresAt(now.plusHours(24));
            idempotencyRecordRepository.save(existing);
            return Optional.empty();
        }

        // Create new pending record
        ApiIdempotencyRecord newRecord = ApiIdempotencyRecord.builder()
                .idempotencyKey(cleanKey)
                .operationType(cleanOp)
                .actorEmail(cleanActor)
                .requestHash(requestHash)
                .status(IdempotencyOperationStatus.PENDING)
                .createdAt(LocalDateTime.now(clock))
                .expiresAt(LocalDateTime.now(clock).plusHours(24))
                .build();

        try {
            idempotencyRecordRepository.save(newRecord);
        } catch (DataIntegrityViolationException ex) {
            // Concurrent race condition: another thread inserted the record concurrently
            log.warn("Concurrent duplicate insert caught for idempotency key '{}': {}", cleanKey, ex.getMessage());
            ApiIdempotencyRecord concurrent = idempotencyRecordRepository
                    .findByIdempotencyKeyAndOperationTypeAndActorEmail(cleanKey, cleanOp, cleanActor)
                    .orElseThrow(() -> ex);

            if (!concurrent.getRequestHash().equals(requestHash)) {
                throw new IdempotencyConflictException(
                        "Idempotency key '%s' has already been used with a different request payload.".formatted(cleanKey)
                );
            }
            if (concurrent.getStatus() == IdempotencyOperationStatus.COMPLETED) {
                return Optional.of(IdempotencyExecutionResult.builder()
                        .cached(true)
                        .statusCode(concurrent.getResponseStatusCode())
                        .responsePayload(concurrent.getResponsePayload())
                        .resourceId(concurrent.getResourceId())
                        .build());
            }
            throw new IdempotencyInProgressException(
                    "A request with idempotency key '%s' is currently being processed.".formatted(cleanKey)
            );
        }

        return Optional.empty();
    }

    /**
     * Records successful completion and caches response payload.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void completeOperation(
            String idempotencyKey,
            String operationType,
            String actorEmail,
            Object responsePayload,
            int statusCode,
            String resourceId) {

        if (idempotencyKey == null || idempotencyKey.isBlank()) return;

        String cleanKey = idempotencyKey.trim();
        String cleanOp = operationType != null ? operationType.trim().toUpperCase() : "GENERAL_OPERATION";
        String cleanActor = actorEmail != null ? actorEmail.trim().toLowerCase() : "anonymous";

        idempotencyRecordRepository.findByIdempotencyKeyAndOperationTypeAndActorEmail(cleanKey, cleanOp, cleanActor)
                .ifPresent(record -> {
                    record.setStatus(IdempotencyOperationStatus.COMPLETED);
                    record.setResponseStatusCode(statusCode);
                    record.setResourceId(resourceId);
                    if (responsePayload != null) {
                        try {
                            if (responsePayload instanceof String str) {
                                record.setResponsePayload(str);
                            } else {
                                record.setResponsePayload(objectMapper.writeValueAsString(responsePayload));
                            }
                        } catch (JsonProcessingException e) {
                            record.setResponsePayload(responsePayload.toString());
                        }
                    }
                    idempotencyRecordRepository.save(record);
                });
    }

    /**
     * Marks the operation as failed so it can be retried safely.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void failOperation(String idempotencyKey, String operationType, String actorEmail, String errorMessage) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) return;

        String cleanKey = idempotencyKey.trim();
        String cleanOp = operationType != null ? operationType.trim().toUpperCase() : "GENERAL_OPERATION";
        String cleanActor = actorEmail != null ? actorEmail.trim().toLowerCase() : "anonymous";

        idempotencyRecordRepository.findByIdempotencyKeyAndOperationTypeAndActorEmail(cleanKey, cleanOp, cleanActor)
                .ifPresent(record -> {
                    record.setStatus(IdempotencyOperationStatus.FAILED);
                    record.setErrorMessage(errorMessage);
                    idempotencyRecordRepository.save(record);
                });
    }

    public String computeSha256Fingerprint(Object payload) {
        if (payload == null) return "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"; // Empty hash
        try {
            String json;
            if (payload instanceof String str) {
                json = str.trim();
            } else {
                json = objectMapper.writeValueAsString(payload);
            }
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(json.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException | JsonProcessingException e) {
            return Integer.toHexString(payload.hashCode());
        }
    }

    /** Removes expired response snapshots so application response PII is retained only for the replay window. */
    @Scheduled(fixedDelayString = "${hyrrapp.idempotency.cleanup-interval-ms:3600000}")
    @Transactional
    public void cleanupExpiredRecords() {
        idempotencyRecordRepository.deleteByExpiresAtLessThanEqual(LocalDateTime.now(clock));
    }
}
