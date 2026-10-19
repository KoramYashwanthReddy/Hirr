# Module 2 to Module 3 Implementation Handoff

## 1. Handoff Scope
**Incoming Module**: Module 3 — Company Verification Database Models & PostgreSQL Migrations.
**From**: Module 2 — Verification Workflow State Machine & Stage Configuration.

## 2. Implemented Baseline Architecture Available for Reuse
Module 2 has established the authoritative workflow foundations, schema additions, and services. The Module 3 engineering team does **not** need to re-implement or duplicate:

### 2.1. Entities & Repositories
- [VerificationWorkflowDefinition.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/VerificationWorkflowDefinition.java)
- [VerificationWorkflowVersion.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/VerificationWorkflowVersion.java)
- [VerificationWorkflowStageDefinition.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/VerificationWorkflowStageDefinition.java)
- [CompanyVerificationCase.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/CompanyVerificationCase.java) (with `workflowVersionId`)
- [VerificationStage.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/entity/VerificationStage.java) (with `stageKey`, `stageName`, `isMandatory`, `isApplicable`, `stageData`)
- [VerificationWorkflowDefinitionRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/repository/VerificationWorkflowDefinitionRepository.java)
- [VerificationWorkflowVersionRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/repository/VerificationWorkflowVersionRepository.java)
- [VerificationWorkflowStageDefinitionRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/repository/VerificationWorkflowStageDefinitionRepository.java)

### 2.2. Database Tables & Columns Active in PostgreSQL
- `verification_workflow_definitions`
- `verification_workflow_versions`
- `verification_workflow_stage_definitions`
- `company_verification_cases.workflow_version_id`
- `verification_stages.stage_key`
- `verification_stages.stage_name`
- `verification_stages.is_mandatory`
- `verification_stages.is_applicable`
- `verification_stages.applicability_reason`
- `verification_stages.stage_data`

### 2.3. Authoritative Workflow & State Machine Services
- [VerificationWorkflowConfigService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/VerificationWorkflowConfigService.java)
- [VerificationStateMachineService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/VerificationStateMachineService.java)

## 3. Specific Tasks for Module 3
Module 3 should focus on:
1. **Dedicated Flyway/Liquibase Migration Versioning**:
   - Consolidate Module 1 and Module 2 schema alters into immutable versioned migration scripts (e.g., `V2__company_verification_core.sql`, `V3__verification_workflow_engine.sql`).
2. **PostgreSQL Specific Data Types & Optimizations**:
   - Assess converting `stage_data TEXT` to `JSONB` with GIN indexing (`CREATE INDEX idx_vs_stage_data ON verification_stages USING GIN (stage_data jsonb_path_ops);`) if deep querying into stage payload fields is required.
   - Implement partitioning strategies for `verification_audit_logs` if historical high-throughput compliance audits exceed millions of rows.
3. **Database Constraints & Triggers**:
   - Add database-level check constraints verifying stage type and status enum values match application layer constants.
4. **Data Seed Verification**:
   - Verify that test and production profiles initialize the default `STANDARD_COMPANY_VERIFICATION` v1 release cleanly on empty databases without manual intervention.
