package com.hyrrapp.common.migration.service;

import com.hyrrapp.common.migration.dto.*;

import java.util.List;

public interface SupportDataMigrationService {

    MigrationCatalogDto getCatalog();

    MigrationDashboardSummaryDto getDashboardSummary();

    List<MigrationDefinitionDto> getAllDefinitions();

    MigrationDefinitionDto getDefinition(String migrationId);

    MigrationDefinitionDto createDefinition(CreateMigrationRequest request, String actor);

    ExecuteMigrationResultDto executeMigration(String migrationId, ExecuteMigrationRequest request, String actor);

    List<MigrationBatchDto> getBatches(String migrationId);

    MigrationCheckpointDto getCheckpoint(String migrationId);

    List<MigrationRecordDto> getRecords(String migrationId, String status);

    List<ReconciliationResultDto> getAllReconciliations();

    ReconciliationResultDto triggerReconciliation(TriggerReconciliationRequest request, String actor);

    List<CutoverReadinessDto> getAllCutovers();

    CutoverReadinessDto verifyCutoverReadiness(String migrationId);

    CutoverReadinessDto approveCutover(String cutoverId, ApproveCutoverRequest request, String actor);
}

