package com.hyrrapp.modules.search.ranking.experiment.service;

import com.hyrrapp.modules.search.ranking.experiment.dto.SearchRankingExperimentDtos.*;

import java.util.List;

/**
 * Service Contract for HUSP Module 85: Search Ranking Experiments and Configuration Rollback Management.
 */
public interface SearchRankingExperimentService {

    RankingExperimentOverviewDto getOverview();

    List<RankingConfigurationDto> getAllConfigurations();

    RankingConfigurationDto getConfigurationByVersion(String version);

    RankingConfigurationDto getActiveConfiguration();

    RankingConfigurationValidationDto validateConfiguration(RankingConfigurationDto config);

    ConfigurationComparisonDto compareConfigurations(String baseVersion, String targetVersion);

    RankingConfigurationDto createConfiguration(RankingConfigurationDto config, String operator);

    RankingConfigurationDto activateConfiguration(String version, String operator, String notes);

    List<RankingExperimentDto> getAllExperiments();

    RankingExperimentDto getExperimentById(String experimentId);

    RankingExperimentDto createExperiment(RankingExperimentDto experiment, String operator);

    RankingExperimentDto updateExperimentStatus(String experimentId, ExperimentStatus status, String operator, String notes);

    ExperimentEvaluationResultDto evaluateExperiment(String experimentId, String datasetVersion, String operator);

    RankingConfigurationDto promoteExperiment(String experimentId, String operator, String notes);

    ExperimentAssignmentResultDto assignExperiment(String experimentId, Long actorId, Long tenantId);

    RollbackRecordDto executeRollback(RollbackRequestDto request, String operator);

    List<RollbackRecordDto> getRollbackHistory();

    List<RankingAuditRecordDto> getAuditTrail();
}

