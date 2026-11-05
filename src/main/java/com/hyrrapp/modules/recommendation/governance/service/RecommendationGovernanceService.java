package com.hyrrapp.modules.recommendation.governance.service;

import com.hyrrapp.modules.recommendation.governance.dto.*;
import com.hyrrapp.modules.recommendation.governance.enums.FindingReviewStatus;
import com.hyrrapp.modules.recommendation.governance.enums.FindingSeverity;
import com.hyrrapp.modules.recommendation.governance.enums.OperationalGroupDimension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service contract for Recommendation Governance, Quality Measurement & Operational Fairness (Module 32).
 */
public interface RecommendationGovernanceService {

    /**
     * Calculates transparent deterministic quality metrics over a time window.
     */
    RecommendationQualityMetricsDto calculateCurrentQualityMetrics(
            LocalDateTime windowStart,
            LocalDateTime windowEnd,
            Long companyId
    );

    /**
     * Executes and persists a reproducible evaluation run, auto-generating findings on threshold anomalies.
     */
    EvaluationRunDto executeEvaluationRun(TriggerEvaluationRequest request, String triggeredBy);

    /**
     * Retrieves paginated evaluation runs.
     */
    Page<EvaluationRunDto> getEvaluationRuns(Long companyId, Pageable pageable);

    /**
     * Retrieves a single evaluation run by ID.
     */
    EvaluationRunDto getEvaluationRun(String evaluationId);

    /**
     * Retrieves paginated governance findings with optional status and severity filtering.
     */
    Page<GovernanceFindingDto> getFindings(
            FindingReviewStatus status,
            FindingSeverity severity,
            Long companyId,
            Pageable pageable
    );

    /**
     * Retrieves a single finding by ID.
     */
    GovernanceFindingDto getFinding(String findingId);

    /**
     * Updates the review status, remediation plan, and reviewer notes for a finding.
     */
    GovernanceFindingDto reviewFinding(String findingId, ReviewFindingRequest request, String reviewer);

    /**
     * Executes non-sensitive operational disparity assessments across operational segments.
     */
    List<FairnessAssessmentDto> executeOperationalFairnessAssessment(
            RunFairnessAssessmentRequest request,
            String triggeredBy
    );

    /**
     * Retrieves paginated fairness assessments.
     */
    Page<FairnessAssessmentDto> getFairnessAssessments(
            OperationalGroupDimension dimension,
            Long companyId,
            Pageable pageable
    );

    /**
     * Retrieves the governance audit log trail.
     */
    Page<GovernanceAuditEntryDto> getAuditHistory(Long tenantId, Pageable pageable);

    /**
     * Inspects explanation completeness and evidence traceability for a candidate and job match.
     */
    ExplanationInspectionDto inspectExplanation(Long candidateId, Long jobId);
}

