package com.hyrrapp.search.backfill;

import com.hyrrapp.search.document.SearchDocumentEnvelope;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.document.SearchVisibility;
import com.hyrrapp.search.index.multitenant.IndexFamily;
import com.hyrrapp.search.model.JobSearchProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 12: Search Backfill Orchestrator Integration & Unit Tests")
class SearchBackfillOrchestratorTest {

    @Mock
    private HistoricalDataExtractor<JobSearchProjection> jobExtractor;
    @Mock
    private HistoricalDataExtractor<Object> candidateExtractor;
    @Mock
    private HistoricalDataExtractor<Object> companyExtractor;
    @Mock
    private HistoricalDataExtractor<Object> docExtractor;

    @Mock
    private HistoricalBatchIndexer batchIndexer;
    @Mock
    private BackfillCheckpointRepository checkpointRepository;

    private SearchBackfillOrchestrator orchestrator;

    @BeforeEach
    void setUp() {
        lenient().when(jobExtractor.getSupportedFamily()).thenReturn(IndexFamily.JOB);
        lenient().when(candidateExtractor.getSupportedFamily()).thenReturn(IndexFamily.CANDIDATE);
        lenient().when(companyExtractor.getSupportedFamily()).thenReturn(IndexFamily.COMPANY);
        lenient().when(docExtractor.getSupportedFamily()).thenReturn(IndexFamily.DOCUMENT);

        List<HistoricalDataExtractor<?>> extractors = List.of(
                jobExtractor,
                candidateExtractor,
                companyExtractor,
                docExtractor
        );

        orchestrator = new SearchBackfillOrchestrator(extractors, batchIndexer, checkpointRepository);
    }

    private JobSearchProjection createJob(Long id, String title, String status) {
        return JobSearchProjection.builder()
                .id(id)
                .title(title)
                .status(status)
                .build();
    }

    private SearchDocumentEnvelope createJobEnvelope(Long id, String title) {
        return SearchDocumentEnvelope.builder()
                .id("job:" + id)
                .entityType(SearchEntityType.JOB)
                .sourceId(id)
                .title(title)
                .visibility(SearchVisibility.PUBLIC)
                .build();
    }

    @Test
    @DisplayName("Single domain backfill: executes keyset batches, indexes documents, updates checkpoints")
    void testSingleDomainBackfillSuccess() {
        JobSearchProjection j1 = createJob(101L, "Backend Dev", "ACTIVE");
        JobSearchProjection j2 = createJob(102L, "Frontend Dev", "ACTIVE");
        JobSearchProjection j3 = createJob(103L, "Deleted Dev", "DELETED");

        when(jobExtractor.extractBatch(eq(0L), eq(2))).thenReturn(List.of(j1, j2));
        when(jobExtractor.extractBatch(eq(102L), eq(2))).thenReturn(List.of(j3));

        when(jobExtractor.extractId(j1)).thenReturn(101L);
        when(jobExtractor.extractId(j2)).thenReturn(102L);
        when(jobExtractor.extractId(j3)).thenReturn(103L);

        when(jobExtractor.isEligible(j1)).thenReturn(true);
        when(jobExtractor.isEligible(j2)).thenReturn(true);
        when(jobExtractor.isEligible(j3)).thenReturn(false);

        SearchDocumentEnvelope e1 = createJobEnvelope(101L, "Backend Dev");
        SearchDocumentEnvelope e2 = createJobEnvelope(102L, "Frontend Dev");

        when(jobExtractor.mapToDocument(j1)).thenReturn(e1);
        when(jobExtractor.mapToDocument(j2)).thenReturn(e2);

        when(batchIndexer.indexBatch(eq(IndexFamily.JOB), eq(List.of(e1, e2)), eq(false)))
                .thenReturn(BatchIndexResult.builder().requestedCount(2).indexedCount(2).failedCount(0).build());

        BackfillBatchRequest request = BackfillBatchRequest.builder()
                .domain(IndexFamily.JOB)
                .batchSize(2)
                .dryRun(false)
                .build();

        BackfillExecutionReport report = orchestrator.runBackfill(request);

        assertThat(report.getStatus()).isEqualTo(BackfillRunStatus.COMPLETED);
        assertThat(report.getTotalDiscovered()).isEqualTo(3);
        assertThat(report.getTotalEligible()).isEqualTo(2);
        assertThat(report.getTotalIndexed()).isEqualTo(2);
        assertThat(report.getTotalSkipped()).isEqualTo(1);
        assertThat(report.getTotalFailed()).isZero();

        DomainBackfillReport domainReport = report.getDomainReports().get(IndexFamily.JOB);
        assertThat(domainReport).isNotNull();
        assertThat(domainReport.getLastProcessedId()).isEqualTo(103L);

        verify(checkpointRepository, atLeastOnce()).save(any(BackfillCheckpoint.class));
    }

