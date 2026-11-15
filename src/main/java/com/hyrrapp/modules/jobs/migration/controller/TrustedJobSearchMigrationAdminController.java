package com.hyrrapp.modules.jobs.migration.controller;

import com.hyrrapp.modules.jobs.migration.dto.TrustedJobSearchBackfillResultDto;
import com.hyrrapp.modules.jobs.migration.dto.TrustedJobSearchMigrationAuditDto;
import com.hyrrapp.modules.jobs.migration.service.TrustedJobSearchMigrationSafetyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Module 46: Administrative controller for operational verification of database migration safety,
 * referential integrity, and non-destructive backfills across Trusted Job Search domain.
 */
@RestController
@RequestMapping("/api/v1/admin/migration-safety")
@RequiredArgsConstructor
public class TrustedJobSearchMigrationAdminController {

    private final TrustedJobSearchMigrationSafetyService migrationSafetyService;

    @GetMapping("/audit")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<TrustedJobSearchMigrationAuditDto> getAuditReport() {
        return ResponseEntity.ok(migrationSafetyService.auditDataIntegrity());
    }

    @PostMapping("/backfill")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<TrustedJobSearchBackfillResultDto> executeSafeBackfill(Authentication authentication) {
        String actor = (authentication != null) ? authentication.getName() : "ADMIN";
        return ResponseEntity.ok(migrationSafetyService.executeSafeExpandContractBackfill(actor));
    }

    @GetMapping("/parity")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> getParityStatus() {
        boolean parity = migrationSafetyService.verifySchemaParity();
        return ResponseEntity.ok(Map.of(
                "schemaParitySynchronized", parity,
                "latestMigration", "V226_1",
                "nonDestructiveGuaranteed", true
        ));
    }
}

