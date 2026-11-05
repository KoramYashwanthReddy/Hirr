package com.hyrrapp.modules.search.freshness.service;

import com.hyrrapp.modules.search.freshness.dto.SearchIndexFreshnessDtos.*;

import java.util.List;

/**
 * Service interface for HUSP Module 83: Search Index Freshness and Data Quality Monitoring.
 */
public interface SearchIndexFreshnessService {

    /**
     * Retrieves high-level search index freshness and synchronization health overview.
     */
    IndexFreshnessOverviewDto getFreshnessOverview();

    /**
     * Inspects and compares an individual document's authoritative PostgreSQL record vs OpenSearch index.
     */
    SourceToIndexComparisonDto compareDocument(String category, String documentId);

    /**
     * Triggers an incremental, full, or targeted verification job across search indexes.
     */
    VerificationJobDto runVerification(String verificationType, String category);

    /**
     * Retrieves active and historical data quality findings (stale, missing, unexpected, duplicate, field mismatches).
     */
    List<IndexDataQualityFindingDto> getQualityFindings(String status, String category);

    /**
     * Retrieves recent indexing synchronization failures and timeout logs.
     */
    List<IndexSyncFailureDto> getSyncFailures(String status);

    /**
     * Executes controlled reconciliation for a specific finding.
     */
    ReconciliationResultDto reconcileFinding(String findingId, String actionType);

    /**
     * Executes controlled reconciliation action for a specific document.
     */
    ReconciliationResultDto reconcileDocument(ReconciliationActionDto action);

    /**
     * Retrieves audit history of past verification jobs.
     */
    List<VerificationJobDto> getVerificationHistory(int limit);
}

