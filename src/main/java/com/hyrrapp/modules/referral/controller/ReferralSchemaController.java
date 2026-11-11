package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.service.ReferralSchemaReadinessService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller providing administrative visibility into the Referral PostgreSQL schema,
 * managed table inventories, versioned migration history, and constraint validation status.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/referrals/schema", "/api/v1/admin/referral/schema"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
public class ReferralSchemaController {

    private final ReferralSchemaReadinessService schemaReadinessService;

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<ReferralSchemaStatusDto>> getSchemaStatus() {
        log.debug("Fetching Referral schema readiness and migration status");
        ReferralSchemaStatusDto status = schemaReadinessService.getSchemaStatus();
        return ResponseEntity.ok(ApiResponse.success("Referral schema status retrieved successfully", status));
    }

    @GetMapping("/tables")
    public ResponseEntity<ApiResponse<List<ReferralTableMetadataDto>>> getManagedTables() {
        log.debug("Fetching Referral managed table metadata inventory");
        List<ReferralTableMetadataDto> tables = schemaReadinessService.getManagedTables();
        return ResponseEntity.ok(ApiResponse.success("Referral managed tables retrieved successfully", tables));
    }

    @GetMapping("/migrations")
    public ResponseEntity<ApiResponse<List<ReferralMigrationHistoryDto>>> getMigrationHistory() {
        log.debug("Fetching Referral versioned migration history");
        List<ReferralMigrationHistoryDto> migrations = schemaReadinessService.getMigrationHistory();
        return ResponseEntity.ok(ApiResponse.success("Referral migration history retrieved successfully", migrations));
    }

    @GetMapping("/validate")
    public ResponseEntity<ApiResponse<ReferralSchemaValidationResultDto>> validateSchema() {
        log.info("Executing on-demand referral database schema validation sweep");
        ReferralSchemaValidationResultDto result = schemaReadinessService.validateSchema();
        return ResponseEntity.ok(ApiResponse.success("Referral schema validation completed successfully", result));
    }

    @PostMapping("/validate")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralSchemaValidationResultDto>> triggerValidationSweep() {
        log.info("Triggered referral database schema validation sweep via POST");
        ReferralSchemaValidationResultDto result = schemaReadinessService.validateSchema();
        return ResponseEntity.ok(ApiResponse.success("Referral schema validation completed successfully", result));
    }
}

