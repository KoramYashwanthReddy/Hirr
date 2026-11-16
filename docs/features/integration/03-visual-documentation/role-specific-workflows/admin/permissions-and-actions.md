# ADMIN permission evidence in integration

- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L118 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L133 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L148 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L36 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L50 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_ADMIN', 'COMPANY_OWNER')")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L65 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L81 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/webhook/inbound/controller/InboundWebhookController.java:L88 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/webhook/inbound/controller/InboundWebhookController.java:L101 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/webhook/inbound/controller/InboundWebhookController.java:L111 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")
- src/main/java/com/hyrrapp/modules/integration/webhook/inbound/controller/InboundWebhookController.java:L121 @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
