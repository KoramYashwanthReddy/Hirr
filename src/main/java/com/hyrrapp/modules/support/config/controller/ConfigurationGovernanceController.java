package com.hyrrapp.modules.support.config.controller;

import com.hyrrapp.modules.support.config.dto.*;
import com.hyrrapp.modules.support.config.service.ConfigurationGovernanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/config")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ConfigurationGovernanceController {

    private final ConfigurationGovernanceService configurationGovernanceService;

    @GetMapping("/summary")
    public ResponseEntity<ConfigurationGovernanceSummaryDto> getSummary() {
        return ResponseEntity.ok(configurationGovernanceService.getSummary());
    }

    @GetMapping("/properties")
    public ResponseEntity<List<ConfigurationPropertyDto>> getAllProperties() {
        return ResponseEntity.ok(configurationGovernanceService.getAllProperties());
    }

    @GetMapping("/properties/{id}")
    public ResponseEntity<ConfigurationPropertyDto> getPropertyById(@PathVariable String id) {
        return configurationGovernanceService.getPropertyById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/environments")
    public ResponseEntity<List<EnvironmentConfigDto>> getAllEnvironments() {
        return ResponseEntity.ok(configurationGovernanceService.getAllEnvironments());
    }

    @GetMapping("/environments/compare")
    public ResponseEntity<List<EnvironmentComparisonDto>> compareEnvironments() {
        return ResponseEntity.ok(configurationGovernanceService.compareEnvironments());
    }

    @GetMapping("/secrets")
    public ResponseEntity<List<SecretGovernanceItemDto>> getSecretGovernance() {
        return ResponseEntity.ok(configurationGovernanceService.getSecretGovernance());
    }

    @GetMapping("/validate")
    public ResponseEntity<ConfigurationValidationReportDto> validateConfigurationGovernance() {
        return ResponseEntity.ok(configurationGovernanceService.validateConfigurationGovernance());
    }
}

