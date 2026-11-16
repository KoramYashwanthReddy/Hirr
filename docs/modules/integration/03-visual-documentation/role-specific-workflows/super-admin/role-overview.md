# SUPER_ADMIN — integration

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L118 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L133 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L148 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L36 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L50 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L65 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L81 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/governance/controller/IntegrationGovernanceController.java:L30 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationChangeApprovalController.java:L25 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationChangeApprovalController.java:L36 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationChangeApprovalController.java:L47 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationChangeApprovalController.java:L56 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationVersionController.java:L32 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationVersionController.java:L42 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationVersionController.java:L52 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationVersionController.java:L63 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationVersionController.java:L73 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationVersionController.java:L84 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
- src/main/java/com/hyrrapp/modules/integration/versioning/controller/IntegrationVersionController.java:L95 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'USER')")
- src/main/java/com/hyrrapp/modules/integration/webhook/inbound/controller/InboundWebhookController.java:L88 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/webhook/inbound/controller/InboundWebhookController.java:L101 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/webhook/inbound/controller/InboundWebhookController.java:L111 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/webhook/inbound/controller/InboundWebhookController.java:L121 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
