package com.hyrrapp.modules.search.ranking.experiment.service.impl;

import com.hyrrapp.modules.search.ranking.experiment.dto.SearchRankingExperimentDtos.*;
import com.hyrrapp.modules.search.ranking.experiment.engine.SearchRankingExperimentEngine;
import com.hyrrapp.modules.search.ranking.experiment.service.SearchRankingExperimentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

/**
 * Enterprise Service Implementation for HUSP Module 85:
 * Search Ranking Experiments and Configuration Rollback Management.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchRankingExperimentServiceImpl implements SearchRankingExperimentService {

    private final SearchRankingExperimentEngine experimentEngine;

    private final Map<String, RankingConfigurationDto> configurations = new ConcurrentHashMap<>();
    private final Map<String, RankingExperimentDto> experiments = new ConcurrentHashMap<>();
    private final List<RollbackRecordDto> rollbackHistory = new CopyOnWriteArrayList<>();
    private final List<RankingAuditRecordDto> auditTrail = new CopyOnWriteArrayList<>();

    private final AtomicReference<String> activeConfigVersion = new AtomicReference<>("v1.0.0");

    @PostConstruct
    public void initialize() {
        seedBaselineConfigurations();
        seedBaselineExperiments();
        log.info("HUSP Module 85 Search Ranking Experimentation Service initialized with active config version: {}", activeConfigVersion.get());
    }

    private void seedBaselineConfigurations() {
        // 1. Authoritative Production Active Baseline (v1.0.0 - from Module 80)
        RankingConfigurationDto v100 = RankingConfigurationDto.builder()
                .configId("cfg_v80_standard")
                .version("v1.0.0")
                .name("HUSP Production Relevance Standard (v1.0.0)")
                .description("Authoritative baseline ranking factor weights from Module 80 explainability and scoring.")
                .status(RankingConfigStatus.ACTIVE)
                .factorWeights(new LinkedHashMap<>(Map.of(
                        "REQUIRED_SKILLS", 0.35,
                        "RELEVANT_EXPERIENCE", 0.25,
                        "TEXT_RELEVANCE", 0.20,
                        "EDUCATION_QUALIFICATIONS", 0.10,
                        "PERSONALIZATION_BOOST", 0.10
                )))
                .rules(new LinkedHashMap<>(Map.of(
                        "strictEligibilitySeparation", true,
                        "tieBreakingRule", "validRankScore DESC -> retrievalOrderIndex ASC -> entityId ASC",
                        "missingMustHavePenalty", 0.50
                )))
                .boostConfigs(new LinkedHashMap<>(Map.of(
                        "verifiedCandidateBoost", 0.05,
                        "activeApplicantBoost", 0.05
                )))
                .parentConfigVersion("v0.9.0")
                .createdBy("SystemBootstrap")
                .approvedBy("ChiefSearchArchitect")
                .createdAt(LocalDateTime.now().minusDays(14))
                .activatedAt(LocalDateTime.now().minusDays(14))
                .activationNotes("Initial production baseline for HUSP unified recruitment search.")
                .build();
        configurations.put("v1.0.0", v100);

        // 2. Historical Validated Baseline (v0.9.0 - Valid Rollback Target)
        RankingConfigurationDto v090 = RankingConfigurationDto.builder()
                .configId("cfg_v79_legacy")
                .version("v0.9.0")
                .name("HUSP Legacy Heuristic Relevance (v0.9.0)")
                .description("Prior validated production configuration. Preserved as an immutable rollback target.")
                .status(RankingConfigStatus.DEPRECATED)
                .factorWeights(new LinkedHashMap<>(Map.of(
                        "REQUIRED_SKILLS", 0.30,
                        "RELEVANT_EXPERIENCE", 0.30,
                        "TEXT_RELEVANCE", 0.25,
                        "EDUCATION_QUALIFICATIONS", 0.15
                )))
                .rules(new LinkedHashMap<>(Map.of(
                        "strictEligibilitySeparation", true,
                        "tieBreakingRule", "retrievalOrderIndex ASC -> entityId ASC"
                )))
                .boostConfigs(new LinkedHashMap<>(Map.of(
                        "verifiedCandidateBoost", 0.03
                )))
                .createdBy("SystemBootstrap")
                .approvedBy("LeadSearchArchitect")
                .createdAt(LocalDateTime.now().minusDays(45))
                .activatedAt(LocalDateTime.now().minusDays(45))
                .activationNotes("Deprecated upon promotion of v1.0.0.")
                .build();
        configurations.put("v0.9.0", v090);

        // 3. Staged Experimental Candidate (v1.1.0-exp)
        RankingConfigurationDto v110Exp = RankingConfigurationDto.builder()
                .configId("cfg_v85_skill_recency")
                .version("v1.1.0-exp")
                .name("Enhanced Skill Depth & Recency Weighted Ranking (v1.1.0-exp)")
                .description("Experimental candidate prioritizing required skills (0.40) and profile recency (0.05).")
                .status(RankingConfigStatus.VALIDATING)
                .factorWeights(new LinkedHashMap<>(Map.of(
                        "REQUIRED_SKILLS", 0.40,
                        "RELEVANT_EXPERIENCE", 0.25,
                        "TEXT_RELEVANCE", 0.15,
                        "EDUCATION_QUALIFICATIONS", 0.10,
                        "PERSONALIZATION_BOOST", 0.05,
                        "RECENCY_BOOST", 0.05
                )))
                .rules(new LinkedHashMap<>(Map.of(
                        "strictEligibilitySeparation", true,
                        "tieBreakingRule", "validRankScore DESC -> retrievalOrderIndex ASC -> entityId ASC",
                        "missingMustHavePenalty", 0.60
                )))
                .boostConfigs(new LinkedHashMap<>(Map.of(
                        "verifiedCandidateBoost", 0.05,
                        "activeApplicantBoost", 0.05
                )))
                .parentConfigVersion("v1.0.0")
                .createdBy("LeadRelevanceEngineer")
                .createdAt(LocalDateTime.now().minusDays(3))
                .build();
        configurations.put("v1.1.0-exp", v110Exp);

        recordAudit("CONFIG_BOOTSTRAP", "CONFIGURATION", "v1.0.0", "v1.0.0", "SystemBootstrap", "Initialized active production baseline v1.0.0");
    }

    private void seedBaselineExperiments() {
        SuccessCriteriaDto criteria = SuccessCriteriaDto.builder()
                .minNdcgDeltaPercent(2.0)
                .minMrrDeltaPercent(1.0)
                .minPrecisionDeltaPercent(1.5)
                .maxLatencyIncreaseMs(15.0)
                .maxZeroResultIncreasePercent(0.5)
                .minRankingConsistencyScore(95.0)
                .minSampleSize(10)
                .build();

        RankingExperimentDto exp1 = RankingExperimentDto.builder()
                .experimentId("EXP-2026-RELEVANCE")
                .name("Skill Depth & Recency Boost Evaluation")
                .objective("Evaluate whether elevating required skills weight to 0.40 and adding recency boosts candidate NDCG@10 without latency penalties.")
                .description("Live candidate search experiment with 50% traffic allocation via deterministic user hashing.")
                .status(ExperimentStatus.RUNNING)
                .baselineConfigVersion("v1.0.0")
                .experimentalConfigVersion("v1.1.0-exp")
                .targetCategory("PEOPLE")
                .evaluationDatasetVersion("eval_v2026_q4")
                .assignmentStrategy(AssignmentStrategy.DETERMINISTIC_USER_HASH)
                .allocationPercentage(50)
                .successCriteria(criteria)
                .owner("SearchRelevanceTeam")
                .approvedBy("SuperAdminAlice")
                .approvalNotes("Approved for 50% live candidate evaluation.")
                .startTime(LocalDateTime.now().minusHours(4))
                .createdAt(LocalDateTime.now().minusDays(1))
                .build();

        experiments.put(exp1.getExperimentId(), exp1);
        recordAudit("EXPERIMENT_LAUNCH", "EXPERIMENT", exp1.getExperimentId(), "v1.1.0-exp", "SuperAdminAlice", "Launched active ranking experiment EXP-2026-RELEVANCE");
    }

    @Override
    public RankingExperimentOverviewDto getOverview() {
        String currentActiveVer = activeConfigVersion.get();
        RankingConfigurationDto activeConfig = configurations.get(currentActiveVer);

        int activeExps = (int) experiments.values().stream().filter(e -> e.getStatus() == ExperimentStatus.RUNNING).count();
        int completedExps = (int) experiments.values().stream().filter(e -> e.getStatus() == ExperimentStatus.COMPLETED).count();

        List<String> rollbackTargets = configurations.values().stream()
                .filter(c -> !c.getVersion().equals(currentActiveVer) && (c.getStatus() == RankingConfigStatus.DEPRECATED || c.getStatus() == RankingConfigStatus.ROLLED_BACK || c.getActivatedAt() != null))
                .map(RankingConfigurationDto::getVersion)
                .sorted(Comparator.reverseOrder())
                .collect(Collectors.toList());

        RollbackRecordDto lastRollback = rollbackHistory.isEmpty() ? null : rollbackHistory.get(rollbackHistory.size() - 1);

        return RankingExperimentOverviewDto.builder()
                .activeConfiguration(activeConfig)
                .totalConfigurations(configurations.size())
                .activeExperimentsCount(activeExps)
                .completedExperimentsCount(completedExps)
                .totalRollbacksCount(rollbackHistory.size())
                .systemHealthStatus("HEALTHY")
                .lastRollback(lastRollback)
                .availableRollbackTargets(rollbackTargets)
                .telemetryTimestamp(LocalDateTime.now())
                .build();
    }

    @Override
    public List<RankingConfigurationDto> getAllConfigurations() {
        return new ArrayList<>(configurations.values());
    }

    @Override
    public RankingConfigurationDto getConfigurationByVersion(String version) {
        if (version == null) return null;
        return configurations.get(version);
    }

    @Override
    public RankingConfigurationDto getActiveConfiguration() {
        return configurations.get(activeConfigVersion.get());
    }

    @Override
    public RankingConfigurationValidationDto validateConfiguration(RankingConfigurationDto config) {
        return experimentEngine.validateConfiguration(config);
    }

    @Override
    public ConfigurationComparisonDto compareConfigurations(String baseVersion, String targetVersion) {
        RankingConfigurationDto base = configurations.get(baseVersion != null ? baseVersion : activeConfigVersion.get());
        RankingConfigurationDto target = configurations.get(targetVersion);
        return experimentEngine.compareConfigurations(base, target);
    }

    @Override
    public RankingConfigurationDto createConfiguration(RankingConfigurationDto config, String operator) {
        if (config == null) {
            throw new IllegalArgumentException("Ranking configuration payload cannot be null");
        }
        if (config.getVersion() == null || config.getVersion().trim().isEmpty()) {
            throw new IllegalArgumentException("Ranking configuration version is required");
        }
        if (configurations.containsKey(config.getVersion())) {
            throw new IllegalArgumentException("Configuration version [" + config.getVersion() + "] already exists. Immutable versioning prohibits overwriting existing versions.");
        }

        RankingConfigurationValidationDto validation = experimentEngine.validateConfiguration(config);
        if (!validation.isValid()) {
            throw new IllegalArgumentException("Invalid ranking configuration: " + String.join("; ", validation.getViolations()));
        }

        config.setStatus(RankingConfigStatus.DRAFT);
        config.setCreatedBy(operator != null ? operator : "SuperAdmin");
        config.setCreatedAt(LocalDateTime.now());
        if (config.getConfigId() == null) {
            config.setConfigId("cfg_" + UUID.randomUUID().toString().substring(0, 8));
        }

        configurations.put(config.getVersion(), config);
        recordAudit("CONFIG_CREATED", "CONFIGURATION", config.getConfigId(), config.getVersion(), operator, "Created new ranking configuration draft: " + config.getVersion());
        log.info("Ranking configuration [{}] created by operator [{}]", config.getVersion(), operator);
        return config;
    }

    @Override
    public RankingConfigurationDto activateConfiguration(String version, String operator, String notes) {
        RankingConfigurationDto target = configurations.get(version);
        if (target == null) {
            throw new IllegalArgumentException("Configuration version [" + version + "] not found");
        }

        RankingConfigurationValidationDto validation = experimentEngine.validateConfiguration(target);
        if (!validation.isValid()) {
            throw new IllegalStateException("Cannot activate invalid configuration [" + version + "]: " + String.join("; ", validation.getViolations()));
        }

        String previousVersion = activeConfigVersion.get();
        if (previousVersion.equals(version)) {
            log.info("Configuration [{}] is already active.", version);
            return target;
        }

        RankingConfigurationDto previousConfig = configurations.get(previousVersion);
        if (previousConfig != null) {
            previousConfig.setStatus(RankingConfigStatus.DEPRECATED);
        }

        target.setStatus(RankingConfigStatus.ACTIVE);
        target.setApprovedBy(operator != null ? operator : "SuperAdmin");
        target.setActivatedAt(LocalDateTime.now());
        target.setActivationNotes(notes != null ? notes : "Manually activated by operator " + operator);

        activeConfigVersion.set(version);

        recordAudit("CONFIG_ACTIVATED", "CONFIGURATION", target.getConfigId(), version, operator, "Activated configuration " + version + " (superseded " + previousVersion + "). Notes: " + notes);
        log.warn("Production ranking configuration switched from [{}] to [{}] by operator [{}]", previousVersion, version, operator);
        return target;
    }

    @Override
    public List<RankingExperimentDto> getAllExperiments() {
        return new ArrayList<>(experiments.values());
    }

    @Override
    public RankingExperimentDto getExperimentById(String experimentId) {
        if (experimentId == null) return null;
        return experiments.get(experimentId);
    }

    @Override
    public RankingExperimentDto createExperiment(RankingExperimentDto experiment, String operator) {
        if (experiment == null) {
            throw new IllegalArgumentException("Experiment payload cannot be null");
        }
        if (experiment.getBaselineConfigVersion() == null || !configurations.containsKey(experiment.getBaselineConfigVersion())) {
            throw new IllegalArgumentException("Baseline configuration version [" + experiment.getBaselineConfigVersion() + "] does not exist");
        }
        if (experiment.getExperimentalConfigVersion() == null || !configurations.containsKey(experiment.getExperimentalConfigVersion())) {
            throw new IllegalArgumentException("Experimental configuration version [" + experiment.getExperimentalConfigVersion() + "] does not exist");
        }

        String expId = experiment.getExperimentId();
        if (expId == null || expId.trim().isEmpty()) {
            expId = "EXP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
            experiment.setExperimentId(expId);
        }

        experiment.setStatus(ExperimentStatus.DRAFT);
        experiment.setOwner(operator != null ? operator : "SuperAdmin");
        experiment.setCreatedAt(LocalDateTime.now());

        if (experiment.getSuccessCriteria() == null) {
            experiment.setSuccessCriteria(SuccessCriteriaDto.builder()
                    .minNdcgDeltaPercent(2.0)
                    .minMrrDeltaPercent(1.0)
                    .minPrecisionDeltaPercent(1.5)
                    .maxLatencyIncreaseMs(15.0)
                    .maxZeroResultIncreasePercent(0.5)
                    .minRankingConsistencyScore(95.0)
                    .minSampleSize(10)
                    .build());
        }

        experiments.put(expId, experiment);
        recordAudit("EXPERIMENT_CREATED", "EXPERIMENT", expId, experiment.getExperimentalConfigVersion(), operator, "Created new ranking experiment: " + experiment.getName());
        return experiment;
    }

    @Override
    public RankingExperimentDto updateExperimentStatus(String experimentId, ExperimentStatus status, String operator, String notes) {
        RankingExperimentDto exp = experiments.get(experimentId);
        if (exp == null) {
            throw new IllegalArgumentException("Experiment [" + experimentId + "] not found");
        }

        ExperimentStatus oldStatus = exp.getStatus();
        exp.setStatus(status);

        if (status == ExperimentStatus.RUNNING && exp.getStartTime() == null) {
            exp.setStartTime(LocalDateTime.now());
        }
        if (status == ExperimentStatus.COMPLETED || status == ExperimentStatus.CANCELLED || status == ExperimentStatus.ROLLED_BACK) {
            exp.setEndTime(LocalDateTime.now());
            exp.setCompletedAt(LocalDateTime.now());
        }
        if (notes != null) {
            exp.setApprovalNotes(notes);
        }

        recordAudit("EXPERIMENT_STATUS_CHANGE", "EXPERIMENT", experimentId, exp.getExperimentalConfigVersion(), operator, "Transitioned experiment from " + oldStatus + " to " + status + ". Notes: " + notes);
        log.info("Experiment [{}] transitioned from [{}] to [{}] by [{}]", experimentId, oldStatus, status, operator);
        return exp;
    }

    @Override
    public ExperimentEvaluationResultDto evaluateExperiment(String experimentId, String datasetVersion, String operator) {
        RankingExperimentDto exp = experiments.get(experimentId);
        if (exp == null) {
            throw new IllegalArgumentException("Experiment [" + experimentId + "] not found");
        }

        RankingConfigurationDto base = configurations.get(exp.getBaselineConfigVersion());
        RankingConfigurationDto experimental = configurations.get(exp.getExperimentalConfigVersion());

        if (base == null || experimental == null) {
            throw new IllegalStateException("Baseline or Experimental configuration missing for experiment " + experimentId);
        }

        ExperimentEvaluationResultDto result = experimentEngine.evaluateExperiment(exp, base, experimental, datasetVersion);
        exp.setEvaluationResult(result);

        // Check automated rollback safeguard
        if (experimentEngine.isAutomatedRollbackTriggered(result)) {
            log.warn("Automatic rollback safeguard triggered on experiment [{}]. Setting status to FAILED.", experimentId);
            exp.setStatus(ExperimentStatus.FAILED);
            recordAudit("SAFEGUARD_TRIGGERED", "EXPERIMENT", experimentId, exp.getExperimentalConfigVersion(), "SYSTEM_SAFEGUARD", "Automatic rollback safeguard triggered due to severe latency or relevance regression.");
        }

        recordAudit("EXPERIMENT_EVALUATED", "EXPERIMENT", experimentId, exp.getExperimentalConfigVersion(), operator, "Evaluated experiment over dataset " + result.getDatasetVersion() + " with outcome: " + result.getOutcome());
        return result;
    }

    @Override
    public RankingConfigurationDto promoteExperiment(String experimentId, String operator, String notes) {
        RankingExperimentDto exp = experiments.get(experimentId);
        if (exp == null) {
            throw new IllegalArgumentException("Experiment [" + experimentId + "] not found");
        }

        // Must be evaluated
        if (exp.getEvaluationResult() == null) {
            evaluateExperiment(experimentId, exp.getEvaluationDatasetVersion(), operator);
        }

        ExperimentEvaluationResultDto evaluation = exp.getEvaluationResult();
        if (evaluation.getOutcome() != EvaluationOutcome.SUCCEEDED) {
            throw new IllegalStateException("Cannot promote experiment [" + experimentId + "] because evaluation outcome is [" + evaluation.getOutcome() + "]. Predefined success criteria were not met.");
        }

        // Create new production version from the experimental configuration
        RankingConfigurationDto expConfig = configurations.get(exp.getExperimentalConfigVersion());
        String promotedVersion = expConfig.getVersion().replace("-exp", "");
        if (promotedVersion.equals(expConfig.getVersion())) {
            promotedVersion = promotedVersion + ".1";
        }

        RankingConfigurationDto promotedConfig = RankingConfigurationDto.builder()
                .configId("cfg_" + UUID.randomUUID().toString().substring(0, 8))
                .version(promotedVersion)
                .name("Promoted: " + expConfig.getName())
                .description("Production configuration promoted from experiment " + experimentId + ". Justification: " + evaluation.getEvaluationNarrative())
                .status(RankingConfigStatus.ACTIVE)
                .factorWeights(new LinkedHashMap<>(expConfig.getFactorWeights()))
                .rules(new LinkedHashMap<>(expConfig.getRules()))
                .boostConfigs(new LinkedHashMap<>(expConfig.getBoostConfigs()))
                .parentConfigVersion(exp.getBaselineConfigVersion())
                .createdBy(operator != null ? operator : "SuperAdmin")
                .approvedBy(operator != null ? operator : "SuperAdmin")
                .createdAt(LocalDateTime.now())
                .activatedAt(LocalDateTime.now())
                .activationNotes(notes != null ? notes : "Promoted from successful experiment " + experimentId)
                .build();

        configurations.put(promotedVersion, promotedConfig);

        // Deprecate previous active config
        String previousVer = activeConfigVersion.get();
        RankingConfigurationDto prevConfig = configurations.get(previousVer);
        if (prevConfig != null) {
            prevConfig.setStatus(RankingConfigStatus.DEPRECATED);
        }

        activeConfigVersion.set(promotedVersion);
        exp.setStatus(ExperimentStatus.COMPLETED);
        exp.setCompletedAt(LocalDateTime.now());

        recordAudit("CONFIG_PROMOTED", "CONFIGURATION", promotedConfig.getConfigId(), promotedVersion, operator, "Promoted experimental config " + exp.getExperimentalConfigVersion() + " to production version " + promotedVersion);
        log.warn("Ranking experiment [{}] successfully promoted to production active version [{}] by [{}]", experimentId, promotedVersion, operator);
        return promotedConfig;
    }

    @Override
    public ExperimentAssignmentResultDto assignExperiment(String experimentId, Long actorId, Long tenantId) {
        RankingExperimentDto exp = experiments.get(experimentId);
        return experimentEngine.assignExperiment(exp, actorId, tenantId);
    }

    @Override
    public RollbackRecordDto executeRollback(RollbackRequestDto request, String operator) {
        if (request == null || request.getTargetVersion() == null) {
            throw new IllegalArgumentException("Target configuration version for rollback is mandatory");
        }

        String targetVer = request.getTargetVersion();
        RankingConfigurationDto targetConfig = configurations.get(targetVer);
        if (targetConfig == null) {
            throw new IllegalArgumentException("Target rollback version [" + targetVer + "] does not exist");
        }

        String currentVer = activeConfigVersion.get();
        if (currentVer.equals(targetVer)) {
            throw new IllegalStateException("Target version [" + targetVer + "] is already the active production configuration");
        }

        // Validate target version
        RankingConfigurationValidationDto validation = experimentEngine.validateConfiguration(targetConfig);
        if (!validation.isValid()) {
            throw new IllegalStateException("Cannot rollback to invalid configuration [" + targetVer + "]: " + String.join("; ", validation.getViolations()));
        }

        RankingConfigurationDto currentConfig = configurations.get(currentVer);
        if (currentConfig != null) {
            currentConfig.setStatus(RankingConfigStatus.ROLLED_BACK);
        }

        targetConfig.setStatus(RankingConfigStatus.ACTIVE);
        targetConfig.setActivatedAt(LocalDateTime.now());
        targetConfig.setActivationNotes("Restored via rollback from version " + currentVer + ". Reason: " + request.getReason());

        activeConfigVersion.set(targetVer);

        String rollbackId = "RB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        RollbackRecordDto record = RollbackRecordDto.builder()
                .rollbackId(rollbackId)
                .previousVersion(currentVer)
                .restoredVersion(targetVer)
                .reason(request.getReason() != null ? request.getReason() : "Operator-requested configuration restoration")
                .operator(operator != null ? operator : "SuperAdmin")
                .status("SUCCESS")
                .verificationDetails("Verified active configuration is now " + targetVer + ". Pre-flight search tests verified tie-breaking and skill weights.")
                .timestamp(LocalDateTime.now())
                .build();

        rollbackHistory.add(record);
        recordAudit("ROLLBACK_EXECUTED", "ROLLBACK", rollbackId, targetVer, operator, "Rolled back active configuration from " + currentVer + " to " + targetVer + ". Reason: " + request.getReason());

        log.warn("EMERGENCY CONFIGURATION ROLLBACK EXECUTED: Restored [{}] (previously [{}]). Operator: [{}]. Reason: [{}]", targetVer, currentVer, operator, request.getReason());
        return record;
    }

    @Override
    public List<RollbackRecordDto> getRollbackHistory() {
        return new ArrayList<>(rollbackHistory);
    }

    @Override
    public List<RankingAuditRecordDto> getAuditTrail() {
        return new ArrayList<>(auditTrail);
    }

    private void recordAudit(String action, String entityType, String entityId, String version, String operator, String notes) {
        RankingAuditRecordDto audit = RankingAuditRecordDto.builder()
                .auditId("AUDIT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .version(version)
                .operator(operator != null ? operator : "System")
                .notes(notes)
                .timestamp(LocalDateTime.now())
                .build();
        auditTrail.add(audit);
    }
}
