package com.hyrrapp.modules.support.build.controller;

import com.hyrrapp.modules.support.build.dto.*;
import com.hyrrapp.modules.support.build.service.ServiceBuildService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/build")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ServiceBuildController {

    private final ServiceBuildService serviceBuildService;

    @GetMapping("/summary")
    public ResponseEntity<ServiceBuildSummaryDto> getSummary() {
        return ResponseEntity.ok(serviceBuildService.getSummary());
    }

    @GetMapping("/projects")
    public ResponseEntity<List<ServiceBuildProjectDto>> getAllProjects() {
        return ResponseEntity.ok(serviceBuildService.getAllProjects());
    }

    @GetMapping("/projects/{id}")
    public ResponseEntity<ServiceBuildProjectDto> getProjectById(@PathVariable String id) {
        return serviceBuildService.getProjectById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/dependencies")
    public ResponseEntity<List<BuildDependencyDto>> getAllDependencies() {
        return ResponseEntity.ok(serviceBuildService.getAllDependencies());
    }

    @GetMapping("/conventions")
    public ResponseEntity<BuildConventionDto> getBuildConventions() {
        return ResponseEntity.ok(serviceBuildService.getBuildConventions());
    }

    @GetMapping("/rules")
    public ResponseEntity<List<DependencyBoundaryRuleDto>> getBoundaryRules() {
        return ResponseEntity.ok(serviceBuildService.getBoundaryRules());
    }

    @GetMapping("/validate")
    public ResponseEntity<BuildValidationReportDto> validateBuildGovernance() {
        return ResponseEntity.ok(serviceBuildService.validateBuildGovernance());
    }
}

