package com.hyrrapp.modules.company.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.IdempotencyConflictException;
import com.hyrrapp.common.exception.IdempotencyInProgressException;
import com.hyrrapp.modules.company.entity.ApiIdempotencyRecord;
import com.hyrrapp.modules.company.entity.IdempotencyOperationStatus;
import com.hyrrapp.modules.company.repository.ApiIdempotencyRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 21: Idempotency Service Unit Tests")
public class IdempotencyServiceTest {

    @Mock
    private ApiIdempotencyRecordRepository idempotencyRecordRepository;

    private ObjectMapper objectMapper;
    private IdempotencyService idempotencyService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        idempotencyService = new IdempotencyService(idempotencyRecordRepository, objectMapper);
    }

    @Test
    @DisplayName("Deterministic SHA-256 fingerprinting for payloads")
    void testSha256Fingerprint() {
        Map<String, String> payload1 = Map.of("companyName", "Acme Corp", "regNo", "12345");
        Map<String, String> payload2 = Map.of("companyName", "Acme Corp", "regNo", "12345");
        Map<String, String> payload3 = Map.of("companyName", "Different Corp", "regNo", "12345");

        String hash1 = idempotencyService.computeSha256Fingerprint(payload1);
        String hash2 = idempotencyService.computeSha256Fingerprint(payload2);
        String hash3 = idempotencyService.computeSha256Fingerprint(payload3);

        assertNotNull(hash1);
        assertEquals(64, hash1.length(), "SHA-256 hex string must be 64 characters");
        assertEquals(hash1, hash2, "Identical payloads must yield identical fingerprints");
        assertNotEquals(hash1, hash3, "Different payloads must yield different fingerprints");
    }

    @Test
    @DisplayName("New idempotency key: creates PENDING record and allows execution")
    void testFirstRequestWithNewKey() {
        String key = "req-12345";
        String opType = "COMPANY_REGISTRATION";
        String actor = "user@example.com";
        Map<String, String> payload = Map.of("action", "register");

        when(idempotencyRecordRepository.findByIdempotencyKeyAndOperationTypeAndActorEmail(key, opType, actor))
                .thenReturn(Optional.empty());

        Optional<IdempotencyService.IdempotencyExecutionResult> result =
                idempotencyService.startOrCheckOperation(key, opType, actor, payload);

        assertTrue(result.isEmpty(), "First execution should return empty Optional so service proceeds");

        ArgumentCaptor<ApiIdempotencyRecord> captor = ArgumentCaptor.forClass(ApiIdempotencyRecord.class);
        verify(idempotencyRecordRepository).save(captor.capture());

        ApiIdempotencyRecord saved = captor.getValue();
        assertEquals(key, saved.getIdempotencyKey());
        assertEquals(opType, saved.getOperationType());
        assertEquals(actor, saved.getActorEmail());
        assertEquals(IdempotencyOperationStatus.PENDING, saved.getStatus());
        assertNotNull(saved.getRequestHash());
    }

    @Test
    @DisplayName("Idempotent replay: same key and identical payload returns cached result")
    void testIdempotentReplay() {
        String key = "req-replay-999";
        String opType = "STAGE_SUBMIT";
        String actor = "admin@example.com";
        Map<String, String> payload = Map.of("stageKey", "BUSINESS_REGISTRATION", "status", "APPROVED");

        String requestHash = idempotencyService.computeSha256Fingerprint(payload);

        ApiIdempotencyRecord completedRecord = ApiIdempotencyRecord.builder()
                .id(1L)
                .idempotencyKey(key)
                .operationType(opType)
                .actorEmail(actor)
                .requestHash(requestHash)
                .status(IdempotencyOperationStatus.COMPLETED)
                .responseStatusCode(200)
                .responsePayload("{\"status\":\"SUCCESS\",\"stage\":\"APPROVED\"}")
                .resourceId("CASE-101")
                .createdAt(LocalDateTime.now().minusMinutes(2))
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        when(idempotencyRecordRepository.findByIdempotencyKeyAndOperationTypeAndActorEmail(key, opType, actor))
                .thenReturn(Optional.of(completedRecord));

        Optional<IdempotencyService.IdempotencyExecutionResult> result =
                idempotencyService.startOrCheckOperation(key, opType, actor, payload);

        assertTrue(result.isPresent(), "Replay must return cached execution result");
        assertTrue(result.get().isCached());
        assertEquals(200, result.get().getStatusCode());
        assertEquals("CASE-101", result.get().getResourceId());
        assertTrue(result.get().getResponsePayload().contains("APPROVED"));

        // No new save should have been called
        verify(idempotencyRecordRepository, never()).save(any());
    }

    @Test
    @DisplayName("Expired idempotency record can be reused without replaying its old response")
    void testExpiredRecordStartsNewReplayWindow() {
        String key = "expired-replay-key";
        String opType = "JOB_APPLICATION_SUBMISSION";
        String actor = "candidate@example.com";
        Map<String, String> payload = Map.of("jobId", "501", "request", "updated");
        ApiIdempotencyRecord expired = ApiIdempotencyRecord.builder()
                .id(21L)
                .idempotencyKey(key)
                .operationType(opType)
                .actorEmail(actor)
                .requestHash("old-request-hash")
                .status(IdempotencyOperationStatus.COMPLETED)
                .responseStatusCode(201)
                .responsePayload("{\"private\":\"old response\"}")
                .resourceId("old-resource")
                .errorMessage("old error")
                .createdAt(LocalDateTime.now().minusDays(2))
                .expiresAt(LocalDateTime.now().minusSeconds(1))
                .build();
        when(idempotencyRecordRepository.findByIdempotencyKeyAndOperationTypeAndActorEmail(key, opType, actor))
                .thenReturn(Optional.of(expired));

        Optional<IdempotencyService.IdempotencyExecutionResult> result =
                idempotencyService.startOrCheckOperation(key, opType, actor, payload);

        assertTrue(result.isEmpty());
        assertEquals(idempotencyService.computeSha256Fingerprint(payload), expired.getRequestHash());
        assertEquals(IdempotencyOperationStatus.PENDING, expired.getStatus());
        assertNull(expired.getResponsePayload());
        assertNull(expired.getResponseStatusCode());
        assertNull(expired.getResourceId());
        assertNull(expired.getErrorMessage());
        assertTrue(expired.getExpiresAt().isAfter(LocalDateTime.now().plusHours(23)));
        verify(idempotencyRecordRepository).save(expired);
    }

    @Test
    @DisplayName("Expired idempotency response records are eligible for scheduled cleanup")
    void testExpiredRecordCleanupDelegatesToRepository() {
        LocalDateTime now = LocalDateTime.of(2026, 10, 22, 12, 0);
        idempotencyService.setClock(Clock.fixed(now.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));
        idempotencyService.cleanupExpiredRecords();

        verify(idempotencyRecordRepository).deleteByExpiresAtLessThanEqual(now);
    }

    @Test
    @DisplayName("Completed response replays immediately before the 24-hour expiry")
    void completedResponseReplaysImmediatelyBeforeExpiry() {
        LocalDateTime expiresAt = LocalDateTime.of(2026, 10, 22, 12, 0);
        LocalDateTime now = expiresAt.minusNanos(1);
        idempotencyService.setClock(fixedClock(now));
        Map<String, String> payload = Map.of("jobId", "501");
        ApiIdempotencyRecord record = completedRecord(payload, expiresAt);
        when(idempotencyRecordRepository.findByIdempotencyKeyAndOperationTypeAndActorEmail("boundary-key", "JOB_APPLICATION_SUBMISSION", "candidate@example.com"))
                .thenReturn(Optional.of(record));

        Optional<IdempotencyService.IdempotencyExecutionResult> result = idempotencyService.startOrCheckOperation(
                "boundary-key", "JOB_APPLICATION_SUBMISSION", "candidate@example.com", payload);

        assertTrue(result.isPresent());
        assertTrue(result.get().isCached());
        verify(idempotencyRecordRepository, never()).save(any());
    }

    @Test
    @DisplayName("At the exact 24-hour expiry, a response is no longer replayed")
    void responseExpiresAtExactBoundary() {
        LocalDateTime expiresAt = LocalDateTime.of(2026, 10, 22, 12, 0);
        idempotencyService.setClock(fixedClock(expiresAt));
        Map<String, String> payload = Map.of("jobId", "501");
        ApiIdempotencyRecord record = completedRecord(payload, expiresAt);
        when(idempotencyRecordRepository.findByIdempotencyKeyAndOperationTypeAndActorEmail("boundary-key", "JOB_APPLICATION_SUBMISSION", "candidate@example.com"))
                .thenReturn(Optional.of(record));

        Optional<IdempotencyService.IdempotencyExecutionResult> result = idempotencyService.startOrCheckOperation(
                "boundary-key", "JOB_APPLICATION_SUBMISSION", "candidate@example.com", payload);

        assertTrue(result.isEmpty());
        assertEquals(IdempotencyOperationStatus.PENDING, record.getStatus());
        assertNull(record.getResponsePayload());
        assertEquals(expiresAt, record.getCreatedAt());
        assertEquals(expiresAt.plusHours(24), record.getExpiresAt());
        verify(idempotencyRecordRepository).save(record);
    }

    @Test
    @DisplayName("Cleanup schedule is configurable and transactional")
    void cleanupScheduleAndTransactionAreDeclared() throws Exception {
        Scheduled scheduled = IdempotencyService.class.getMethod("cleanupExpiredRecords").getAnnotation(Scheduled.class);
        Transactional transactional = IdempotencyService.class.getMethod("cleanupExpiredRecords").getAnnotation(Transactional.class);

        assertNotNull(scheduled);
        assertEquals("${hyrrapp.idempotency.cleanup-interval-ms:3600000}", scheduled.fixedDelayString());
        assertNotNull(transactional);
    }

    private Clock fixedClock(LocalDateTime time) {
        ZoneId zone = ZoneId.systemDefault();
        return Clock.fixed(time.atZone(zone).toInstant(), zone);
    }

    private ApiIdempotencyRecord completedRecord(Map<String, String> payload, LocalDateTime expiresAt) {
        return ApiIdempotencyRecord.builder()
                .idempotencyKey("boundary-key")
                .operationType("JOB_APPLICATION_SUBMISSION")
                .actorEmail("candidate@example.com")
                .requestHash(idempotencyService.computeSha256Fingerprint(payload))
                .status(IdempotencyOperationStatus.COMPLETED)
                .responseStatusCode(201)
                .responsePayload("{\"id\":501}")
                .resourceId("501")
                .createdAt(expiresAt.minusHours(24))
                .expiresAt(expiresAt)
                .build();
    }

    @Test
    @DisplayName("Payload conflict: same key with different payload throws IdempotencyConflictException (409)")
    void testPayloadConflictThrows409() {
        String key = "conflict-key-001";
        String opType = "COMPANY_REGISTRATION";
        String actor = "owner@example.com";

        Map<String, String> originalPayload = Map.of("amount", "100", "currency", "USD");
        Map<String, String> modifiedPayload = Map.of("amount", "200", "currency", "USD");

        String originalHash = idempotencyService.computeSha256Fingerprint(originalPayload);

        ApiIdempotencyRecord existingRecord = ApiIdempotencyRecord.builder()
                .id(2L)
                .idempotencyKey(key)
                .operationType(opType)
                .actorEmail(actor)
                .requestHash(originalHash)
                .status(IdempotencyOperationStatus.COMPLETED)
                .responseStatusCode(200)
                .build();

        when(idempotencyRecordRepository.findByIdempotencyKeyAndOperationTypeAndActorEmail(key, opType, actor))
                .thenReturn(Optional.of(existingRecord));

        IdempotencyConflictException exception = assertThrows(
                IdempotencyConflictException.class,
                () -> idempotencyService.startOrCheckOperation(key, opType, actor, modifiedPayload)
        );

        assertTrue(exception.getMessage().contains("already been used with a different request payload"));
    }

    @Test
    @DisplayName("Concurrent execution in-progress: throws IdempotencyInProgressException")
    void testInProgressOperationThrowsException() {
        String key = "concurrent-key-555";
        String opType = "BULK_REVIEW";
        String actor = "reviewer@example.com";
        Map<String, String> payload = Map.of("action", "APPROVE");
        String requestHash = idempotencyService.computeSha256Fingerprint(payload);

        ApiIdempotencyRecord pendingRecord = ApiIdempotencyRecord.builder()
                .id(3L)
                .idempotencyKey(key)
                .operationType(opType)
                .actorEmail(actor)
                .requestHash(requestHash)
                .status(IdempotencyOperationStatus.PENDING)
                .createdAt(LocalDateTime.now().minusSeconds(10))
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build();

        when(idempotencyRecordRepository.findByIdempotencyKeyAndOperationTypeAndActorEmail(key, opType, actor))
                .thenReturn(Optional.of(pendingRecord));

        assertThrows(
                IdempotencyInProgressException.class,
                () -> idempotencyService.startOrCheckOperation(key, opType, actor, payload)
        );
    }

    @Test
    @DisplayName("Complete operation: updates record to COMPLETED with cached response")
    void testCompleteOperation() {
        String key = "key-complete-111";
        String opType = "RESOLVE_DUPLICATE";
        String actor = "superadmin@example.com";

        ApiIdempotencyRecord record = ApiIdempotencyRecord.builder()
                .id(4L)
                .idempotencyKey(key)
                .operationType(opType)
                .actorEmail(actor)
                .status(IdempotencyOperationStatus.PENDING)
                .build();

        when(idempotencyRecordRepository.findByIdempotencyKeyAndOperationTypeAndActorEmail(key, opType, actor))
                .thenReturn(Optional.of(record));

        idempotencyService.completeOperation(
                key, opType, actor,
                Map.of("success", true, "action", "DISMISSED"),
                200,
                "INV-1001"
        );

        ArgumentCaptor<ApiIdempotencyRecord> captor = ArgumentCaptor.forClass(ApiIdempotencyRecord.class);
        verify(idempotencyRecordRepository).save(captor.capture());

        ApiIdempotencyRecord saved = captor.getValue();
        assertEquals(IdempotencyOperationStatus.COMPLETED, saved.getStatus());
        assertEquals(200, saved.getResponseStatusCode());
        assertEquals("INV-1001", saved.getResourceId());
        assertTrue(saved.getResponsePayload().contains("DISMISSED"));
    }

    @Test
    @DisplayName("Fail operation: marks record as FAILED with error message to allow retry")
    void testFailOperation() {
        String key = "key-fail-222";
        String opType = "RESUBMIT";
        String actor = "applicant@example.com";

        ApiIdempotencyRecord record = ApiIdempotencyRecord.builder()
                .id(5L)
                .idempotencyKey(key)
                .operationType(opType)
                .actorEmail(actor)
                .status(IdempotencyOperationStatus.PENDING)
                .build();

        when(idempotencyRecordRepository.findByIdempotencyKeyAndOperationTypeAndActorEmail(key, opType, actor))
                .thenReturn(Optional.of(record));

        idempotencyService.failOperation(key, opType, actor, "Database connection timeout");

        verify(idempotencyRecordRepository).save(argThat(r ->
                r.getStatus() == IdempotencyOperationStatus.FAILED &&
                "Database connection timeout".equals(r.getErrorMessage())
        ));
    }
}
