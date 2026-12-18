# Module 81 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/ai-support-service-catalog.json`
```json
{
  "$schema": "http://json-schema.org/draft-07/schema#",
  "module": {
    "id": 81,
    "phase": 17,
    "canonicalTitle": "AI Support Service, Model Integration & Privacy Controls",
    "description": "Enterprise-grade, provider-independent AI support integration platform providing controlled execution, privacy-policy evaluation, prompt safety, data minimization, audit logging, operational metrics, and administrative governance.",
    "migration": "V292_1__ai_support_service_model_integration_and_privacy_controls.sql"
  },
  "supportedProviders": [
    "OPENAI",
    "ANTHROPIC",
    "GEMINI",
    "MOCK_INTERNAL"
  ],
  "supportedOperationTypes": [
    "TICKET_CLASSIFICATION",
    "DUPLICATE_DETECTION",
    "KNOWLEDGE_SEARCH",
    "AGENT_REPLY_ASSIST",
    "CONVERSATION_SUMMARIZATION",
    "TROUBLESHOOTING_RECOMMENDATION",
    "DIAGNOSTIC_ANALYSIS",
    "CONNECTIVITY_PROBE"
  ],
  "dataClassifications": [
    "PUBLIC",
    "INTERNAL",
    "CONFIDENTIAL",
    "RESTRICTED"
  ],
  "privacyEnforcementModes": [
    "STRICT_FAIL_CLOSED",
    "REDACT_AND_ALLOW",
    "LOCAL_ONLY"
  ],
  "errorCategories": [
    "PROVIDER_TIMEOUT",
    "PROVIDER_AUTH_FAILURE",
    "PROVIDER_RATE_LIMITED",
    "PROVIDER_CONNECTIVITY_ERROR",
    "PRIVACY_POLICY_VIOLATION",
    "INPUT_VALIDATION_ERROR",
    "MALFORMED_RESPONSE",
    "CIRCUIT_OPEN",
    "SERVICE_DISABLED"
  ],
  "securityRoles": {
    "viewAiStatus": [
      "ROLE_SUPER_ADMIN",
      "ROLE_ADMIN",
      "ROLE_SUPPORT_ADMIN",
      "ROLE_SUPPORT_MANAGER",
      "ROLE_SUPPORT_LEAD",
      "ROLE_SUPPORT_AUDITOR",
      "ROLE_SUPPORT_QUALITY_AUDITOR"
    ],
    "manageAiConfig": [
      "ROLE_SUPER_ADMIN",
      "ROLE_ADMIN",
      "ROLE_SUPPORT_ADMIN",
      "ROLE_SUPPORT_MANAGER"
    ],
    "managePrivacyPolicy": [
      "ROLE_SUPER_ADMIN",
      "ROLE_ADMIN",
      "ROLE_SUPPORT_ADMIN"
    ],
    "runDiagnostics": [
      "ROLE_SUPER_ADMIN",
      "ROLE_ADMIN",
      "ROLE_SUPPORT_ADMIN",
      "ROLE_SUPPORT_MANAGER"
    ],
    "executeAiOperation": [
      "ROLE_SUPER_ADMIN",
      "ROLE_ADMIN",
      "ROLE_SUPPORT_ADMIN",
      "ROLE_SUPPORT_MANAGER",
      "ROLE_SUPPORT_LEAD",
      "ROLE_SUPPORT_AGENT",
      "ROLE_TECHNICAL_SUPPORT_SPECIALIST",
      "ROLE_BILLING_SUPPORT_SPECIALIST"
    ]
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V292_1__ai_support_service_model_integration_and_privacy_controls.sql` (tables: support_ai_provider_configs, support_ai_privacy_policies, support_ai_usage_records, support_ai_provider_health_logs, support_ai_audit_logs)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/ai/controller/AiConfigurationAdminController.java`
  - Endpoints: /api/v1/support/ai/admin/api/v1/support/ai/admin, /api/v1/support/ai/admin/providers, /api/v1/support/ai/admin/providers/{providerId}, /api/v1/support/ai/admin/providers/{providerId}/diagnostic, /api/v1/support/ai/admin/privacy-policies, /api/v1/support/ai/admin/privacy-policies/{policyCode}, /api/v1/support/ai/admin/usage, /api/v1/support/ai/admin/metrics
  - Methods: listProviderConfigs, getProviderConfig, updateProviderConfig, triggerDiagnostic, listPrivacyPolicies, getPrivacyPolicy, updatePrivacyPolicy, listUsageRecords, getWorkspaceMetrics
- `src/main/java/com/hyrrapp/modules/support/ai/controller/AiExecutionController.java`
  - Endpoints: /api/v1/support/ai/api/v1/support/ai, /api/v1/support/ai/execute
  - Methods: executeOperation
- `src/main/java/com/hyrrapp/modules/support/ai/entity/AiAuditLogEntity.java`
- `src/main/java/com/hyrrapp/modules/support/ai/entity/AiPrivacyPolicyEntity.java`
- `src/main/java/com/hyrrapp/modules/support/ai/entity/AiProviderConfigEntity.java`
- `src/main/java/com/hyrrapp/modules/support/ai/entity/AiProviderHealthLogEntity.java`
- `src/main/java/com/hyrrapp/modules/support/ai/entity/AiUsageRecordEntity.java`
- `src/main/java/com/hyrrapp/modules/support/ai/privacy/AiPrivacyEnforcementService.java`
  - Methods: evaluate, applyMinimization
- `src/main/java/com/hyrrapp/modules/support/ai/privacy/DataMinimizationSanitizer.java`
  - Constants: EMAIL_PATTERN = Pattern.compile("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b"); PHONE_PATTERN = Pattern.compile("\\b(\\+\\d{1,3}[- ]?)?\\(?\\d{3}\\)?[-. ]?\\d{3}[-. ]?\\d{4}\\b"); CREDIT_CARD_PATTERN = Pattern.compile("\\b(?:\\d[ -]*?){13,16}\\b"); JWT_PATTERN = Pattern.compile("ey[A-Za-z0-9_-]+\\.[A-Za-z0-9._-]+\\.[A-Za-z0-9_-]+"); API_KEY_PATTERN = Pattern.compile("(?i)(api[_-]?key|secret|token|bearer)\\s*[:=]\\s*['\"]?([a-zA-Z0-9_\\-]{16,})['\"]?"); IPV4_PATTERN = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b")
  - Methods: sanitize
- `src/main/java/com/hyrrapp/modules/support/ai/privacy/PrivacyEvaluationResult.java`
- `src/main/java/com/hyrrapp/modules/support/ai/provider/AiModelProvider.java`
- `src/main/java/com/hyrrapp/modules/support/ai/provider/AiProviderRegistry.java`
  - Methods: getProvider, resolveActiveProvider, getAllProviders
- `src/main/java/com/hyrrapp/modules/support/ai/provider/AiRawRequest.java`
- `src/main/java/com/hyrrapp/modules/support/ai/provider/AiRawResponse.java`
- `src/main/java/com/hyrrapp/modules/support/ai/provider/impl/MockInternalAiProvider.java`
  - Constants: PROVIDER_ID = "MOCK_INTERNAL"; DEFAULT_MODEL = "hirr-mock-v1"
  - Methods: getProviderId, getDefaultModelIdentifier, isAvailable, execute, probeConnectivity
- `src/main/java/com/hyrrapp/modules/support/ai/provider/impl/OpenAiModelProvider.java`
  - Constants: PROVIDER_ID = "OPENAI"; DEFAULT_MODEL = "gpt-4o"
  - Methods: getProviderId, getDefaultModelIdentifier, isAvailable, execute, probeConnectivity
- `src/main/java/com/hyrrapp/modules/support/ai/repository/AiAuditLogRepository.java`
- `src/main/java/com/hyrrapp/modules/support/ai/repository/AiPrivacyPolicyRepository.java`
- `src/main/java/com/hyrrapp/modules/support/ai/repository/AiProviderConfigRepository.java`
- `src/main/java/com/hyrrapp/modules/support/ai/repository/AiProviderHealthLogRepository.java`
- `src/main/java/com/hyrrapp/modules/support/ai/repository/AiUsageRecordRepository.java`
- `src/main/java/com/hyrrapp/modules/support/ai/service/AiConfigurationAdminService.java`
- `src/main/java/com/hyrrapp/modules/support/ai/service/AiSupportService.java`
- `src/main/java/com/hyrrapp/modules/support/ai/service/impl/AiConfigurationAdminServiceImpl.java`
  - Methods: listProviderConfigs, getProviderConfig, updateProviderConfig, triggerDiagnostic, listPrivacyPolicies, getPrivacyPolicy, updatePrivacyPolicy, listUsageRecords, getWorkspaceMetrics
- `src/main/java/com/hyrrapp/modules/support/ai/service/impl/AiSupportServiceImpl.java`
  - Methods: executeOperation
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
