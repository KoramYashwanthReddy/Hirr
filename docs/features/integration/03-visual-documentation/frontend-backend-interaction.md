# integration frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/integration/ai/OpenAiScreeningController.java:L22 — @RequestMapping("/api/v1/integrations/instances/{instanceId}/ai")
- src/main/java/com/hyrrapp/modules/integration/ai/OpenAiScreeningController.java:L29 — @PostMapping("/screen")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L23 — @RequestMapping("/api/v1/integrations/alerts")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L30 — @GetMapping("/metrics")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L38 — @GetMapping
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L57 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L66 — @PostMapping("/{id}/acknowledge")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L76 — @PostMapping("/{id}/resolve")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L86 — @GetMapping("/rules")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L94 — @PostMapping("/rules")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L103 — @PutMapping("/rules/{ruleId}")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L113 — @PatchMapping("/rules/{ruleId}/toggle")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L122 — @DeleteMapping("/rules/{ruleId}")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L132 — @PostMapping("/evaluate")
- src/main/java/com/hyrrapp/modules/integration/alerts/controller/IntegrationAlertController.java:L140 — @GetMapping("/notifications")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L21 — @RequestMapping("/api/v1/integrations/analytics")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L27 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L38 — @GetMapping("/timeseries")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L49 — @GetMapping("/webhooks")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L60 — @GetMapping("/workflows")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L71 — @GetMapping("/eventbus")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L82 — @GetMapping("/providers")
- src/main/java/com/hyrrapp/modules/integration/analytics/controller/IntegrationAnalyticsController.java:L92 — @GetMapping("/export")
- src/main/java/com/hyrrapp/modules/integration/apikey/controller/PlatformApiKeyController.java:L24 — @RequestMapping("/api/v1/integrations/api-keys")
- src/main/java/com/hyrrapp/modules/integration/apikey/controller/PlatformApiKeyController.java:L33 — @PostMapping
- src/main/java/com/hyrrapp/modules/integration/apikey/controller/PlatformApiKeyController.java:L45 — @GetMapping
- src/main/java/com/hyrrapp/modules/integration/apikey/controller/PlatformApiKeyController.java:L63 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/integration/apikey/controller/PlatformApiKeyController.java:L74 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/integration/apikey/controller/PlatformApiKeyController.java:L86 — @PostMapping("/{id}/rotate")
- src/main/java/com/hyrrapp/modules/integration/apikey/controller/PlatformApiKeyController.java:L98 — @PostMapping("/{id}/revoke")
- src/main/java/com/hyrrapp/modules/integration/communication/IntegrationCommunicationController.java:L13 — @PostMapping("/test-email") public ResponseEntity<ApiResponse<DeliveryResponse>> email(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long instanceId,@Valid @RequestBody TestEmailRequest r){return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success("Test email queued",service.queueTestEmail(p,instanceId,r)));}
- src/main/java/com/hyrrapp/modules/integration/communication/IntegrationCommunicationController.java:L14 — @PostMapping("/test-message") public ResponseEntity<ApiResponse<DeliveryResponse>> message(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long instanceId,@Valid @RequestBody TestMessageRequest r){return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success("Test message queued",service.queueTestMessage(p,instanceId,r)));}
- src/main/java/com/hyrrapp/modules/integration/communication/IntegrationCommunicationController.java:L15 — @GetMapping public ResponseEntity<ApiResponse<PageResponse<DeliveryResponse>>> history(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long instanceId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){Page<DeliveryResponse> result=service.history(p,instanceId,PageRequest.of(Math.max(0,page),Math.min(100,Math.max(1,size)))); return ResponseEntity.ok(ApiResponse.success(PageResponse.of(result)));}
- src/main/java/com/hyrrapp/modules/integration/communication/IntegrationCommunicationController.java:L16 — @GetMapping("/{deliveryId}") public ResponseEntity<ApiResponse<DeliveryResponse>> get(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long instanceId,@PathVariable Long deliveryId){return ResponseEntity.ok(ApiResponse.success(service.get(p,instanceId,deliveryId)));}
- src/main/java/com/hyrrapp/modules/integration/consent/controller/IntegrationConsentController.java:L29 — @RequestMapping("/api/v1/integrations/consents")
- src/main/java/com/hyrrapp/modules/integration/consent/controller/IntegrationConsentController.java:L38 — @PostMapping("/requests")
- src/main/java/com/hyrrapp/modules/integration/consent/controller/IntegrationConsentController.java:L51 — @GetMapping("/requests")
- src/main/java/com/hyrrapp/modules/integration/consent/controller/IntegrationConsentController.java:L73 — @GetMapping("/requests/{consentId}")
- src/main/java/com/hyrrapp/modules/integration/consent/controller/IntegrationConsentController.java:L85 — @PostMapping("/requests/{consentId}/approve")
- src/main/java/com/hyrrapp/modules/integration/consent/controller/IntegrationConsentController.java:L98 — @PostMapping("/requests/{consentId}/reject")
- src/main/java/com/hyrrapp/modules/integration/consent/controller/IntegrationConsentController.java:L111 — @PostMapping("/requests/{consentId}/revoke")
- src/main/java/com/hyrrapp/modules/integration/consent/controller/IntegrationConsentController.java:L124 — @PostMapping("/requests/{consentId}/renew")
- src/main/java/com/hyrrapp/modules/integration/consent/controller/IntegrationConsentController.java:L137 — @GetMapping("/requests/{consentId}/history")
- src/main/java/com/hyrrapp/modules/integration/consent/controller/IntegrationConsentController.java:L149 — @GetMapping("/instances/{instanceId}/status")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationAdapterController.java:L29 — @RequestMapping("/api/v1/integrations/adapters")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationAdapterController.java:L39 — @GetMapping
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationAdapterController.java:L56 — @GetMapping("/{providerId}")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationAdapterController.java:L71 — @PostMapping("/{providerId}/validate-config")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationAdapterController.java:L90 — @PostMapping("/{providerId}/test-connectivity")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L39 — @RequestMapping("/api/v1/integrations/catalog")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L50 — @GetMapping
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L92 — @GetMapping("/{providerKey}")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L105 — @GetMapping("/categories")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L117 — @PostMapping
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L132 — @PutMapping("/{providerKey}")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCatalogController.java:L147 — @PostMapping("/{providerKey}/status")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L24 — @RequestMapping("/api/v1/integrations")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L36 — @GetMapping("/providers")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L47 — @GetMapping("/providers/{providerId}")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L61 — @GetMapping("/instances")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L74 — @GetMapping("/instances/{id}")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L84 — @PostMapping("/instances")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L95 — @PutMapping("/instances/{id}")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L106 — @PatchMapping("/instances/{id}")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L117 — @PostMapping("/instances/{id}/status")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L128 — @PostMapping("/instances/{id}/validate")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L138 — @PostMapping("/instances/{id}/disconnect")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L149 — @PostMapping("/instances/{id}/enable")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L159 — @PostMapping("/instances/{id}/disable")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L170 — @PostMapping("/instances/{id}/decommission")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L181 — @DeleteMapping("/instances/{id}")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L191 — @GetMapping("/instances/{id}/activity")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L205 — @GetMapping("/instances/{id}/ownership")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L215 — @PostMapping("/instances/{id}/transfer-ownership")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationCoreController.java:L226 — @PostMapping("/instances/{id}/verify-ownership")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationReadinessController.java:L22 — @RequestMapping("/api/v1/integrations/readiness")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationReadinessController.java:L29 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationReadinessController.java:L41 — @GetMapping("/findings")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationReadinessController.java:L56 — @GetMapping("/matrix")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationReadinessController.java:L66 — @GetMapping("/roadmap")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationReadinessController.java:L76 — @PostMapping("/audit")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L26 — @RequestMapping("/api/v1/integrations/resilience")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L35 — @GetMapping("/circuits")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L49 — @GetMapping("/circuits/{key}")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L64 — @PostMapping("/circuits/{key}/reset")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationResilienceController.java:L80 — @PostMapping("/circuits/{key}/trip")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationWizardController.java:L25 — @RequestMapping("/api/v1/integrations/wizard/sessions")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationWizardController.java:L31 — @PostMapping
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationWizardController.java:L41 — @GetMapping("/{sessionId}")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationWizardController.java:L50 — @PutMapping("/{sessionId}/provider")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationWizardController.java:L61 — @PutMapping("/{sessionId}/scope")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationWizardController.java:L72 — @GetMapping("/{sessionId}/requirements")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationWizardController.java:L81 — @PutMapping("/{sessionId}/configuration")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationWizardController.java:L92 — @PostMapping("/{sessionId}/authorize")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationWizardController.java:L104 — @PostMapping("/{sessionId}/validate")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationWizardController.java:L114 — @PostMapping("/{sessionId}/complete")
- src/main/java/com/hyrrapp/modules/integration/controller/IntegrationWizardController.java:L125 — @DeleteMapping("/{sessionId}")
- src/main/java/com/hyrrapp/modules/integration/docs/controller/IntegrationDeveloperPortalController.java:L22 — @RequestMapping({"/api/v1/integrations/docs", "/api/v1/integrations/portal"})
- src/main/java/com/hyrrapp/modules/integration/docs/controller/IntegrationDeveloperPortalController.java:L33 — @GetMapping("/catalog")
- src/main/java/com/hyrrapp/modules/integration/docs/controller/IntegrationDeveloperPortalController.java:L42 — @GetMapping("/endpoints/{id}")

Frontend candidates:

- frontend\app\admin\integrations\api.js
- frontend\app\admin\integrations\index.html
- frontend\app\admin\integrations\script.js
- frontend\app\admin\integrations\style.css
- frontend\app\company-owner\integrations\integrations.api.js
- frontend\app\company-owner\integrations\integrations.css
- frontend\app\company-owner\integrations\integrations.html
- frontend\app\company-owner\integrations\integrations.js
- frontend\app\integrations\alerts\api.js
- frontend\app\integrations\alerts\index.html
- frontend\app\integrations\alerts\script.js
- frontend\app\integrations\alerts\style.css
- frontend\app\integrations\analytics\api.js
- frontend\app\integrations\analytics\index.html
- frontend\app\integrations\analytics\script.js
- frontend\app\integrations\analytics\style.css
- frontend\app\integrations\core\api.js
- frontend\app\integrations\core\index.html
- frontend\app\integrations\core\script.js
- frontend\app\integrations\core\style.css

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as integration controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
