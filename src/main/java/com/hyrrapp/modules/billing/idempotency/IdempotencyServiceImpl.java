package com.hyrrapp.modules.billing.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
public class IdempotencyServiceImpl implements IdempotencyService {

    public static final Duration DEFAULT_LEASE_DURATION = Duration.ofMinutes(15);
    public static final Duration DEFAULT_RETENTION_DURATION = Duration.ofHours(24);
    public static final int DEFAULT_MAX_ATTEMPTS = 3;

    private final BillingIdempotencyRepository idempotencyRepository;
    private final IdempotencyKeyValidator keyValidator;
    private final IdempotencyFingerprintService fingerprintService;
    private final ObjectMapper objectMapper;

    @Override
    public <T> T execute(String idempotencyKey,
                         String scope,
                         Long billingAccountId,
                         IdempotencyOperationType operationType,
                         Object requestPayload,
                         Class<T> responseClass,
                         Supplier<T> operation) {
        return execute(idempotencyKey, scope, billingAccountId, operationType, requestPayload, responseClass, operation, DEFAULT_LEASE_DURATION);
    }

    @Override
    public <T> T execute(String idempotencyKey,
                         String scope,
                         Long billingAccountId,
                         IdempotencyOperationType operationType,
                         Object requestPayload,
                         Class<T> responseClass,
                         Supplier<T> operation,
                         Duration leaseDuration) {

        // 1. If no idempotency key provided, execute without idempotency registration
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return operation.get();
        }

