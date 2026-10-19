package com.hyrrapp.modules.recommendation.experiment.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.ranking.RankingContext;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.experiment.dto.*;
import com.hyrrapp.modules.recommendation.experiment.entity.ExperimentAuditLog;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentStatus;
import com.hyrrapp.modules.recommendation.experiment.model.ExperimentalUnitType;

import java.util.List;

/**
 * Service contract for Module 25: Recommendation Experiments, A/B Testing & Ranking Optimization.
 */
public interface RecommendationExperimentService {

    /**
     * Creates a new recommendation experiment in DRAFT status with initial variants.
     */
    ExperimentDto createExperiment(UserPrincipal principal, ExperimentCreateRequest request);

    /**
     * Retrieves experiment details by ID with tenant security validation.
     */
    ExperimentDto getExperiment(UserPrincipal principal, Long id);

    /**
     * Retrieves experiment details by unique experiment key.
     */
    ExperimentDto getExperimentByKey(UserPrincipal principal, String experimentKey);

    /**
     * Lists experiments with optional filtering and pagination.
     */
    PageResponse<ExperimentDto> listExperiments(
            UserPrincipal principal,
            ExperimentStatus status,
            RecommendationCategory category,
            Long companyId,
            int page,
            int size
    );

    /**
     * Updates an experiment while in DRAFT status.
     */
    ExperimentDto updateExperiment(UserPrincipal principal, Long id, ExperimentUpdateRequest request);

    /**
     * Performs a validated lifecycle state transition (e.g. PREPARE, ACTIVATE, PAUSE, RESUME, COMPLETE, CANCEL, ARCHIVE).
     */
    ExperimentDto transitionLifecycle(UserPrincipal principal, Long id, ExperimentTransitionRequest request);

    /**
     * Performs an emergency rollback of a running experiment back to baseline control configuration.
     */
    ExperimentDto rollbackExperiment(UserPrincipal principal, Long id, ExperimentRollbackRequest request);

    /**
     * Resolves a deterministic, stable variant assignment for the given experimental unit.
     */
    ExperimentAssignmentDto resolveAssignment(Long experimentId, ExperimentalUnitType unitType, String unitId);

    /**
     * Enriches a ranking context with active experimental overrides if an eligible running experiment exists.
     */
    RankingContext enrichRankingContextWithExperiment(RankingContext context, RecommendationCategory category, Long companyId, Long userId);

    /**
     * Records a concrete exposure event (distinguishing assignment from visibility).
     */
    void recordExposure(ExperimentExposureRequest request);

    /**
     * Records batch exposure events.
     */
    void recordBatchExposures(List<ExperimentExposureRequest> requests);

    /**
     * Conducts rigorous statistical evaluation (two-proportion z-tests, relative lift, confidence intervals, guardrails).
     */
    ExperimentEvaluationDto evaluateExperiment(UserPrincipal principal, Long id);

    /**
     * Retrieves chronological audit history for an experiment.
     */
    List<ExperimentAuditLog> getAuditLogs(UserPrincipal principal, Long id);
}
