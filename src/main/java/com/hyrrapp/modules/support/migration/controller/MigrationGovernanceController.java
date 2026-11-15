package com.hyrrapp.modules.support.migration.controller;

import com.hyrrapp.modules.support.migration.dto.*;
import com.hyrrapp.modules.support.migration.service.MigrationGovernanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/migrations")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class MigrationGovernanceController {

    private final MigrationGovernanceService migrationGovernanceService;

    @GetMapping("/summary")
    public ResponseEntity<MigrationGovernanceSummaryDto> getSummary() {
        return ResponseEntity.ok(migrationGovernanceService.getSummary());
    }

    @GetMapping("/catalog")
    public ResponseEntity<List<MigrationCatalogItemDto>> getCatalog(
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String phase) {
        return ResponseEntity.ok(migrationGovernanceService.getCatalog(domain, status, phase));
    }

    @GetMapping("/{migrationId}")
    public ResponseEntity<MigrationCatalogItemDto> getMigrationById(@PathVariable String migrationId) {
        return migrationGovernanceService.getMigrationById(migrationId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/compatibility")
    public ResponseEntity<List<SchemaCompatibilityDto>> getCompatibilityMatrix() {
        return ResponseEntity.ok(migrationGovernanceService.getCompatibilityMatrix());
    }

    @GetMapping("/validate")
    public ResponseEntity<SchemaValidationReportDto> validateSchemaParity() {
        return ResponseEntity.ok(migrationGovernanceService.validateSchemaParity());
    }

    @GetMapping("/verify")
    public ResponseEntity<MigrationVerificationResultDto> verifyMigrationsSafety() {
        return ResponseEntity.ok(migrationGovernanceService.verifyMigrationsSafety());
    }
}

