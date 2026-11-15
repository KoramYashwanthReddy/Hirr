package com.hyrrapp.modules.support.deployment.controller;

import com.hyrrapp.modules.support.deployment.dto.*;
import com.hyrrapp.modules.support.deployment.service.DeploymentBaselineService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/deployment")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class DeploymentBaselineController {

    private final DeploymentBaselineService deploymentBaselineService;

    @GetMapping("/summary")
    public ResponseEntity<DeploymentSummaryDto> getSummary() {
        return ResponseEntity.ok(deploymentBaselineService.getSummary());
    }

    @GetMapping("/units")
    public ResponseEntity<List<DeployableUnitDto>> getAllDeployableUnits() {
        return ResponseEntity.ok(deploymentBaselineService.getAllDeployableUnits());
    }

    @GetMapping("/units/{id}")
    public ResponseEntity<DeployableUnitDto> getDeployableUnitById(@PathVariable String id) {
        return deploymentBaselineService.getDeployableUnitById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/infrastructure")
    public ResponseEntity<List<InfrastructureDependencyDto>> getInfrastructureDependencies() {
        return ResponseEntity.ok(deploymentBaselineService.getInfrastructureDependencies());
    }

    @GetMapping("/environments")
    public ResponseEntity<List<EnvironmentComparisonDto>> getEnvironments() {
        return ResponseEntity.ok(deploymentBaselineService.getEnvironments());
    }

    @GetMapping("/validate")
    public ResponseEntity<DeploymentValidationReportDto> validateDeploymentConfiguration() {
        return ResponseEntity.ok(deploymentBaselineService.validateDeploymentConfiguration());
    }
}

