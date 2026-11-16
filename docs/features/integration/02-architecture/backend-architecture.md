# integration backend architecture

Controllers:

- src/main/java/com/hyrrapp/modules/integration/ai/OpenAiScreeningController.java
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java
- src/main/java/com/hyrrapp/modules/integration/apikey/controller/PlatformApiKeyController.java
- src/main/java/com/hyrrapp/modules/integration/communication/IntegrationCommunicationController.java
- src/main/java/com/hyrrapp/modules/integration/consent/controller/IntegrationConsentController.java
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationAdapterController.java
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationReadinessController.java
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationWizardController.java
- src/main/java/com/hyrrapp/modules/integration/docs/controller/IntegrationDeveloperPortalController.java
- src/main/java/com/hyrrapp/modules/integration/environment/controller/IntegrationEnvironmentConfigController.java
- src/main/java/com/hyrrapp/modules/integration/environment/controller/IntegrationEnvironmentController.java
- src/main/java/com/hyrrapp/modules/integration/environment/controller/IntegrationPromotionController.java
- src/main/java/com/hyrrapp/modules/integration/governance/controller/IntegrationGovernanceController.java
- src/main/java/com/hyrrapp/modules/integration/health/controller/IntegrationHealthController.java
- src/main/java/com/hyrrapp/modules/integration/imports/controller/ImportHistoryController.java
- src/main/java/com/hyrrapp/modules/integration/logs/controller/IntegrationActivityExplorerController.java
- src/main/java/com/hyrrapp/modules/integration/oauth/controller/IntegrationOAuthController.java
- src/main/java/com/hyrrapp/modules/integration/permission/controller/IntegrationPermissionController.java
- src/main/java/com/hyrrapp/modules/integration/productivity/SlackProductivityController.java
- src/main/java/com/hyrrapp/modules/integration/sync/controller/SynchronizationController.java
- src/main/java/com/hyrrapp/modules/integration/vault/controller/IntegrationCredentialVaultController.java
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationChangeApprovalController.java
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationVersionController.java
- src/main/java/com/hyrrapp/modules/integration/webhook/inbound/controller/InboundWebhookController.java

Services:

- src/main/java/com/hyrrapp/modules/integration/alerts/service/IntegrationAlertEvaluationService.java
- src/main/java/com/hyrrapp/modules/integration/alerts/service/IntegrationAlertService.java
- src/main/java/com/hyrrapp/modules/integration/analytics/service/IntegrationAnalyticsService.java
- src/main/java/com/hyrrapp/modules/integration/apikey/service/PlatformApiKeyService.java
- src/main/java/com/hyrrapp/modules/integration/communication/IntegrationDeliveryService.java
- src/main/java/com/hyrrapp/modules/integration/consent/service/IntegrationConsentService.java
- src/main/java/com/hyrrapp/modules/integration/docs/service/IntegrationApiCatalogService.java
- src/main/java/com/hyrrapp/modules/integration/docs/service/IntegrationApiExplorerService.java
- src/main/java/com/hyrrapp/modules/integration/docs/service/WebhookDeveloperDocService.java
- src/main/java/com/hyrrapp/modules/integration/environment/service/IntegrationConfigAuditService.java
- src/main/java/com/hyrrapp/modules/integration/environment/service/IntegrationConfigComparisonService.java
- src/main/java/com/hyrrapp/modules/integration/environment/service/IntegrationConfigPromotionService.java
- src/main/java/com/hyrrapp/modules/integration/environment/service/IntegrationEnvironmentConfigService.java
- src/main/java/com/hyrrapp/modules/integration/environment/service/IntegrationEnvironmentHealthService.java
- src/main/java/com/hyrrapp/modules/integration/environment/service/IntegrationEnvironmentService.java
- src/main/java/com/hyrrapp/modules/integration/governance/service/IntegrationAuditIntegrityService.java
- src/main/java/com/hyrrapp/modules/integration/governance/service/IntegrationCompliancePolicyService.java
- src/main/java/com/hyrrapp/modules/integration/governance/service/IntegrationGovernanceAuditService.java
- src/main/java/com/hyrrapp/modules/integration/governance/service/IntegrationGovernanceReportingService.java
- src/main/java/com/hyrrapp/modules/integration/governance/service/IntegrationRetentionService.java
- src/main/java/com/hyrrapp/modules/integration/governance/service/IntegrationSecurityEventMonitoringService.java
- src/main/java/com/hyrrapp/modules/integration/health/service/IntegrationHealthService.java
- src/main/java/com/hyrrapp/modules/integration/imports/service/RecruitmentImportService.java
- src/main/java/com/hyrrapp/modules/integration/logs/service/IntegrationActivityExplorerService.java
- src/main/java/com/hyrrapp/modules/integration/oauth/service/IntegrationOAuthService.java
- src/main/java/com/hyrrapp/modules/integration/resilience/IntegrationBulkheadService.java
- src/main/java/com/hyrrapp/modules/integration/resilience/OutboundNetworkSecurityService.java
- src/main/java/com/hyrrapp/modules/integration/service/IntegrationAuthorizationService.java
- src/main/java/com/hyrrapp/modules/integration/service/IntegrationInstanceService.java
- src/main/java/com/hyrrapp/modules/integration/service/IntegrationOwnershipService.java
- src/main/java/com/hyrrapp/modules/integration/service/IntegrationProviderService.java
- src/main/java/com/hyrrapp/modules/integration/service/IntegrationReadinessService.java
- src/main/java/com/hyrrapp/modules/integration/service/IntegrationWizardService.java
- src/main/java/com/hyrrapp/modules/integration/sync/service/SynchronizationService.java
- src/main/java/com/hyrrapp/modules/integration/vault/crypto/VaultEncryptionService.java

