# Module 95 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/automation-monitoring-catalog.json`
```json
{
  "module": {
    "id": 95,
    "code": "MODULE-95",
    "name": "Automation Monitoring, Execution History & Failure Investigation",
    "phase": 19,
    "phaseName": "Automation, Notifications & Integrations",
    "status": "ACTIVE",
    "version": "1.0.0"
  },
  "capabilities": {
    "unifiedMonitoring": {
      "enabled": true,
      "supportedSources": [
        "WORKFLOW_AUTOMATION",
        "BACKGROUND_JOB",
        "NOTIFICATION_DELIVERY",
        "WEBHOOK_DELIVERY"
      ],
      "normalizedStatuses": [
        "PENDING",
        "RUNNING",
        "SUCCEEDED",
        "RETRYING",
        "FAILED",
        "CANCELLED",
        "DEAD_LETTERED",
        "UNKNOWN"
      ],
      "crossModuleCorrelationEnabled": true,
      "timelineReconstructionEnabled": true
    },
    "failureInvestigation": {
      "enabled": true,
      "lifecycleStates": [
        "OPEN",
        "INVESTIGATING",
        "MITIGATION_IN_PROGRESS",
        "RESOLVED",
        "CLOSED",
        "REOPENED"
      ],
      "severities": [
        "LOW",
        "MEDIUM",
        "HIGH",
        "CRITICAL"
      ],
      "failureTaxonomy": [
        "VALIDATION_FAILURE",
        "AUTHORIZATION_FAILURE",
        "CONFIGURATION_FAILURE",
        "BUSINESS_RULE_FAILURE",
        "TRANSIENT_NETWORK_FAILURE",
        "REMOTE_SERVICE_FAILURE",
        "RATE_LIMITED",
        "TIMEOUT",
        "DATABASE_FAILURE",
        "SERIALIZATION_FAILURE",
        "CONTRACT_MISMATCH",
        "IDEMPOTENCY_CONFLICT",
        "RESOURCE_LIMIT",
        "UNKNOWN_FAILURE"
      ],
      "appendOnlyNotes": true
    },
    "delegatedRecovery": {
      "enabled": true,
      "backgroundJobRequeue": true,
      "webhookDeliveryReplay": true,
      "delegationContractEnforced": true,
      "noDirectSourceMutation": true
    },
    "security": {
      "tenantScopingEnforced": true,
      "auditorZeroMutationGuard": true,
      "diagnosticDataRedaction": true,
      "auditTrailPersisted": true
    }
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_9__automation_monitoring_execution_history_and_failure_investigation.sql` (tables: support_automation_investigations, support_investigation_notes, support_investigation_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/monitoring/adapter/AutomationSourceAdapter.java`
- `src/main/java/com/hyrrapp/modules/support/monitoring/adapter/BackgroundJobSourceAdapter.java`
  - Methods: getSource, findExecutions, findExecutionById, getTimelineEvents, supportsRecovery, executeRecovery
- `src/main/java/com/hyrrapp/modules/support/monitoring/adapter/NotificationDeliverySourceAdapter.java`
  - Methods: getSource, findExecutions, findExecutionById, getTimelineEvents, supportsRecovery, executeRecovery
- `src/main/java/com/hyrrapp/modules/support/monitoring/adapter/WebhookDeliverySourceAdapter.java`
  - Methods: getSource, findExecutions, findExecutionById, getTimelineEvents, supportsRecovery, executeRecovery
- `src/main/java/com/hyrrapp/modules/support/monitoring/adapter/WorkflowAutomationSourceAdapter.java`
  - Methods: getSource, findExecutions, findExecutionById, getTimelineEvents, supportsRecovery, executeRecovery
- `src/main/java/com/hyrrapp/modules/support/monitoring/controller/AutomationMonitoringController.java`
  - Endpoints: /api/v1/support/monitoring/api/v1/support/monitoring, /api/v1/support/monitoring/dashboard, /api/v1/support/monitoring/executions, /api/v1/support/monitoring/executions/{source}/{id}, /api/v1/support/monitoring/timeline, /api/v1/support/monitoring/investigations, /api/v1/support/monitoring/investigations/{id}, /api/v1/support/monitoring/investigations/{id}/notes, /api/v1/support/monitoring/investigations/{id}/resolve, /api/v1/support/monitoring/investigations/{id}/reopen, /api/v1/support/monitoring/recovery
  - Methods: getDashboardMetrics, getUnifiedExecutions, getExecutionById, getExecutionTimeline, createInvestigation, getInvestigations, getInvestigationById, updateInvestigation, addNote, resolveInvestigation, reopenInvestigation, executeRecovery
- `src/main/java/com/hyrrapp/modules/support/monitoring/entity/AutomationInvestigationEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/modules/support/monitoring/entity/InvestigationAuditEventEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/modules/support/monitoring/entity/InvestigationNoteEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/modules/support/monitoring/repository/AutomationInvestigationRepository.java`
- `src/main/java/com/hyrrapp/modules/support/monitoring/repository/InvestigationAuditEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/monitoring/repository/InvestigationNoteRepository.java`
- `src/main/java/com/hyrrapp/modules/support/monitoring/service/impl/AutomationMonitoringServiceImpl.java`
  - Methods: getDashboardMetrics, getUnifiedExecutions, getExecutionById, getExecutionTimeline
- `src/main/java/com/hyrrapp/modules/support/monitoring/service/impl/DelegatedRecoveryServiceImpl.java`
  - Methods: executeRecovery
- `src/main/java/com/hyrrapp/modules/support/monitoring/service/impl/FailureInvestigationServiceImpl.java`
  - Methods: createInvestigation, getInvestigationById, getInvestigations, updateInvestigation, addNote, resolveInvestigation, reopenInvestigation
