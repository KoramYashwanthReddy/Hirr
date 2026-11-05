package com.hyrrapp.notification.controller;

import com.hyrrapp.notification.governance.fitness.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Administrative controller for Architecture Fitness Functions and Continuous Governance.
 * Enforces strict role-based access control (ADMIN, SUPERADMIN, SUPER_ADMIN, INTERNAL_SERVICE).
 */
@Slf4j
@RestController
@RequestMapping({"/api/admin/architecture-governance", "/api/v1/admin/architecture-governance"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
public class AdminArchitectureGovernanceController {

    private final ArchitectureFitnessEvaluationEngine evaluationEngine;
    private final ArchitectureGovernanceCatalog catalog;
    private final ArchitectureExceptionRegister exceptionRegister;

    @GetMapping("/rules")
    public ResponseEntity<List<ArchitectureFitnessRule>> getAllRules(
            @RequestParam(required = false) FitnessRuleCategory category) {
        log.info("Admin request: fetching architecture governance rules. Filter category: {}", category);
        if (category != null) {
            return ResponseEntity.ok(catalog.getRulesByCategory(category));
        }
        return ResponseEntity.ok(catalog.getAllRules());
    }

    @GetMapping("/evaluate")
    public ResponseEntity<ArchitectureGovernanceReportDto> evaluateAll() {
        log.info("Admin request: executing full architecture fitness evaluation suite");
        ArchitectureGovernanceReportDto report = evaluationEngine.evaluateArchitectureCompliance();
        return ResponseEntity.ok(report);
    }

    @GetMapping("/violations")
    public ResponseEntity<List<ArchitectureViolation>> getActiveViolations() {
        log.info("Admin request: fetching active architecture violations");
        ArchitectureGovernanceReportDto report = evaluationEngine.evaluateArchitectureCompliance();
        return ResponseEntity.ok(report.getViolations());
    }

    @GetMapping("/exceptions")
    public ResponseEntity<List<ArchitectureExceptionEntry>> getExceptions() {
        log.info("Admin request: fetching registered architecture exceptions");
        return ResponseEntity.ok(exceptionRegister.getExceptions());
    }

    @PostMapping("/exceptions")
    public ResponseEntity<ArchitectureExceptionEntry> registerException(
            @Valid @RequestBody ArchitectureExceptionEntry request) {
        log.info("Admin request: registering new architecture exception for rule: {}, target: {}", 
                request.ruleId(), request.targetComponent());
        ArchitectureExceptionEntry saved = exceptionRegister.registerException(request);
        return ResponseEntity.ok(saved);
    }

    @GetMapping("/baseline")
    public ResponseEntity<Map<String, Object>> getBaselineStatus() {
        log.info("Admin request: fetching architecture baseline status summary");
        ArchitectureGovernanceReportDto report = evaluationEngine.evaluateArchitectureCompliance();
        
        Map<String, Object> summary = Map.of(
                "architectureClassification", report.getArchitectureClassification(),
                "governanceStatus", report.getGovernanceStatus(),
                "complianceScorePercent", report.getComplianceScorePercent(),
                "totalRulesEvaluated", report.getTotalRulesEvaluated(),
                "rulesPassed", report.getRulesPassed(),
                "rulesFailed", report.getRulesFailed(),
                "totalViolationsFound", report.getTotalViolationsFound(),
                "blockingViolations", report.getBlockingViolations(),
                "activeWaiversApplied", report.getActiveWaiversApplied(),
                "evaluatedAt", report.getEvaluatedAt() != null ? report.getEvaluatedAt().toString() : ""
        );
        return ResponseEntity.ok(summary);
    }
}
