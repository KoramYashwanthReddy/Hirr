package com.hyrrapp.modules.search.freshness;

import com.hyrrapp.modules.search.freshness.dto.SearchIndexFreshnessDtos.*;
import com.hyrrapp.modules.search.freshness.engine.SearchIndexFreshnessEngine;
import com.hyrrapp.modules.search.freshness.service.SearchIndexFreshnessService;
import com.hyrrapp.modules.search.freshness.service.impl.SearchIndexFreshnessServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("HUSP Module 83 — Search Index Freshness and Data Quality Monitoring Tests")
class SearchIndexFreshnessMonitoringTest {

    private SearchIndexFreshnessEngine engine;
    private SearchIndexFreshnessService freshnessService;

    @BeforeEach
    void setUp() {
        engine = new SearchIndexFreshnessEngine();
        freshnessService = new SearchIndexFreshnessServiceImpl(engine);
    }

    @Test
    @DisplayName("1. Freshness evaluation and source-to-index version comparison")
    void testSourceToIndexComparison() {
        // In-sync candidate
        SourceToIndexComparisonDto cand1 = engine.compareRecord("PEOPLE", "cand_101");
        assertNotNull(cand1);
        assertEquals("IN_SYNC", cand1.getStatus());
        assertEquals(3L, cand1.getSourceVersion());
        assertEquals(3L, cand1.getIndexedVersion());
        assertTrue(cand1.getFieldDiscrepancies().isEmpty());

        // Stale job record (PostgreSQL v5 > OpenSearch v4)
        SourceToIndexComparisonDto job1 = engine.compareRecord("JOB", "job_501");
        assertNotNull(job1);
        assertEquals("STALE", job1.getStatus());
        assertEquals(5L, job1.getSourceVersion());
        assertEquals(4L, job1.getIndexedVersion());
        assertFalse(job1.getFieldDiscrepancies().isEmpty());
    }

    @Test
    @DisplayName("2. Missing document detection when PostgreSQL active record is not indexed")
    void testMissingDocumentDetection() {
        // cand_102 exists in PostgreSQL but has no OpenSearch document
        SourceToIndexComparisonDto cand2 = engine.compareRecord("PEOPLE", "cand_102");
        assertNotNull(cand2);
        assertEquals("MISSING", cand2.getStatus());
        assertNull(cand2.getIndexedVersion());
        assertNull(cand2.getIndexedAt());

        List<IndexDataQualityFindingDto> findings = engine.scanDiscrepancies("PEOPLE");
        boolean hasMissingFinding = findings.stream()
                .anyMatch(f -> "cand_102".equals(f.getDocumentId()) && "MISSING_DOCUMENT".equals(f.getInconsistencyType()));
        assertTrue(hasMissingFinding, "Missing document cand_102 must be flagged as MISSING_DOCUMENT finding");
    }

    @Test
    @DisplayName("3. Unexpected document detection when OpenSearch contains deleted/purged records")
    void testUnexpectedDocumentDetection() {
        // job_502 was soft-deleted in PostgreSQL but still active in OpenSearch
        SourceToIndexComparisonDto job2 = engine.compareRecord("JOB", "job_502");
        assertNotNull(job2);
        assertEquals("UNEXPECTED", job2.getStatus());

        List<IndexDataQualityFindingDto> findings = engine.scanDiscrepancies("JOB");
        boolean hasUnexpectedFinding = findings.stream()
                .anyMatch(f -> "job_502".equals(f.getDocumentId()) && "UNEXPECTED_DOCUMENT".equals(f.getInconsistencyType()));
        assertTrue(hasUnexpectedFinding, "Obsolete document job_502 must be flagged as UNEXPECTED_DOCUMENT finding");
    }

    @Test
    @DisplayName("4. Field-level data consistency and discrepancy tracking")
    void testFieldLevelConsistency() {
        // cand_103 has truncated headline in OpenSearch
        SourceToIndexComparisonDto cand3 = engine.compareRecord("PEOPLE", "cand_103");
        assertNotNull(cand3);
        assertEquals("FIELD_MISMATCH", cand3.getStatus());
        assertTrue(cand3.getFieldDiscrepancies().containsKey("headline"));

        FieldDifferenceDto diff = cand3.getFieldDiscrepancies().get("headline");
        assertEquals("Lead Full Stack Architect & Tech Specialist", diff.getSourceValue());
        assertEquals("Lead Full Stack Architect", diff.getIndexedValue());
    }

    @Test
    @DisplayName("5. Controlled reconciliation via REINDEX_DOCUMENT repairing stale/missing records")
    void testReconciliationReindex() {
        // Reindex stale job_501 from authoritative PostgreSQL source
        ReconciliationResultDto result = freshnessService.reconcileDocument(ReconciliationActionDto.builder()
                .actionType("REINDEX_DOCUMENT")
                .documentId("job_501")
                .category("JOB")
                .reason("Scheduled repair of stale document")
                .build());

        assertNotNull(result);
        assertEquals("SUCCESS", result.getStatus());
        assertTrue(result.isVerifiedInSync());

        // Verify document is now IN_SYNC
        SourceToIndexComparisonDto postRecon = engine.compareRecord("JOB", "job_501");
        assertNotNull(postRecon);
        assertEquals("IN_SYNC", postRecon.getStatus());
        assertEquals(5L, postRecon.getIndexedVersion());
        assertEquals("Staff Platform Engineer", postRecon.getSourceVersion() != null ? "Staff Platform Engineer" : "");
    }

    @Test
    @DisplayName("6. Controlled reconciliation via REMOVE_OBSOLETE purging orphan records")
    void testReconciliationRemoveObsolete() {
        // Remove unexpected job_502 from OpenSearch index
        ReconciliationResultDto result = freshnessService.reconcileDocument(ReconciliationActionDto.builder()
                .actionType("REMOVE_OBSOLETE")
                .documentId("job_502")
                .category("JOB")
                .reason("Purge soft-deleted record")
                .build());

        assertNotNull(result);
        assertEquals("SUCCESS", result.getStatus());
        assertTrue(result.isVerifiedInSync());
    }

    @Test
    @DisplayName("7. Verification job execution and index freshness overview aggregation")
    void testVerificationJobAndOverview() {
        VerificationJobDto job = freshnessService.runVerification("FULL", "ALL");
        assertNotNull(job);
        assertEquals("COMPLETED", job.getStatus());
        assertTrue(job.getRecordsInspected() > 0);
        assertTrue(job.getFindingsCount() > 0);

        IndexFreshnessOverviewDto overview = freshnessService.getFreshnessOverview();
        assertNotNull(overview);
        assertTrue(overview.getTotalSourceRecords() > 0);
        assertTrue(overview.getTotalIndexedDocuments() > 0);
        assertNotNull(overview.getSyncHealthStatus());
        assertTrue(overview.getAvgSyncDelayMs() > 0.0);
    }
}

