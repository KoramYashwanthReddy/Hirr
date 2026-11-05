package com.hyrrapp.notification.portability.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.notification.portability.dto.NotificationMigrationCheckpointDto;
import com.hyrrapp.notification.portability.dto.SchemaIntegrityReportDto;
import com.hyrrapp.notification.portability.service.NotificationSchemaEvolutionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping({"/api/admin/schema-governance", "/api/v1/admin/schema-governance"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')")
public class AdminSchemaGovernanceController {

    private final NotificationSchemaEvolutionService schemaEvolutionService;

    @GetMapping("/checkpoints")
    public ResponseEntity<ApiResponse<List<NotificationMigrationCheckpointDto>>> getMigrationCheckpoints() {
        List<NotificationMigrationCheckpointDto> checkpoints = schemaEvolutionService.getMigrationCheckpoints();
        return ResponseEntity.ok(ApiResponse.success(checkpoints));
    }

    @PostMapping("/verify-integrity")
    public ResponseEntity<ApiResponse<SchemaIntegrityReportDto>> verifyIntegrity() {
        SchemaIntegrityReportDto report = schemaEvolutionService.verifyDatabaseIntegrity();
        return ResponseEntity.ok(ApiResponse.success("Database schema integrity verification completed", report));
    }
}

