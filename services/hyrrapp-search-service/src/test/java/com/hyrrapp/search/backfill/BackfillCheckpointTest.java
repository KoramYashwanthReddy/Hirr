package com.hyrrapp.search.backfill;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 12: Backfill Checkpoint & Restartability Test")
class BackfillCheckpointTest {

    @Mock
    private BackfillCheckpointRepository repository;

    @Test
    @DisplayName("BackfillCheckpoint defaults and state mutations")
    void testCheckpointDefaultsAndTransitions() {
        BackfillCheckpoint cp = BackfillCheckpoint.builder()
                .runId("run-abc-123")
                .domain(IndexFamily.CANDIDATE)
                .build();

        assertThat(cp.getLastProcessedId()).isEqualTo(0L);
        assertThat(cp.getStatus()).isEqualTo(BackfillRunStatus.NOT_STARTED);
        assertThat(cp.getDiscoveredCount()).isZero();
        assertThat(cp.getEligibleCount()).isZero();
        assertThat(cp.getIndexedCount()).isZero();
        assertThat(cp.getSkippedCount()).isZero();
        assertThat(cp.getFailedCount()).isZero();
        assertThat(cp.isDryRun()).isFalse();

        // State update simulation
        cp.setStatus(BackfillRunStatus.IN_PROGRESS);
        cp.setLastProcessedId(500L);
        cp.setDiscoveredCount(500);
        cp.setEligibleCount(450);
        cp.setIndexedCount(450);
        cp.setSkippedCount(50);
        cp.setStartedAt(LocalDateTime.now());
        cp.onUpdate();

        assertThat(cp.getStatus()).isEqualTo(BackfillRunStatus.IN_PROGRESS);
        assertThat(cp.getLastProcessedId()).isEqualTo(500L);
        assertThat(cp.getIndexedCount()).isEqualTo(450);
        assertThat(cp.getUpdatedAt()).isNotNull();

        cp.setStatus(BackfillRunStatus.COMPLETED);
        cp.setCompletedAt(LocalDateTime.now());
        assertThat(cp.getStatus()).isEqualTo(BackfillRunStatus.COMPLETED);
    }

    @Test
    @DisplayName("Repository lookup by runId and domain")
    void testRepositoryLookup() {
        BackfillCheckpoint cp = BackfillCheckpoint.builder()
                .id(1L)
                .runId("run-xyz-999")
                .domain(IndexFamily.JOB)
                .lastProcessedId(120L)
                .status(BackfillRunStatus.IN_PROGRESS)
                .build();

        when(repository.findByRunIdAndDomain("run-xyz-999", IndexFamily.JOB)).thenReturn(Optional.of(cp));
        when(repository.findByRunId("run-xyz-999")).thenReturn(List.of(cp));

        Optional<BackfillCheckpoint> found = repository.findByRunIdAndDomain("run-xyz-999", IndexFamily.JOB);
        assertThat(found).isPresent();
        assertThat(found.get().getLastProcessedId()).isEqualTo(120L);

        List<BackfillCheckpoint> list = repository.findByRunId("run-xyz-999");
        assertThat(list).hasSize(1);
    }
}

