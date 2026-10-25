package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.ApiIdempotencyRecord;
import com.hyrrapp.modules.company.entity.IdempotencyOperationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ApiIdempotencyRecordCleanupRepositoryTest {

    @Autowired
    private ApiIdempotencyRecordRepository repository;

    @Test
    void cleanupRemovesExpiredRecordsInEveryLifecycleStateAndRetainsUnexpiredRecords() {
        LocalDateTime cutoff = LocalDateTime.of(2026, 10, 22, 12, 0);
        ApiIdempotencyRecord expiredPending = saveRecord("expired-pending", IdempotencyOperationStatus.PENDING, cutoff.minusSeconds(1));
        ApiIdempotencyRecord expiredFailed = saveRecord("expired-failed", IdempotencyOperationStatus.FAILED, cutoff);
        ApiIdempotencyRecord expiredCompleted = saveRecord("expired-completed", IdempotencyOperationStatus.COMPLETED, cutoff.minusSeconds(1));
        ApiIdempotencyRecord unexpired = saveRecord("unexpired-pending", IdempotencyOperationStatus.PENDING, cutoff.plusSeconds(1));

        repository.deleteByExpiresAtLessThanEqual(cutoff);
        repository.flush();

        assertThat(repository.findById(expiredPending.getId())).isEmpty();
        assertThat(repository.findById(expiredFailed.getId())).isEmpty();
        assertThat(repository.findById(expiredCompleted.getId())).isEmpty();
        assertThat(repository.findById(unexpired.getId())).isPresent();
    }

    private ApiIdempotencyRecord saveRecord(String key, IdempotencyOperationStatus status, LocalDateTime expiresAt) {
        return repository.saveAndFlush(ApiIdempotencyRecord.builder()
                .idempotencyKey(key)
                .actorEmail("candidate@example.com")
                .operationType("JOB_APPLICATION_SUBMISSION")
                .requestHash("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef")
                .status(status)
                .createdAt(expiresAt.minusHours(24))
                .expiresAt(expiresAt)
                .build());
    }
}
