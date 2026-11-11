package com.hyrrapp.modules.anomaly.service;

import com.hyrrapp.modules.anomaly.dto.*;
import com.hyrrapp.modules.anomaly.model.AnomalyCategory;
import com.hyrrapp.modules.anomaly.model.AnomalySeverity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Authoritative service interface for Module 24: Device, Network & Behavioral Anomaly Detection.
 * Evaluates privacy-minimized technical context signals, configurable anomaly rules,
 * durable explainable findings, and retention lifecycle.
 */
public interface ReferralAnomalyDetectionService {

    /**
     * Evaluates technical context and behavioral anomalies for a referral event.
     */
    AnomalyEvaluationResponse evaluateAnomaly(AnomalyEvaluationRequest request);

    /**
     * Retrieves paginated anomaly rules.
     */
    Page<ReferralAnomalyRuleDto> getRules(AnomalyCategory category, Boolean enabled, Pageable pageable);

    /**
     * Retrieves a single anomaly rule by ID.
     */
    ReferralAnomalyRuleDto getRuleById(Long id);

    /**
     * Creates a new anomaly rule.
     */
    ReferralAnomalyRuleDto createRule(CreateAnomalyRuleRequest request);

    /**
     * Updates an existing anomaly rule.
     */
    ReferralAnomalyRuleDto updateRule(Long id, UpdateAnomalyRuleRequest request);

    /**
     * Toggles the enabled status of an anomaly rule.
     */
    ReferralAnomalyRuleDto toggleRuleStatus(Long id, boolean enabled);

    /**
     * Retrieves paginated anomaly findings with role and tenant filtering.
     */
    Page<ReferralAnomalyFindingDto> getFindings(
            Long companyId,
            AnomalyCategory category,
            AnomalySeverity severity,
            String subjectId,
            Pageable pageable
    );

    /**
     * Retrieves a single finding by ID.
     */
    ReferralAnomalyFindingDto getFindingById(Long id);

    /**
     * Marks a finding as reviewed by an administrator.
     */
    void markFindingReviewed(Long id);

    /**
     * Retrieves paginated context observations.
     */
    Page<ReferralContextObservationDto> getObservations(Long companyId, String subjectId, Pageable pageable);

    /**
     * Aggregates anomaly telemetry and metrics.
     */
    ReferralAnomalyMetricsDto getMetrics(Long companyId);

    /**
     * Purges expired observations according to the data retention policy.
     */
    int purgeExpiredObservations();
}

