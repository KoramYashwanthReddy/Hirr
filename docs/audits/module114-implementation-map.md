# Module 114 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/data-migration-reconciliation-legacy-integration-catalog.json`
```json
{
  "module": "MODULE_114_DATA_MIGRATION_RECONCILIATION_LEGACY_INTEGRATION",
  "phase": "PHASE_23_DELIVERY_INTEGRATION_MIGRATION",
  "title": "End-to-End Data Migration, Reconciliation & Legacy Integration",
  "version": "1.0.0",
  "domains": [
    {
      "domainKey": "MIGRATION_DEFINITION_MAPPING",
      "name": "Migration Definition & Source-to-Target Mapping",
      "description": "Establishes authoritative migration scopes, source-to-target field mapping, type conversion specifications, and versioned transformation rules."
    },
    {
      "domainKey": "EXTRACTION_AND_VALIDATION_ENGINE",
      "name": "Controlled Extraction & Data Validation Engine",
      "description": "Performs controlled extraction from JSON, CSV, staging database, and REST adapters with structural, business, and referential integrity validations."
    },
    {
      "domainKey": "CONTROLLED_BATCH_LOADING",
      "name": "Controlled Batch Loading & Idempotency Governance",
      "description": "Executes data loading in bounded transactional chunks, ensuring duplicate prevention via durable source identity mappings and safe side-effect suppression."
    },
    {
      "domainKey": "CHECKPOINT_AND_RESUMABILITY",
      "name": "Durable Checkpoint & Resumability Management",
      "description": "Maintains persistent cursor checkpoints allowing interrupted migrations to resume from the last committed record without data loss or duplicate insertions."
    },
    {
      "domainKey": "DATA_RECONCILIATION_ENGINE",
      "name": "Multi-Dimensional Data Reconciliation Engine",
      "description": "Compares source against target across record counts, key identity, field values, financial decimal aggregates, and foreign-key relationship integrity."
    },
    {
      "domainKey": "SECURITY_AND_CUTOVER_GOVERNANCE",
      "name": "Security, Tenant Isolation & Cutover Governance",
      "description": "Enforces tenant boundary isolation (X-Tenant-Id), secret redaction, two-person approval gates for production cutovers, and the Auditor Zero-Mutation Guard."
    },
    {
      "domainKey": "SRE_MIGRATION_OPERATIONS_CONSOLE",
      "name": "SRE Migration Operations & Administration Console",
      "description": "Provides an operational console for defining migrations, executing batches, monitoring progress, inspecting quarantined failures, and generating reconciliation reports."
    }
  ],
  "invariants": [
    {
      "id": "INV-MIG-01",
      "name": "Authoritative Migration Definition & Versioning",
      "description": "All data migrations must have an explicit, versioned migration definition detailing source adapters, target entities, and mapping rules prior to execution."
    },
    {
      "id": "INV-MIG-02",
      "name": "Zero Uncontrolled Duplicate Ingestion",
      "description": "Every migration load must be strictly idempotent using durable source-to-target key mappings; retrying an execution must never generate duplicate business records."
    },
    {
      "id": "INV-MIG-03",
      "name": "Bounded Transactional Batch Execution",
      "description": "Loading operations must execute in bounded, transactional chunks (e.g. 100-500 records) with discrete commits; monolithic single-transaction migrations are forbidden."
    },
    {
      "id": "INV-MIG-04",
      "name": "Durable Checkpoint Resumability",
      "description": "Interrupted or failed migrations must persist exact cursor checkpoints and resume processing from the last successfully committed record."
    },
    {
      "id": "INV-MIG-05",
      "name": "Evidence-Based Multi-Dimensional Reconciliation",
      "description": "Reconciliation must evaluate counts, stable business keys, field-level values, exact decimal aggregates, and relationships; equal record counts alone do not prove correctness."
    },
    {
      "id": "INV-MIG-06",
      "name": "Tenant Isolation & Relationship Integrity",
      "description": "All migrated records must maintain tenant boundary scoping (companyId); cross-tenant mappings or orphaned foreign keys must be quarantined."
    },
    {
      "id": "INV-MIG-07",
      "name": "Auditor Zero-Mutation Guard",
      "description": "Auditor roles have read-only visibility into migration definitions, batches, records, and reconciliation reports; all mutation, execution, approval, or cutover actions are strictly rejected."
    },
    {
      "id": "INV-MIG-08",
      "name": "Controlled Cutover & Two-Person Approval Gate",
      "description": "Authoritative cutover or target data replacement requires verified reconciliation and two-person separation of duties before being marked production-ready."
    }
  ],
  "supportedSourceAdapters": [
    "JSON_STREAM",
    "CSV_STREAM",
    "POSTGRES_STAGING_TABLE",
    "EXTERNAL_REST_FIXTURE"
  ],
  "reconciliationTaxonomy": [
    "RECONCILED",
    "RECONCILED_WITH_APPROVED_EXCEPTIONS",
    "MISMATCH_FOUND",
    "REQUIRES_REVIEW",
    "INSUFFICIENT_EVIDENCE",
    "BLOCKED"
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_28__data_migration_reconciliation_legacy_integration.sql` (tables: support_migration_definitions, support_migration_batches, support_migration_checkpoints, support_migration_records, support_migration_reconciliations, support_migration_cutovers)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/common/migration/controller/SupportDataMigrationController.java`
  - Endpoints: /api/v1/support/data-migration/api/v1/support/data-migration, /api/v1/support/data-migration/catalog, /api/v1/support/data-migration/dashboard/summary, /api/v1/support/data-migration/definitions, /api/v1/support/data-migration/definitions/{migrationId}, /api/v1/support/data-migration/definitions/{migrationId}/execute, /api/v1/support/data-migration/definitions/{migrationId}/batches, /api/v1/support/data-migration/definitions/{migrationId}/checkpoints, /api/v1/support/data-migration/definitions/{migrationId}/records, /api/v1/support/data-migration/reconciliations, /api/v1/support/data-migration/reconciliations/trigger, /api/v1/support/data-migration/cutovers, /api/v1/support/data-migration/cutovers/verify/{migrationId}, /api/v1/support/data-migration/cutovers/{cutoverId}/approve
  - Methods: getCatalog, getDashboardSummary, getAllDefinitions, getDefinition, createDefinition, executeMigration, getBatches, getCheckpoint, getRecords, getAllReconciliations, triggerReconciliation, getAllCutovers, verifyCutoverReadiness, approveCutover
- `src/main/java/com/hyrrapp/common/migration/dto/ApproveCutoverRequest.java`
- `src/main/java/com/hyrrapp/common/migration/dto/CreateMigrationRequest.java`
- `src/main/java/com/hyrrapp/common/migration/dto/CutoverReadinessDto.java`
- `src/main/java/com/hyrrapp/common/migration/dto/ExecuteMigrationRequest.java`
- `src/main/java/com/hyrrapp/common/migration/dto/ExecuteMigrationResultDto.java`
- `src/main/java/com/hyrrapp/common/migration/dto/MigrationBatchDto.java`
- `src/main/java/com/hyrrapp/common/migration/dto/MigrationCatalogDto.java`
- `src/main/java/com/hyrrapp/common/migration/dto/MigrationCheckpointDto.java`
- `src/main/java/com/hyrrapp/common/migration/dto/MigrationDashboardSummaryDto.java`
- `src/main/java/com/hyrrapp/common/migration/dto/MigrationDefinitionDto.java`
- `src/main/java/com/hyrrapp/common/migration/dto/MigrationRecordDto.java`
- `src/main/java/com/hyrrapp/common/migration/dto/ReconciliationResultDto.java`
- `src/main/java/com/hyrrapp/common/migration/dto/TriggerReconciliationRequest.java`
- `src/main/java/com/hyrrapp/common/migration/entity/SupportMigrationBatchEntity.java`
  - Methods: prePersist
- `src/main/java/com/hyrrapp/common/migration/entity/SupportMigrationCheckpointEntity.java`
  - Methods: prePersist, preUpdate
- `src/main/java/com/hyrrapp/common/migration/entity/SupportMigrationCutoverEntity.java`
  - Methods: prePersist
- `src/main/java/com/hyrrapp/common/migration/entity/SupportMigrationDefinitionEntity.java`
  - Methods: prePersist, preUpdate
- `src/main/java/com/hyrrapp/common/migration/entity/SupportMigrationReconciliationEntity.java`
  - Methods: prePersist
- `src/main/java/com/hyrrapp/common/migration/entity/SupportMigrationRecordEntity.java`
  - Methods: prePersist
- `src/main/java/com/hyrrapp/common/migration/repository/SupportMigrationBatchRepository.java`
- `src/main/java/com/hyrrapp/common/migration/repository/SupportMigrationCheckpointRepository.java`
- `src/main/java/com/hyrrapp/common/migration/repository/SupportMigrationCutoverRepository.java`
- `src/main/java/com/hyrrapp/common/migration/repository/SupportMigrationDefinitionRepository.java`
- `src/main/java/com/hyrrapp/common/migration/repository/SupportMigrationReconciliationRepository.java`
- `src/main/java/com/hyrrapp/common/migration/repository/SupportMigrationRecordRepository.java`
- `src/main/java/com/hyrrapp/common/migration/service/SupportDataMigrationService.java`
- `src/main/java/com/hyrrapp/common/migration/service/impl/SupportDataMigrationServiceImpl.java`
  - Methods: getCatalog, getDashboardSummary, getAllDefinitions, getDefinition, createDefinition, executeMigration, getBatches, getCheckpoint, getRecords, getAllReconciliations, triggerReconciliation, getAllCutovers, verifyCutoverReadiness, approveCutover
- `src/main/java/com/hyrrapp/config/SecurityConfig.java`
  - Methods: securityFilterChain, authenticationManager, passwordEncoder, csrfTokenRepository, corsConfigurationSource
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