    @Test
    @DisplayName("Dry-run evaluates extraction and mapping without saving checkpoints or remote indexing")
    void testDryRunNoCheckpointSave() {
        JobSearchProjection j1 = createJob(101L, "Backend Dev", "ACTIVE");

        when(jobExtractor.extractBatch(eq(0L), anyInt())).thenReturn(List.of(j1));
        when(jobExtractor.extractId(j1)).thenReturn(101L);
        when(jobExtractor.isEligible(j1)).thenReturn(true);

        SearchDocumentEnvelope e1 = createJobEnvelope(101L, "Backend Dev");
        when(jobExtractor.mapToDocument(j1)).thenReturn(e1);

        when(batchIndexer.indexBatch(eq(IndexFamily.JOB), eq(List.of(e1)), eq(true)))
                .thenReturn(BatchIndexResult.builder().requestedCount(1).indexedCount(1).failedCount(0).build());

        BackfillBatchRequest request = BackfillBatchRequest.builder()
                .domain(IndexFamily.JOB)
                .dryRun(true)
                .build();

        BackfillExecutionReport report = orchestrator.dryRun(request);

        assertThat(report.isDryRun()).isTrue();
        assertThat(report.getStatus()).isEqualTo(BackfillRunStatus.COMPLETED);
        assertThat(report.getTotalDiscovered()).isEqualTo(1);
        assertThat(report.getTotalIndexed()).isEqualTo(1);

        // In dry run, checkpoints must NOT be saved
        verify(checkpointRepository, never()).save(any(BackfillCheckpoint.class));
    }

    @Test
    @DisplayName("Partial failure records error details and reports COMPLETED_WITH_ERRORS")
    void testPartialFailureHandling() {
        JobSearchProjection j1 = createJob(201L, "Backend Dev", "ACTIVE");

        when(jobExtractor.extractBatch(eq(0L), anyInt())).thenReturn(List.of(j1));
        when(jobExtractor.extractId(j1)).thenReturn(201L);
        when(jobExtractor.isEligible(j1)).thenReturn(true);

        SearchDocumentEnvelope e1 = createJobEnvelope(201L, "Backend Dev");
        when(jobExtractor.mapToDocument(j1)).thenReturn(e1);

        when(batchIndexer.indexBatch(eq(IndexFamily.JOB), eq(List.of(e1)), eq(false)))
                .thenReturn(BatchIndexResult.builder()
                        .requestedCount(1)
                        .indexedCount(0)
                        .failedCount(1)
                        .errorMessages(List.of("Doc ID job:201 failed: mapping violation"))
                        .build());

        BackfillBatchRequest request = BackfillBatchRequest.builder()
                .domain(IndexFamily.JOB)
                .build();

        BackfillExecutionReport report = orchestrator.runBackfill(request);

        assertThat(report.getStatus()).isEqualTo(BackfillRunStatus.COMPLETED_WITH_ERRORS);
        assertThat(report.getTotalFailed()).isEqualTo(1);
        assertThat(report.getDomainReports().get(IndexFamily.JOB).getErrorDetails()).hasSize(1);
        assertThat(report.getDomainReports().get(IndexFamily.JOB).getErrorDetails().get(0))
                .contains("mapping violation");
    }

    @Test
    @DisplayName("Resume backfill picks up from checkpoint lastProcessedId")
    void testResumeBackfill() {
        String runId = "resume-test-run-123";
        BackfillCheckpoint existingCheckpoint = BackfillCheckpoint.builder()
                .runId(runId)
                .domain(IndexFamily.JOB)
                .lastProcessedId(500L)
                .status(BackfillRunStatus.IN_PROGRESS)
                .discoveredCount(500)
                .eligibleCount(500)
                .indexedCount(500)
                .build();

        when(checkpointRepository.findByRunId(runId)).thenReturn(List.of(existingCheckpoint));
        when(checkpointRepository.findByRunIdAndDomain(runId, IndexFamily.JOB)).thenReturn(Optional.of(existingCheckpoint));

        JobSearchProjection j1 = createJob(501L, "Next Gen Dev", "ACTIVE");
        when(jobExtractor.extractBatch(eq(500L), anyInt())).thenReturn(List.of(j1));
        when(jobExtractor.extractId(j1)).thenReturn(501L);
        when(jobExtractor.isEligible(j1)).thenReturn(true);

        SearchDocumentEnvelope e1 = createJobEnvelope(501L, "Next Gen Dev");
        when(jobExtractor.mapToDocument(j1)).thenReturn(e1);

        when(batchIndexer.indexBatch(eq(IndexFamily.JOB), eq(List.of(e1)), eq(false)))
                .thenReturn(BatchIndexResult.builder().requestedCount(1).indexedCount(1).failedCount(0).build());

        BackfillExecutionReport report = orchestrator.resumeBackfill(runId);

        assertThat(report.getStatus()).isEqualTo(BackfillRunStatus.COMPLETED);
        assertThat(report.getTotalDiscovered()).isEqualTo(501);
        assertThat(report.getTotalIndexed()).isEqualTo(501);
        assertThat(existingCheckpoint.getLastProcessedId()).isEqualTo(501L);
    }
}

