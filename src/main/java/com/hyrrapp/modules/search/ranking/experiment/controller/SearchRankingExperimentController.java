package com.hyrrapp.modules.search.ranking.experiment.controller;

import com.hyrrapp.modules.search.ranking.experiment.dto.SearchRankingExperimentDtos.*;
import com.hyrrapp.modules.search.ranking.experiment.service.SearchRankingExperimentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST Controller for HUSP Module 85:
 * Search Ranking Experiments and Configuration Rollback Management.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/search/governance/ranking", "/api/v1/search/ranking/experiment", "/api/v1/search/admin/ranking"})
@RequiredArgsConstructor
public class SearchRankingExperimentController {

    private final SearchRankingExperimentService experimentService;

    @GetMapping("/overview")
    public ResponseEntity<RankingExperimentOverviewDto> getOverview() {
        return ResponseEntity.ok(experimentService.getOverview());
    }

    @GetMapping("/configurations")
    public ResponseEntity<List<RankingConfigurationDto>> getAllConfigurations() {
        return ResponseEntity.ok(experimentService.getAllConfigurations());
    }

    @GetMapping("/configurations/{version}")
    public ResponseEntity<RankingConfigurationDto> getConfigurationByVersion(@PathVariable String version) {
        RankingConfigurationDto config = experimentService.getConfigurationByVersion(version);
        if (config == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(config);
    }

    @GetMapping("/configurations/active")
    public ResponseEntity<RankingConfigurationDto> getActiveConfiguration() {
        return ResponseEntity.ok(experimentService.getActiveConfiguration());
    }

    @PostMapping("/configurations")
    public ResponseEntity<RankingConfigurationDto> createConfiguration(
            @RequestBody RankingConfigurationDto config,
            @RequestParam(required = false, defaultValue = "SuperAdmin") String operator) {
        return ResponseEntity.status(HttpStatus.CREATED).body(experimentService.createConfiguration(config, operator));
    }

    @PostMapping("/configurations/validate")
    public ResponseEntity<RankingConfigurationValidationDto> validateConfiguration(
            @RequestBody RankingConfigurationDto config) {
        return ResponseEntity.ok(experimentService.validateConfiguration(config));
    }

    @GetMapping("/configurations/compare")
    public ResponseEntity<ConfigurationComparisonDto> compareConfigurations(
            @RequestParam(required = false) String baseVersion,
            @RequestParam String targetVersion) {
        return ResponseEntity.ok(experimentService.compareConfigurations(baseVersion, targetVersion));
    }

    @PostMapping("/configurations/{version}/activate")
    public ResponseEntity<RankingConfigurationDto> activateConfiguration(
            @PathVariable String version,
            @RequestParam(required = false, defaultValue = "SuperAdmin") String operator,
            @RequestBody(required = false) Map<String, String> body) {
        String notes = body != null ? body.get("notes") : "Manual configuration activation";
        return ResponseEntity.ok(experimentService.activateConfiguration(version, operator, notes));
    }

    @GetMapping("/experiments")
    public ResponseEntity<List<RankingExperimentDto>> getAllExperiments() {
        return ResponseEntity.ok(experimentService.getAllExperiments());
    }

    @GetMapping("/experiments/{experimentId}")
    public ResponseEntity<RankingExperimentDto> getExperimentById(@PathVariable String experimentId) {
        RankingExperimentDto exp = experimentService.getExperimentById(experimentId);
        if (exp == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(exp);
    }

    @PostMapping("/experiments")
    public ResponseEntity<RankingExperimentDto> createExperiment(
            @RequestBody RankingExperimentDto experiment,
            @RequestParam(required = false, defaultValue = "SuperAdmin") String operator) {
        return ResponseEntity.status(HttpStatus.CREATED).body(experimentService.createExperiment(experiment, operator));
    }

    @PutMapping("/experiments/{experimentId}/status")
    public ResponseEntity<RankingExperimentDto> updateExperimentStatus(
            @PathVariable String experimentId,
            @RequestParam ExperimentStatus status,
            @RequestParam(required = false, defaultValue = "SuperAdmin") String operator,
            @RequestBody(required = false) Map<String, String> body) {
        String notes = body != null ? body.get("notes") : null;
        return ResponseEntity.ok(experimentService.updateExperimentStatus(experimentId, status, operator, notes));
    }

    @PostMapping("/experiments/{experimentId}/evaluate")
    public ResponseEntity<ExperimentEvaluationResultDto> evaluateExperiment(
            @PathVariable String experimentId,
            @RequestParam(required = false, defaultValue = "eval_v2026_q4") String datasetVersion,
            @RequestParam(required = false, defaultValue = "SuperAdmin") String operator) {
        return ResponseEntity.ok(experimentService.evaluateExperiment(experimentId, datasetVersion, operator));
    }

    @PostMapping("/experiments/{experimentId}/promote")
    public ResponseEntity<RankingConfigurationDto> promoteExperiment(
            @PathVariable String experimentId,
            @RequestParam(required = false, defaultValue = "SuperAdmin") String operator,
            @RequestBody(required = false) Map<String, String> body) {
        String notes = body != null ? body.get("notes") : "Promoted experimental configuration to production";
        return ResponseEntity.ok(experimentService.promoteExperiment(experimentId, operator, notes));
    }

    @PostMapping("/experiments/{experimentId}/assign")
    public ResponseEntity<ExperimentAssignmentResultDto> assignExperiment(
            @PathVariable String experimentId,
            @RequestParam(required = false) Long actorId,
            @RequestParam(required = false) Long tenantId) {
        return ResponseEntity.ok(experimentService.assignExperiment(experimentId, actorId, tenantId));
    }

    @PostMapping("/rollback")
    public ResponseEntity<RollbackRecordDto> executeRollback(
            @RequestBody RollbackRequestDto request,
            @RequestParam(required = false, defaultValue = "SuperAdmin") String operator) {
        return ResponseEntity.ok(experimentService.executeRollback(request, operator));
    }

    @GetMapping("/rollback/history")
    public ResponseEntity<List<RollbackRecordDto>> getRollbackHistory() {
        return ResponseEntity.ok(experimentService.getRollbackHistory());
    }

    @GetMapping("/audit")
    public ResponseEntity<List<RankingAuditRecordDto>> getAuditTrail() {
        return ResponseEntity.ok(experimentService.getAuditTrail());
    }
}
