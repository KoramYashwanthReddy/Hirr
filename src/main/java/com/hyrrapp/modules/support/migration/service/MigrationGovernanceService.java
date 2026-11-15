package com.hyrrapp.modules.support.migration.service;

import com.hyrrapp.modules.support.migration.dto.*;

import java.util.List;
import java.util.Optional;

public interface MigrationGovernanceService {

    MigrationGovernanceSummaryDto getSummary();

    List<MigrationCatalogItemDto> getCatalog(String domain, String status, String phase);

    Optional<MigrationCatalogItemDto> getMigrationById(String migrationId);

    List<SchemaCompatibilityDto> getCompatibilityMatrix();

    SchemaValidationReportDto validateSchemaParity();

    MigrationVerificationResultDto verifyMigrationsSafety();
}

