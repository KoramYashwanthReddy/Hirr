# Module 94 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/external-integration-webhooks-catalog.json`
```json
{
  "module": {
    "id": 94,
    "code": "MODULE-94",
    "name": "External Integration Service, Webhooks & Integration Contract Governance",
    "phase": 19,
    "phaseName": "Automation, Notifications & Integrations",
    "status": "ACTIVE",
    "version": "1.0.0"
  },
  "capabilities": {
    "integrationGovernance": {
      "enabled": true,
      "lifecycleStates": [
        "DRAFT",
        "ACTIVE",
        "SUSPENDED",
        "DEGRADED",
        "REVOKED",
        "ARCHIVED"
      ],
      "supportedIntegrationTypes": [
        "OUTBOUND_WEBHOOK",
        "INBOUND_WEBHOOK",
        "BIDIRECTIONAL"
      ],
      "tenantScopingEnforced": true,
      "secretLifecycle": {
        "hmacAlgorithm": "HmacSHA256",
        "signatureHeader": "X-HirrApp-Signature",
        "timestampHeader": "X-HirrApp-Timestamp",
        "replayWindowSeconds": 300,
        "maskSecretsInApi": true
      }
    },
    "webhookSubscriptions": {
      "endpointValidation": {
        "ssrfProtectionEnabled": true,
        "blockLoopback": true,
        "blockPrivateIpv4": true,
        "blockCloudMetadata": true,
        "allowHttpInDev": false,
        "enforceHttpsInProd": true
      },
      "rateLimiting": {
        "defaultRequestsPerMinute": 120,
        "concurrencyCeiling": 10
      }
    },
    "eventContracts": {
      "versioning": true,
      "supportedEventTypes": [
        "TICKET_CREATED",
        "TICKET_STATUS_CHANGED",
        "TICKET_PRIORITY_CHANGED",
        "TICKET_ASSIGNED",
        "TICKET_RESOLVED",
        "INCIDENT_DECLARED",
        "SLA_BREACH_WARNING",
        "AUTOMATION_ACTION_EXECUTED"
      ],
      "dataMinimization": true,
      "envelopeFormat": {
        "eventId": "UUID",
        "eventType": "String",
        "eventVersion": "String",
        "occurredAt": "ISO-8601",
        "correlationId": "String",
        "tenantId": "Long",
        "payload": "Object"
      }
    },
    "deliveryGovernance": {
      "module93Integration": true,
      "jobType": "WEBHOOK_OUTBOUND_DELIVERY",
      "retrySeparation": {
        "module94OwnsOutcomeClassification": true,
        "module93OwnsRetryScheduling": true
      },
      "statuses": [
        "QUEUED",
        "PROCESSING",
        "SUCCEEDED",
        "RETRY_WAIT",
        "FAILED",
        "CANCELLED"
      ]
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
- `src/main/resources/db/manual/V295_8__external_integration_service_webhooks_and_contract_governance.sql` (tables: support_external_integrations, support_webhook_subscriptions, support_webhook_deliveries, support_inbound_webhook_records, support_integration_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/integration/contract/EventContractRegistry.java`
  - Constants: REGISTRY = new ConcurrentHashMap<>()
  - Methods: register, isValidEventType, isSupported, getContract, getDefinition, getAllContracts, getAllDefinitions
- `src/main/java/com/hyrrapp/modules/support/integration/controller/ExternalIntegrationController.java`
  - Endpoints: /api/v1/support/integrations/api/v1/support/integrations, /api/v1/support/integrations, /api/v1/support/integrations/{id}, /api/v1/support/integrations/{id}/rotate-secret, /api/v1/support/integrations/{id}/revoke, /api/v1/support/integrations/{id}/subscriptions, /api/v1/support/integrations/subscriptions/{subscriptionId}, /api/v1/support/integrations/subscriptions/{subscriptionId}/pause, /api/v1/support/integrations/subscriptions/{subscriptionId}/resume, /api/v1/support/integrations/deliveries, /api/v1/support/integrations/deliveries/{deliveryId}, /api/v1/support/integrations/deliveries/{deliveryId}/replay, /api/v1/support/integrations/contracts, /api/v1/support/integrations/contracts/preview, /api/v1/support/integrations/{id}/inbound, /api/v1/support/integrations/{id}/inbound-records, /api/v1/support/integrations/dashboard
  - Methods: createIntegration, getIntegrations, getIntegrationById, updateIntegration, rotateSecret, revokeIntegration, createSubscription, getSubscriptionsByIntegration, getSubscriptionById, updateSubscription, pauseSubscription, resumeSubscription, deleteSubscription, getDeliveries, getDeliveryById, replayDelivery, getEventContracts, previewPayload, receiveInboundWebhook, getInboundRecords, getDashboard
- `src/main/java/com/hyrrapp/modules/support/integration/entity/ExternalIntegrationEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/modules/support/integration/entity/InboundWebhookRecordEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/modules/support/integration/entity/IntegrationAuditEventEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/modules/support/integration/entity/WebhookDeliveryEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/modules/support/integration/entity/WebhookSubscriptionEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/modules/support/integration/repository/ExternalIntegrationRepository.java`
- `src/main/java/com/hyrrapp/modules/support/integration/repository/InboundWebhookRecordRepository.java`
- `src/main/java/com/hyrrapp/modules/support/integration/repository/IntegrationAuditEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/integration/repository/WebhookDeliveryRepository.java`
- `src/main/java/com/hyrrapp/modules/support/integration/repository/WebhookSubscriptionRepository.java`
- `src/main/java/com/hyrrapp/modules/support/integration/security/SecretEncryptionUtil.java`
  - Constants: SECURE_RANDOM = new SecureRandom()
  - Methods: generateSecret, hashSecret, maskSecret
- `src/main/java/com/hyrrapp/modules/support/integration/security/WebhookEndpointValidator.java`
  - Constants: FORBIDDEN_HOSTS = Set.of(
            "localhost",
            "127.0.0.1",
            "::1",
            "0.0.0.0",
            "169.254.169.254", // AWS/GCP/Azure instance metadata
            "metadata.google.internal"
    )
  - Methods: validateEndpoint, validate
- `src/main/java/com/hyrrapp/modules/support/integration/security/WebhookHmacSigner.java`
  - Constants: HMAC_ALGORITHM = "HmacSHA256"; DEFAULT_REPLAY_WINDOW_SECONDS = 300L
  - Methods: computeSignature, computeSignature, isValidTimestamp, verifySignature, verifySignature
- `src/main/java/com/hyrrapp/modules/support/integration/service/impl/ExternalIntegrationServiceImpl.java`
  - Methods: createIntegration, updateIntegration, rotateSecret, revokeIntegration, getIntegrationById, getIntegrations
- `src/main/java/com/hyrrapp/modules/support/integration/service/impl/InboundWebhookServiceImpl.java`
  - Methods: processInboundWebhook, getInboundRecords
- `src/main/java/com/hyrrapp/modules/support/integration/service/impl/IntegrationDashboardServiceImpl.java`
  - Methods: getDashboardMetrics
- `src/main/java/com/hyrrapp/modules/support/integration/service/impl/WebhookDeliveryServiceImpl.java`
  - Constants: HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build()
  - Methods: publishDomainEvent, executeDelivery, replayDelivery, getDeliveryById, getDeliveries, previewPayload
- `src/main/java/com/hyrrapp/modules/support/integration/service/impl/WebhookSubscriptionServiceImpl.java`
  - Methods: createSubscription, updateSubscription, getSubscriptionById, getSubscriptionsByIntegrationId, pauseSubscription, resumeSubscription, deleteSubscription