Repositories:

- src/main/java/com/hyrrapp/modules/integration/alerts/repository/IntegrationAlertIncidentRepository.java
- src/main/java/com/hyrrapp/modules/integration/alerts/repository/IntegrationAlertNotificationLogRepository.java
- src/main/java/com/hyrrapp/modules/integration/alerts/repository/IntegrationAlertRuleRepository.java
- src/main/java/com/hyrrapp/modules/integration/apikey/repository/PlatformApiKeyRepository.java
- src/main/java/com/hyrrapp/modules/integration/communication/IntegrationDeliveryRepository.java
- src/main/java/com/hyrrapp/modules/integration/consent/repository/IntegrationConsentHistoryRepository.java
- src/main/java/com/hyrrapp/modules/integration/consent/repository/IntegrationConsentRepository.java
- src/main/java/com/hyrrapp/modules/integration/environment/repository/IntegrationConfigAuditRecordRepository.java
- src/main/java/com/hyrrapp/modules/integration/environment/repository/IntegrationConfigPromotionRecordRepository.java
- src/main/java/com/hyrrapp/modules/integration/environment/repository/IntegrationConfigValidationRecordRepository.java
- src/main/java/com/hyrrapp/modules/integration/environment/repository/IntegrationEnvironmentConfigRepository.java
- src/main/java/com/hyrrapp/modules/integration/environment/repository/IntegrationEnvironmentRepository.java
- src/main/java/com/hyrrapp/modules/integration/governance/repository/IntegrationCompliancePolicyRepository.java
- src/main/java/com/hyrrapp/modules/integration/governance/repository/IntegrationGovernanceAuditLogRepository.java
- src/main/java/com/hyrrapp/modules/integration/governance/repository/IntegrationIntegrityVerificationRunRepository.java
- src/main/java/com/hyrrapp/modules/integration/governance/repository/IntegrationRetentionExecutionRepository.java
- src/main/java/com/hyrrapp/modules/integration/imports/repository/ExternalResourceMappingRepository.java
- src/main/java/com/hyrrapp/modules/integration/imports/repository/ImportItemRepository.java
- src/main/java/com/hyrrapp/modules/integration/oauth/repository/IntegrationExternalAccountRepository.java
- src/main/java/com/hyrrapp/modules/integration/oauth/repository/IntegrationOAuthTransactionRepository.java
- src/main/java/com/hyrrapp/modules/integration/repository/IntegrationActivityLogRepository.java
- src/main/java/com/hyrrapp/modules/integration/repository/IntegrationAuditRunRepository.java
- src/main/java/com/hyrrapp/modules/integration/repository/IntegrationInstanceRepository.java
- src/main/java/com/hyrrapp/modules/integration/repository/IntegrationProviderRepository.java
- src/main/java/com/hyrrapp/modules/integration/repository/IntegrationWizardSessionRepository.java
- src/main/java/com/hyrrapp/modules/integration/sync/repository/SynchronizationCheckpointRepository.java
- src/main/java/com/hyrrapp/modules/integration/sync/repository/SynchronizationRunRepository.java
- src/main/java/com/hyrrapp/modules/integration/vault/repository/IntegrationCredentialRepository.java
- src/main/java/com/hyrrapp/modules/integration/versioning/repository/IntegrationConfigApprovalRepository.java
- src/main/java/com/hyrrapp/modules/integration/webhook/inbound/repository/InboundWebhookEventRepository.java

Names do not prove call relationships.
