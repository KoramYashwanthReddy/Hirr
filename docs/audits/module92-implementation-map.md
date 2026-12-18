# Module 92 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/notification-service-delivery-governance-catalog.json`
```json
{
  "module": {
    "id": 92,
    "code": "MODULE-92",
    "name": "Notification Service, Templates, Preferences & Delivery Governance",
    "phase": 19,
    "phaseName": "Automation, Notifications & Integrations",
    "status": "ACTIVE",
    "version": "1.0.0"
  },
  "capabilities": {
    "templateGovernance": {
      "enabled": true,
      "lifecycleStates": [
        "DRAFT",
        "VALIDATED",
        "PUBLISHED",
        "RETIRED"
      ],
      "immutableVersionedPublication": true,
      "safeRendering": {
        "htmlEscaping": true,
        "scriptTagStripping": true,
        "forbiddenSchemes": [
          "javascript:",
          "data:",
          "vbscript:"
        ],
        "arbitraryExecutionBlocked": true
      },
      "allowlistedVariables": [
        "ticketReference",
        "recipientName",
        "ticketSubject",
        "ticketStatus",
        "ticketPriority",
        "queueName",
        "actionUrl",
        "companyId",
        "assignedAgentName",
        "timestamp",
        "slaBreachTime"
      ]
    },
    "supportedChannels": [
      "IN_APP",
      "EMAIL",
      "MULTI_CHANNEL"
    ],
    "notificationCategories": [
      "TICKET_LIFECYCLE",
      "AUTOMATION_DISPATCH",
      "SLA_BREACH",
      "AGENT_ASSIGNMENT",
      "INCIDENT_UPDATE",
      "SECURITY_COMPLIANCE",
      "SYSTEM_ALERT"
    ],
    "preferenceGovernance": {
      "channelPreferencesEnabled": true,
      "quietHoursEnabled": true,
      "timezoneAware": true,
      "mandatoryOverrideCategories": [
        "SECURITY_COMPLIANCE",
        "SYSTEM_ALERT"
      ]
    },
    "deliveryGovernance": {
      "trackingEnabled": true,
      "deliveryStatuses": [
        "PENDING",
        "DELIVERED",
        "FAILED",
        "SUPPRESSED"
      ],
      "failureCategories": [
        "NONE",
        "TIMEOUT",
        "PROVIDER_UNAVAILABLE",
        "INVALID_RECIPIENT",
        "POLICY_SUPPRESSED",
        "QUIET_HOURS_SUPPRESSED"
      ],
      "safeFailureSummaries": true,
      "correlationIdPreserved": true
    },
    "security": {
      "auditorZeroMutationGuard": true,
      "tenantCompanyIsolation": true,
      "recipientOwnershipEnforced": true,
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
- `src/main/resources/db/manual/V295_6__notification_service_templates_preferences_and_delivery_governance.sql` (tables: support_notification_templates, support_notification_template_versions, support_notification_preferences, support_notification_policies, support_notification_records, support_notification_deliveries, support_notification_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/notification/controller/NotificationGovernanceController.java`
  - Endpoints: /api/v1/support/notifications/api/v1/support/notifications, /api/v1/support/notifications/templates, /api/v1/support/notifications/templates/{templateId}, /api/v1/support/notifications/templates/{templateId}/publish, /api/v1/support/notifications/templates/preview, /api/v1/support/notifications/preferences, /api/v1/support/notifications/policies, /api/v1/support/notifications/dispatch, /api/v1/support/notifications/deliveries, /api/v1/support/notifications/inbox, /api/v1/support/notifications/inbox/unread-count, /api/v1/support/notifications/inbox/{recordId}/read, /api/v1/support/notifications/inbox/read-all, /api/v1/support/notifications/dashboard
  - Methods: getTemplates, getTemplateById, createTemplate, updateTemplate, publishTemplate, previewTemplate, getPreferences, updatePreference, getPolicies, dispatchNotification, getDeliveries, getInbox, getUnreadCount, markAsRead, markAllAsRead, getDashboardMetrics
- `src/main/java/com/hyrrapp/modules/support/notification/entity/NotificationAuditEventEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/modules/support/notification/entity/NotificationDeliveryEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/modules/support/notification/entity/NotificationPolicyEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/modules/support/notification/entity/NotificationPreferenceEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/modules/support/notification/entity/NotificationRecordEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/modules/support/notification/entity/NotificationTemplateEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/modules/support/notification/entity/NotificationTemplateVersionEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/modules/support/notification/repository/NotificationAuditEventRepository.java`
- `src/main/java/com/hyrrapp/modules/support/notification/repository/NotificationDeliveryRepository.java`
- `src/main/java/com/hyrrapp/modules/support/notification/repository/NotificationPolicyRepository.java`
- `src/main/java/com/hyrrapp/modules/support/notification/repository/NotificationPreferenceRepository.java`
- `src/main/java/com/hyrrapp/modules/support/notification/repository/NotificationRecordRepository.java`
- `src/main/java/com/hyrrapp/modules/support/notification/repository/NotificationTemplateRepository.java`
- `src/main/java/com/hyrrapp/modules/support/notification/repository/NotificationTemplateVersionRepository.java`
- `src/main/java/com/hyrrapp/modules/support/notification/service/TemplateRenderingEngine.java`
  - Constants: VARIABLE_PATTERN = Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_]+)\\s*\\}\\}"); SCRIPT_TAG_PATTERN = Pattern.compile("(?i)<script.*?>.*?</script.*?>", Pattern.DOTALL); DANGEROUS_SCHEMES = Pattern.compile("(?i)(javascript:|data:|vbscript:)[^\\s]*"); DEFAULT_ALLOWLISTED_VARIABLES = Set.of(
            "ticketReference",
            "recipientName",
            "ticketSubject",
            "ticketStatus",
            "ticketPriority",
            "queueName",
            "actionUrl",
            "companyId",
            "assignedAgentName",
            "timestamp",
            "slaBreachTime"
    )
  - Methods: render, extractVariableNames, validateVariables, sanitizeText, escapeHtml
