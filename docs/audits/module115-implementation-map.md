# Module 115 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/deployment-safety-rollback-release-governance-catalog.json`
```json
{
  "module": "MODULE_115_DEPLOYMENT_SAFETY_ROLLBACK_RELEASE_GOVERNANCE",
  "phase": "PHASE_24_PRODUCTION_DEPLOYMENT_RELEASE_GOVERNANCE_OPERATIONAL_READINESS",
  "title": "Deployment Safety, Rollback Procedures & Release Governance",
  "version": "1.0.0",
  "domains": [
    {
      "domainKey": "RELEASE_DEFINITION_PLANNING",
      "name": "Release Definition & Version Provenance Planning",
      "description": "Manages authoritative release definitions, SemVer tracking, commit SHA bindings, build provenance, and immutable artifact digest records."
    },
    {
      "domainKey": "PRE_DEPLOYMENT_READINESS_GATE",
      "name": "Pre-Deployment Readiness & Quality Gate Evaluation",
      "description": "Evaluates automated pre-deployment quality gates, unit/integration test results, contract backward compatibility, and database expand-and-contract compatibility."
    },
    {
      "domainKey": "DEPLOYMENT_AUTHORIZATION_ENGINE",
      "name": "Deployment Authorization & Two-Person Approval Engine",
      "description": "Enforces environment-specific approval policies, two-person separation of duties for production promotion, and automatic invalidation upon artifact mutation."
    },
    {
      "domainKey": "DEPLOYMENT_EXECUTION_ORCHESTRATION",
      "name": "Deployment Execution Tracking & Orchestration",
      "description": "Coordinates and tracks deployment executions across development, staging, and production with execution idempotency and bounded timeout protection."
    },
    {
      "domainKey": "POST_DEPLOYMENT_HEALTH_VERIFICATION",
      "name": "Post-Deployment Health Verification & Smoke Testing",
      "description": "Executes decoupled actuator health probes (liveness, readiness), automated non-destructive smoke tests, and independent running application version verification."
    },
    {
      "domainKey": "ROLLBACK_ELIGIBILITY_AND_EXECUTION",
      "name": "Rollback Eligibility Assessment & Recovery Orchestration",
      "description": "Decouples application rollback from database recovery, evaluates schema compatibility with prior binaries, and orchestrates atomic rollback to known-good releases."
    },
    {
      "domainKey": "SRE_RELEASE_GOVERNANCE_CONSOLE",
      "name": "SRE Release Governance & Operational Console",
      "description": "Provides an operational console for SREs and release engineers to track releases, review readiness evaluations, approve production changes, and trigger rollbacks."
    }
  ],
  "invariants": [
    {
      "id": "INV-REL-01",
      "name": "Authoritative Release Definition & Version Provenance",
      "description": "All software releases must have an authoritative, immutable release record binding SemVer version, commit SHA, and verified build artifact digest."
    },
    {
      "id": "INV-REL-02",
      "name": "Immutable Build Digest & Artifact Integrity",
      "description": "The artifact deployed to staging and production must match the exact cryptographic digest (SHA-256) produced by the verified build pipeline."
    },
    {
      "id": "INV-REL-03",
      "name": "Pre-Deployment Readiness & Gate Evaluation",
      "description": "Releases must satisfy all pre-deployment quality gates, contract testing compatibility, and database expand-and-contract checks prior to deployment authorization."
    },
    {
      "id": "INV-REL-04",
      "name": "Two-Person Production Authorization Gate",
      "description": "Production deployments require distinct initiator and approver identities; single-actor approval or self-approval is strictly prevented."
    },
    {
      "id": "INV-REL-05",
      "name": "Post-Deployment Health Verification & Smoke Testing",
      "description": "Deployments must not be marked successful without verified health probe responses (liveness, readiness) and non-destructive smoke test validation."
    },
    {
      "id": "INV-REL-06",
      "name": "Safe Application Rollback with Database Compatibility Check",
      "description": "Application rollbacks must verify that the current database schema remains backward-compatible with the restored binary before initiating rollback."
    },
    {
      "id": "INV-REL-07",
      "name": "Auditor Zero-Mutation Guard",
      "description": "Auditor roles have read-only visibility into releases, deployment executions, health metrics, and audit logs; all mutation, approval, deployment, or rollback actions are denied."
    },
    {
      "id": "INV-REL-08",
      "name": "Comprehensive Release Audit Trail & Execution History",
      "description": "All release definitions, approval decisions, deployment executions, and rollback actions must be permanently retained in immutable audit logs."
    }
  ],
  "supportedEnvironments": [
    "DEVELOPMENT",
    "STAGING",
    "PRODUCTION"
  ],
  "deploymentStrategies": [
    "ROLLING",
    "BLUE_GREEN",
    "CANARY",
    "SINGLE_INSTANCE"
  ],
  "readinessGateChecklist": [
    "BUILD_ARTIFACT_DIGEST_VERIFIED",
    "UNIT_AND_INTEGRATION_TESTS_PASSED",
    "API_EVENT_CONTRACTS_COMPATIBLE",
    "DATABASE_SCHEMA_EXPAND_CONTRACT_VERIFIED",
    "ENVIRONMENT_CONFIGURATION_VALIDATED"
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_29__deployment_safety_rollback_release_governance.sql` (tables: support_release_definitions, support_release_deployments, support_release_rollbacks, support_release_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/common/release/controller/SupportReleaseGovernanceController.java`
  - Endpoints: /api/v1/support/release-governance/api/v1/support/release-governance, /api/v1/support/release-governance/catalog, /api/v1/support/release-governance/dashboard/summary, /api/v1/support/release-governance/releases, /api/v1/support/release-governance/releases/{releaseId}, /api/v1/support/release-governance/releases/{releaseId}/evaluate-readiness, /api/v1/support/release-governance/releases/{releaseId}/approve, /api/v1/support/release-governance/releases/{releaseId}/deploy, /api/v1/support/release-governance/releases/{releaseId}/deployments, /api/v1/support/release-governance/releases/{releaseId}/assess-rollback, /api/v1/support/release-governance/releases/{releaseId}/rollback, /api/v1/support/release-governance/releases/{releaseId}/rollbacks, /api/v1/support/release-governance/audit-events
  - Methods: getCatalog, getDashboardSummary, getAllReleases, getRelease, createRelease, evaluateReadiness, approveRelease, executeDeployment, getDeployments, assessRollbackEligibility, executeRollback, getRollbacks, getAuditEvents
- `src/main/java/com/hyrrapp/common/release/entity/SupportReleaseAuditEventEntity.java`
  - Methods: prePersist
- `src/main/java/com/hyrrapp/common/release/entity/SupportReleaseDefinitionEntity.java`
  - Methods: getVersion, setVersion, getBuildArtifactDigest, setBuildArtifactDigest, isAutomatedTestsPassed, isContractCompatible, isDbMigrationCompatible, setDbMigrationCompatible, isRollbackEligible, prePersist, preUpdate
- `src/main/java/com/hyrrapp/common/release/entity/SupportReleaseDeploymentEntity.java`
  - Methods: prePersist
- `src/main/java/com/hyrrapp/common/release/entity/SupportReleaseRollbackEntity.java`
  - Methods: prePersist
- `src/main/java/com/hyrrapp/common/release/repository/SupportReleaseAuditRepository.java`
- `src/main/java/com/hyrrapp/common/release/repository/SupportReleaseDefinitionRepository.java`
- `src/main/java/com/hyrrapp/common/release/repository/SupportReleaseDeploymentRepository.java`
- `src/main/java/com/hyrrapp/common/release/repository/SupportReleaseRollbackRepository.java`
- `src/main/java/com/hyrrapp/common/release/service/SupportReleaseGovernanceService.java`
- `src/main/java/com/hyrrapp/common/release/service/impl/SupportReleaseGovernanceServiceImpl.java`
  - Constants: SEMVER_PATTERN = Pattern.compile("^[0-9]+\\.[0-9]+\\.[0-9]+(-[0-9A-Za-z.-]+)?(\\+[0-9A-Za-z.-]+)?$"); SHA256_DIGEST_PATTERN = Pattern.compile("^sha256:[a-fA-F0-9]{64}$"); COMMIT_SHA_PATTERN = Pattern.compile("^[0-9a-fA-F]{7,40}$")
  - Methods: getCatalog, getDashboardSummary, getAllReleases, getRelease, createRelease, evaluateReadiness, approveRelease, executeDeployment, getDeployments, assessRollbackEligibility, executeRollback, getRollbacks, getAuditEvents, getAllAuditEvents
- `src/main/java/com/hyrrapp/config/SecurityConfig.java`
  - Methods: securityFilterChain, authenticationManager, passwordEncoder, csrfTokenRepository, corsConfigurationSource
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