        String workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);

        // 2. Claim operation or retrieve existing
        BillingIdempotencyEntity entity = claimOperation(idempotencyKey, scope, billingAccountId,
                operationType, requestPayload, workerId, leaseDuration);

        // 3. If entity was already completed, replay cached response
        if (entity.getStatus() == IdempotencyRecordStatus.SUCCEEDED) {
            log.info("Idempotency HIT for key {} (scope {}). Replaying cached response without side-effects.",
                    idempotencyKey, entity.getScope());
            return deserializeCachedResponse(entity.getResponsePayload(), responseClass);
        }

        Long fencingToken = entity.getFencingToken();

        // 4. Execute the actual business operation
        T result;
        try {
            result = operation.get();
        } catch (Exception ex) {
            failOperation(entity, workerId, fencingToken, ex);
            throw ex;
        }

        // 5. Complete operation under fencing token protection
        completeOperation(entity, workerId, fencingToken, result);
        return result;
    }

    @Override
    @Transactional
    public BillingIdempotencyEntity claimOperation(String idempotencyKey,
                                                   String scope,
                                                   Long billingAccountId,
                                                   IdempotencyOperationType operationType,
                                                   Object requestPayload,
                                                   String workerId,
                                                   Duration leaseDuration) {
        // Validate key format and length
        keyValidator.validate(idempotencyKey);

        // Resolve canonical scope (tenant isolation)
        String resolvedScope = resolveScope(scope, billingAccountId);

        // Calculate deterministic request fingerprint
        String incomingFingerprint = fingerprintService.calculateFingerprint(requestPayload);

        Duration effectiveLease = leaseDuration != null ? leaseDuration : DEFAULT_LEASE_DURATION;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plus(effectiveLease);

        // Check if record already exists
        Optional<BillingIdempotencyEntity> existingOpt = idempotencyRepository.findByScopeAndIdempotencyKey(resolvedScope, idempotencyKey);
        if (existingOpt.isPresent()) {
            return handleExistingRecord(existingOpt.get(), incomingFingerprint, workerId, expiresAt);
        }

        // Atomically create new record with fencing token 1
        BillingIdempotencyEntity newRecord = BillingIdempotencyEntity.builder()
                .idempotencyKey(idempotencyKey)
                .scope(resolvedScope)
                .billingAccountId(billingAccountId)
                .operationType(operationType)
                .requestFingerprint(incomingFingerprint)
                .status(IdempotencyRecordStatus.IN_PROGRESS)
                .ownerWorkerId(workerId)
                .fencingToken(1L)
                .lastHeartbeatAt(now)
                .attemptCount(1)
                .createdAt(now)
                .updatedAt(now)
                .expiresAt(expiresAt)
                .version(0L)
                .build();

        try {
            return idempotencyRepository.saveAndFlush(newRecord);
        } catch (DataIntegrityViolationException dive) {
            // Concurrent insert collision caught by unique constraint uq_billing_idempotency_scope_key
            log.info("Concurrent insert caught for idempotency key {} in scope {}. Reloading record.", idempotencyKey, resolvedScope);
            BillingIdempotencyEntity concurrentRecord = idempotencyRepository.findByScopeAndIdempotencyKey(resolvedScope, idempotencyKey)
                    .orElseThrow(() -> new IllegalStateException("Failed to retrieve concurrent idempotency record", dive));
            return handleExistingRecord(concurrentRecord, incomingFingerprint, workerId, expiresAt);
        }
    }

    private BillingIdempotencyEntity handleExistingRecord(BillingIdempotencyEntity existing,
                                                          String incomingFingerprint,
                                                          String workerId,
                                                          LocalDateTime newExpiresAt) {
        // Step 1: Detect Request Payload / Parameter Conflict
        if (!existing.getRequestFingerprint().equals(incomingFingerprint)) {
            log.warn("Idempotency conflict detected for key {}: existing fingerprint {} vs incoming {}",
                    existing.getIdempotencyKey(), existing.getRequestFingerprint(), incomingFingerprint);
            throw new IdempotencyConflictException(existing.getIdempotencyKey(),
                    existing.getRequestFingerprint(), incomingFingerprint);
        }

        // Step 2: If already succeeded, return immediately for replay
        if (existing.getStatus() == IdempotencyRecordStatus.SUCCEEDED) {
            return existing;
        }

        // Step 3: Check ambiguous or final failed states
        if (existing.getStatus() == IdempotencyRecordStatus.OUTCOME_UNKNOWN
                || existing.getStatus() == IdempotencyRecordStatus.RECONCILIATION_REQUIRED) {
            log.warn("Idempotency key {} in scope {} requires reconciliation (status={})",
                    existing.getIdempotencyKey(), existing.getScope(), existing.getStatus());
            throw new IdempotencyReconciliationRequiredException(existing.getIdempotencyKey(), existing.getResourceId(),
                    "Operation previously produced an ambiguous outcome or timed out. Authoritative reconciliation required before retry.");
        }

        if (existing.getStatus() == IdempotencyRecordStatus.FAILED_FINAL) {
            log.warn("Idempotency key {} in scope {} previously failed permanently: {}",
                    existing.getIdempotencyKey(), existing.getScope(), existing.getErrorMessage());
            throw new IllegalStateException("Operation with key '" + existing.getIdempotencyKey() + "' previously failed permanently: " + existing.getErrorMessage());
        }

        LocalDateTime now = LocalDateTime.now();

        // Step 4: If in progress or waiting, check lease expiry
        if (existing.isProcessing() || existing.getStatus() == IdempotencyRecordStatus.WAITING_FOR_EXTERNAL_RESULT) {
            if (!existing.isExpired()) {
                log.warn("Operation with key {} is currently active (status={}, attempt={})",
                        existing.getIdempotencyKey(), existing.getStatus(), existing.getAttemptCount());
                throw new IdempotencyInProgressException(existing.getIdempotencyKey());
            }

            // Lease expired: worker crashed or stalled. Reclaim lease and increment fencing token!
            log.warn("Lease expired for idempotency key {}. Worker {} reclaiming lease with incremented fencing token.",
                    existing.getIdempotencyKey(), workerId);
            existing.setAttemptCount(existing.getAttemptCount() + 1);
            existing.setOwnerWorkerId(workerId);
            existing.setFencingToken((existing.getFencingToken() != null ? existing.getFencingToken() : 1L) + 1L);
            existing.setStatus(IdempotencyRecordStatus.IN_PROGRESS);
            existing.setLastHeartbeatAt(now);
            existing.setExpiresAt(newExpiresAt);
            existing.setUpdatedAt(now);
            return idempotencyRepository.saveAndFlush(existing);
        }

        // Step 5: If FAILED_RETRYABLE or RETRY_SCHEDULED, allow retry
        if (existing.getStatus() == IdempotencyRecordStatus.FAILED_RETRYABLE
                || existing.getStatus() == IdempotencyRecordStatus.RETRY_SCHEDULED) {
            log.info("Retrying eligible operation for key {} (attempt {})", existing.getIdempotencyKey(), existing.getAttemptCount() + 1);
            existing.setAttemptCount(existing.getAttemptCount() + 1);
            existing.setOwnerWorkerId(workerId);
            existing.setFencingToken((existing.getFencingToken() != null ? existing.getFencingToken() : 1L) + 1L);
            existing.setStatus(IdempotencyRecordStatus.IN_PROGRESS);
            existing.setLastHeartbeatAt(now);
            existing.setExpiresAt(newExpiresAt);
            existing.setUpdatedAt(now);
            return idempotencyRepository.saveAndFlush(existing);
        }

        return existing;
    }

    @Override
    @Transactional
    public void heartbeat(Long recordId, String workerId, Long fencingToken, Duration leaseExtension) {
        BillingIdempotencyEntity entity = idempotencyRepository.findById(recordId)
                .orElseThrow(() -> new IllegalArgumentException("Idempotency record not found: " + recordId));

        validateFencingToken(entity, workerId, fencingToken);

        LocalDateTime now = LocalDateTime.now();
        Duration extension = leaseExtension != null ? leaseExtension : DEFAULT_LEASE_DURATION;
        LocalDateTime newExpiresAt = now.plus(extension);

        int updated = idempotencyRepository.heartbeat(recordId, workerId, fencingToken, newExpiresAt, now);
        if (updated == 0) {
            log.warn("Heartbeat failed for operation {} (worker {}, fencing token {}). State changed concurrently.",
                    recordId, workerId, fencingToken);
        } else {
            log.debug("Heartbeat extended lease for operation {} to {}", recordId, newExpiresAt);
        }
    }

    @Override
    @Transactional
    public void markWaitingForExternalResult(Long recordId, String workerId, Long fencingToken, String providerOperationRef) {
        BillingIdempotencyEntity entity = idempotencyRepository.findById(recordId)
                .orElseThrow(() -> new IllegalArgumentException("Idempotency record not found: " + recordId));

        validateFencingToken(entity, workerId, fencingToken);

        entity.setStatus(IdempotencyRecordStatus.WAITING_FOR_EXTERNAL_RESULT);
        entity.setProviderOperationRef(providerOperationRef);
        entity.setLastHeartbeatAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());
        idempotencyRepository.saveAndFlush(entity);
        log.info("Operation {} marked WAITING_FOR_EXTERNAL_RESULT (providerRef={}) by worker {}",
                recordId, providerOperationRef, workerId);
    }

    @Override
    @Transactional
    public void completeOperation(Long recordId, String workerId, Long fencingToken, Object result) {
        BillingIdempotencyEntity entity = idempotencyRepository.findById(recordId)
                .orElseThrow(() -> new IllegalArgumentException("Idempotency record not found: " + recordId));
        completeOperation(entity, workerId, fencingToken, result);
    }

    public void completeOperation(BillingIdempotencyEntity entity, String workerId, Long fencingToken, Object result) {
        validateFencingToken(entity, workerId, fencingToken);

        LocalDateTime now = LocalDateTime.now();
        entity.setStatus(IdempotencyRecordStatus.SUCCEEDED);
        entity.setCompletedAt(now);
        entity.setUpdatedAt(now);
        entity.setExpiresAt(now.plus(DEFAULT_RETENTION_DURATION));
        entity.setErrorCategory(null);
        entity.setErrorMessage(null);

        if (result != null) {
            entity.setResourceId(extractResourceId(result));
            entity.setResponsePayload(serializeSafeResponse(result));
        }

        idempotencyRepository.saveAndFlush(entity);
        log.info("Operation {} SUCCEEDED under fencing token {} by worker {}", entity.getId(), fencingToken, workerId);
    }

    @Override
    @Transactional
    public void failOperation(Long recordId, String workerId, Long fencingToken, Exception ex) {
        BillingIdempotencyEntity entity = idempotencyRepository.findById(recordId)
                .orElseThrow(() -> new IllegalArgumentException("Idempotency record not found: " + recordId));
        failOperation(entity, workerId, fencingToken, ex);
    }

    public void failOperation(BillingIdempotencyEntity entity, String workerId, Long fencingToken, Exception ex) {
        validateFencingToken(entity, workerId, fencingToken);

        String errorMsg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
        if (errorMsg.length() > 500) {
            errorMsg = errorMsg.substring(0, 497) + "...";
        }
        entity.setErrorMessage(errorMsg);

        String exName = ex.getClass().getSimpleName().toLowerCase();
        String msgLower = errorMsg.toLowerCase();

        if (exName.contains("timeout") || msgLower.contains("timeout") || msgLower.contains("timed out") || msgLower.contains("connection reset")) {
            entity.setStatus(IdempotencyRecordStatus.OUTCOME_UNKNOWN);
            entity.setErrorCategory("GATEWAY_TIMEOUT");
        } else if (ex instanceof IllegalArgumentException || ex instanceof IllegalStateException || ex instanceof IdempotencyConflictException) {
            entity.setStatus(IdempotencyRecordStatus.FAILED_FINAL);
            entity.setErrorCategory("VALIDATION_FAILURE");
        } else {
            entity.setStatus(IdempotencyRecordStatus.FAILED_RETRYABLE);
            entity.setErrorCategory("TRANSIENT_ERROR");
        }

        entity.setUpdatedAt(LocalDateTime.now());
        idempotencyRepository.saveAndFlush(entity);
        log.warn("Operation {} marked {} by worker {}: {}", entity.getId(), entity.getStatus(), workerId, errorMsg);
    }

    private void validateFencingToken(BillingIdempotencyEntity entity, String workerId, Long attemptedFencingToken) {
        if (attemptedFencingToken == null) {
            return;
        }
        Long currentFencingToken = entity.getFencingToken() != null ? entity.getFencingToken() : 1L;
        if (!attemptedFencingToken.equals(currentFencingToken)) {
            log.error("Stale worker attempt detected for operation {}: attempted token {}, current token {}",
                    entity.getId(), attemptedFencingToken, currentFencingToken);
            throw new StaleWorkerFencingException(entity.getId(), workerId, attemptedFencingToken, currentFencingToken);
        }
    }

    @Override
    @Transactional
    public int recoverStaleOperations() {
        LocalDateTime now = LocalDateTime.now();
        List<BillingIdempotencyEntity> staleRecords = idempotencyRepository.findStaleProcessingLeases(now);
        int count = 0;

        for (BillingIdempotencyEntity record : staleRecords) {
            log.warn("Recovering stale idempotency operation {} (key={}, status={}, owner={}, expiresAt={})",
                    record.getId(), record.getIdempotencyKey(), record.getStatus(), record.getOwnerWorkerId(), record.getExpiresAt());

            if (record.getStatus() == IdempotencyRecordStatus.WAITING_FOR_EXTERNAL_RESULT) {
                // Ambiguous external outcome must not be blindly retried
                record.setStatus(IdempotencyRecordStatus.RECONCILIATION_REQUIRED);
                record.setErrorCategory("EXTERNAL_TIMEOUT_RECONCILIATION");
                record.setErrorMessage("Operation was awaiting external provider result when worker lease lapsed. Requires authoritative reconciliation.");
            } else if (record.getAttemptCount() != null && record.getAttemptCount() >= DEFAULT_MAX_ATTEMPTS) {
                // Max retry attempts exceeded
                record.setStatus(IdempotencyRecordStatus.RECONCILIATION_REQUIRED);
                record.setErrorCategory("MAX_ATTEMPTS_EXCEEDED");
                record.setErrorMessage("Maximum retry attempts (" + DEFAULT_MAX_ATTEMPTS + ") reached without successful resolution.");
            } else {
                // Safe to reschedule for retry
                record.setStatus(IdempotencyRecordStatus.RETRY_SCHEDULED);
                record.setOwnerWorkerId(null);
            }

            record.setUpdatedAt(now);
            idempotencyRepository.saveAndFlush(record);
            count++;
        }

        if (count > 0) {
            log.info("Distributed Operation Recovery: successfully recovered {} stale operations.", count);
        }
        return count;
    }

    private String resolveScope(String scope, Long billingAccountId) {
        if (billingAccountId != null) {
            return "ACCOUNT:" + billingAccountId;
        }
        if (scope != null && !scope.isBlank()) {
            return scope.trim().toUpperCase();
        }
        return "GLOBAL";
    }

    private String extractResourceId(Object result) {
        if (result == null) return null;
        try {
            var methods = result.getClass().getMethods();
            for (var m : methods) {
                String name = m.getName();
                if ((name.equals("getCheckoutReference") || name.equals("getTransactionNo")
                        || name.equals("getInvoiceNumber") || name.equals("getRefundNo")
                        || name.equals("getSubscriptionId") || name.equals("getId"))
                        && m.getParameterCount() == 0) {
                    Object val = m.invoke(result);
                    if (val != null) {
                        return String.valueOf(val);
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Unable to extract resource ID from result: {}", ex.getMessage());
        }
        return null;
    }

    private String serializeSafeResponse(Object result) {
        if (result == null) return null;
        try {
            return objectMapper.writeValueAsString(result);
        } catch (Exception ex) {
            log.warn("Failed to serialize response object: {}", ex.getMessage());
            return String.valueOf(result);
        }
    }

    private <T> T deserializeCachedResponse(String payload, Class<T> clazz) {
        if (payload == null || clazz == null || clazz == Void.class) {
            return null;
        }
        try {
            return objectMapper.readValue(payload, clazz);
        } catch (Exception ex) {
            log.warn("Failed to deserialize cached response payload into {}: {}", clazz.getSimpleName(), ex.getMessage());
            return null;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BillingIdempotencyEntity> findByScopeAndKey(String scope, String idempotencyKey) {
        return idempotencyRepository.findByScopeAndIdempotencyKey(scope, idempotencyKey);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BillingIdempotencyEntity> findById(Long id) {
        return idempotencyRepository.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BillingIdempotencyEntity> listRecords(IdempotencyRecordStatus status,
                                                      IdempotencyOperationType operationType,
                                                      String scope,
                                                      Pageable pageable) {
        if (status != null) {
            return idempotencyRepository.findByStatus(status, pageable);
        }
        if (operationType != null) {
            return idempotencyRepository.findByOperationType(operationType, pageable);
        }
        if (scope != null && !scope.isBlank()) {
            return idempotencyRepository.findByScope(scope.trim().toUpperCase(), pageable);
        }
        return idempotencyRepository.findAll(pageable);
    }

    @Override
    @Transactional
    public BillingIdempotencyEntity reconcile(Long recordId, String resolution, String actorEmail) {
        BillingIdempotencyEntity record = idempotencyRepository.findById(recordId)
                .orElseThrow(() -> new IllegalArgumentException("Idempotency record not found: " + recordId));

        log.info("Administrator {} reconciling idempotency record {} (current: {}) with resolution: {}",
                actorEmail, recordId, record.getStatus(), resolution);

        if ("RESOLVE_SUCCESS".equalsIgnoreCase(resolution)) {
            record.setStatus(IdempotencyRecordStatus.SUCCEEDED);
            record.setCompletedAt(LocalDateTime.now());
            record.setErrorMessage(null);
            record.setReconciliationNotes("Resolved as success by " + actorEmail);
        } else if ("ALLOW_RETRY".equalsIgnoreCase(resolution)) {
            record.setStatus(IdempotencyRecordStatus.FAILED_RETRYABLE);
            record.setErrorMessage("Administrative override: safe retry permitted by " + actorEmail);
            record.setReconciliationNotes("Safe retry authorized by " + actorEmail);
        } else if ("TERMINATE_FAILURE".equalsIgnoreCase(resolution)) {
            record.setStatus(IdempotencyRecordStatus.FAILED_FINAL);
            record.setErrorMessage("Administrative override: marked final failure by " + actorEmail);
            record.setReconciliationNotes("Terminated as final failure by " + actorEmail);
        } else if ("CANCEL".equalsIgnoreCase(resolution)) {
            record.setStatus(IdempotencyRecordStatus.CANCELLED);
            record.setErrorMessage("Cancelled by administrative reconciliation: " + actorEmail);
            record.setReconciliationNotes("Cancelled by " + actorEmail);
        } else {
            throw new IllegalArgumentException("Unknown reconciliation resolution: " + resolution);
        }

        return idempotencyRepository.saveAndFlush(record);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getLiveStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalRecords", idempotencyRepository.count());
        stats.put("succeeded", idempotencyRepository.countByStatus(IdempotencyRecordStatus.SUCCEEDED));
        stats.put("inProgress", idempotencyRepository.countByStatus(IdempotencyRecordStatus.IN_PROGRESS));
        stats.put("waitingForExternalResult", idempotencyRepository.countByStatus(IdempotencyRecordStatus.WAITING_FOR_EXTERNAL_RESULT));
        stats.put("retryScheduled", idempotencyRepository.countByStatus(IdempotencyRecordStatus.RETRY_SCHEDULED));
        stats.put("failedFinal", idempotencyRepository.countByStatus(IdempotencyRecordStatus.FAILED_FINAL));
        stats.put("failedRetryable", idempotencyRepository.countByStatus(IdempotencyRecordStatus.FAILED_RETRYABLE));
        stats.put("outcomeUnknown", idempotencyRepository.countByStatus(IdempotencyRecordStatus.OUTCOME_UNKNOWN));
        stats.put("reconciliationRequired", idempotencyRepository.countByStatus(IdempotencyRecordStatus.RECONCILIATION_REQUIRED));
        stats.put("cancelled", idempotencyRepository.countByStatus(IdempotencyRecordStatus.CANCELLED));
        stats.put("duplicatesPrevented", idempotencyRepository.countDuplicatesPrevented());
        return stats;
    }
}
