# Module 93 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/background-job-processing-catalog.json`
```json
{
  "module": {
    "id": 93,
    "code": "MODULE-93",
    "name": "Background Job Processing, Retry Policies, Idempotency & Failure Recovery",
    "phase": 19,
    "phaseName": "Automation, Notifications & Integrations",
    "status": "ACTIVE",
    "version": "1.0.0"
  },
  "capabilities": {
    "jobLifecycle": {
      "enabled": true,
      "lifecycleStates": [
        "QUEUED",
        "SCHEDULED",
        "PROCESSING",
        "RETRY_WAIT",
        "SUCCEEDED",
        "FAILED",
        "DEAD_LETTERED",
        "CANCELLED"
      ],
      "durablePersistence": true,
      "executionLeases": {
        "enabled": true,
        "defaultLeaseDurationSeconds": 60,
        "staleLeaseRecoveryEnabled": true
      }
    },
    "jobTypeRegistry": {
      "strictRegistrationEnforced": true,
      "arbitraryExecutionBlocked": true,
      "registeredJobTypes": [
        "NOTIFICATION_DELIVERY_DISPATCH",
        "SUPPORT_TICKET_SLA_BREACH_CHECK",
        "SUPPORT_AUTOMATION_ASYNC_ACTION",
        "SUPPORT_DATA_CLEANUP_MAINTENANCE"
      ]
    },
    "retryPolicies": {
      "boundedExponentialBackoff": true,
      "jitterEnabled": true,
      "maxAttemptsCeiling": 10,
      "maxDelaySecondsCeiling": 86400,
      "retryableErrorCategories": [
        "TIMEOUT",
        "PROVIDER_UNAVAILABLE",
        "CONNECTION_RESET",
        "RATE_LIMITED",
        "DATABASE_CONNECTIVITY"
      ],
      "terminalErrorCategories": [
        "INVALID_PAYLOAD",
        "UNSUPPORTED_JOB_TYPE",
        "INVALID_RECIPIENT",
        "AUTHORIZATION_FAILURE",
        "POLICY_SUPPRESSED",
        "MISSING_ENTITY"
      ]
    },
    "idempotency": {
      "scope": [
        "job_type",
        "tenant_id",
        "idempotency_key"
      ],
      "atomicDatabaseConstraint": true,
      "payloadFingerprintValidation": true,
      "conflictingPayloadRejected": true
    },
    "failureRecovery": {
      "restartRecoveryEnabled": true,
      "staleLeaseReclamation": true,
      "deadLetterQueueing": true,
      "manualReplayAudited": true,
      "safeCancellation": true
    },
    "security": {
      "auditorZeroMutationGuard": true,
      "tenantIsolation": true,
      "roles": {
        "admin": [
          "ROLE_SUPER_ADMIN",
          "ROLE_ADMIN",
          "ROLE_SUPPORT_ADMIN"
        ],
        "manager": [
          "ROLE_SUPPORT_MANAGER",
          "ROLE_SUPPORT_TEAM_LEAD"
        ],
        "agent": [
          "ROLE_SUPPORT_AGENT",
          "ROLE_AGENT"
        ],
        "auditor": [
          "ROLE_SUPPORT_AUDITOR",
          "ROLE_SUPPORT_QUALITY_AUDITOR"
        ],
        "user": [
          "ROLE_USER",
          "ROLE_CUSTOMER"
        ]
      }
    }
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_7__background_job_processing_retry_policies_idempotency_and_failure_recovery.sql` (tables: support_background_jobs, support_job_retry_policies, support_job_execution_history, support_job_dead_letter, support_job_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/job/controller/SupportJobOperationsController.java`
  - Endpoints: /api/v1/support/jobs/api/v1/support/jobs, /api/v1/support/jobs, /api/v1/support/jobs/{jobId}, /api/v1/support/jobs/enqueue, /api/v1/support/jobs/{jobId}/cancel, /api/v1/support/jobs/dead-letter, /api/v1/support/jobs/dead-letter/{jobId}/requeue, /api/v1/support/jobs/retry-policies, /api/v1/support/jobs/retry-policies/{policyId}, /api/v1/support/jobs/types, /api/v1/support/jobs/dashboard, /api/v1/support/jobs/recover-stale
  - Methods: getJobs, getJobById, enqueueJob, cancelJob, getDeadLetterJobs, requeueJob, getRetryPolicies, createRetryPolicy, updateRetryPolicy, getJobTypes, getDashboardMetrics, recoverStaleLeases
- `src/main/java/com/hyrrapp/modules/support/job/entity/BackgroundJobEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/modules/support/job/entity/JobAuditEventEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/modules/support/job/entity/JobDeadLetterEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/modules/support/job/entity/JobExecutionHistoryEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/modules/support/job/entity/JobRetryPolicyEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/modules/support/job/registry/JobTypeRegistry.java`
  - Methods: isRegistered, getDefinition, getHandler, getAllDefinitions
- `src/main/java/com/hyrrapp/modules/support/job/registry/NotificationDeliveryJobHandler.java`
  - Methods: getSupportedJobType, execute
- `src/main/java/com/hyrrapp/modules/support/job/repository/BackgroundJobRepository.java`
- `src/main/java/com/hyrrapp/modules/support/job/repository/JobAuditEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/job/repository/JobDeadLetterRepository.java`
- `src/main/java/com/hyrrapp/modules/support/job/repository/JobExecutionHistoryRepository.java`
- `src/main/java/com/hyrrapp/modules/support/job/repository/JobRetryPolicyRepository.java`
- `src/main/java/com/hyrrapp/modules/support/job/service/RetryPolicyEngine.java`
  - Constants: DEFAULT_RETRYABLE_CATEGORIES = Set.of(
            "TIMEOUT",
            "PROVIDER_UNAVAILABLE",
            "CONNECTION_RESET",
            "RATE_LIMITED",
            "DATABASE_CONNECTIVITY"
    ); DEFAULT_TERMINAL_CATEGORIES = Set.of(
            "INVALID_PAYLOAD",
            "UNSUPPORTED_JOB_TYPE",
            "INVALID_RECIPIENT",
            "AUTHORIZATION_FAILURE",
            "POLICY_SUPPRESSED",
            "MISSING_ENTITY"
    )
  - Methods: isRetryable, calculateBackoffDelay
