# webhook mapping source index

Mapping source lines 17, not unique endpoint count.

- src/main/java/com/hyrrapp/modules/webhook/controller/WebhookEndpointController.java:L15 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/webhook/controller/WebhookEndpointController.java:L20 — @GetMapping("/events")
- src/main/java/com/hyrrapp/modules/webhook/controller/WebhookEndpointController.java:L22 — @PostMapping
- src/main/java/com/hyrrapp/modules/webhook/controller/WebhookEndpointController.java:L24 — @GetMapping
- src/main/java/com/hyrrapp/modules/webhook/controller/WebhookEndpointController.java:L26 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/webhook/controller/WebhookEndpointController.java:L28 — @PutMapping("/{id}")
- src/main/java/com/hyrrapp/modules/webhook/controller/WebhookEndpointController.java:L30 — @PostMapping("/{id}/activate")
- src/main/java/com/hyrrapp/modules/webhook/controller/WebhookEndpointController.java:L32 — @PostMapping("/{id}/disable")
- src/main/java/com/hyrrapp/modules/webhook/controller/WebhookEndpointController.java:L34 — @PostMapping("/{id}/rotate-secret")
- src/main/java/com/hyrrapp/modules/webhook/controller/WebhookEndpointController.java:L36 — @DeleteMapping("/{id}")
- src/main/java/com/hyrrapp/modules/webhook/delivery/WebhookDeliveryController.java:L14 — @GetMapping public ResponseEntity<ApiResponse<Page<WebhookDeliveryResponse>>> list(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long endpointId, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) { return ResponseEntity.ok(ApiResponse.success("Webhook delivery history retrieved", service.list(p, endpointId, page, size))); }
- src/main/java/com/hyrrapp/modules/webhook/delivery/WebhookDeliveryController.java:L15 — @GetMapping("/{deliveryId}") public ResponseEntity<ApiResponse<WebhookDeliveryResponse>> get(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long endpointId, @PathVariable String deliveryId) { return ResponseEntity.ok(ApiResponse.success("Webhook delivery retrieved", service.get(p, endpointId, deliveryId))); }
- src/main/java/com/hyrrapp/modules/webhook/recovery/WebhookRecoveryController.java:L12 — @GetMapping("/failed") public ResponseEntity<ApiResponse<Page<WebhookRecoveryResponse>>> failed(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long endpointId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return ResponseEntity.ok(ApiResponse.success("Failed webhook deliveries retrieved",service.failed(p,endpointId,page,size)));}
- src/main/java/com/hyrrapp/modules/webhook/recovery/WebhookRecoveryController.java:L13 — @GetMapping("/dead-letters") public ResponseEntity<ApiResponse<Page<WebhookRecoveryResponse>>> dead(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long endpointId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return ResponseEntity.ok(ApiResponse.success("Dead-letter records retrieved",service.deadLetters(p,endpointId,page,size)));}
- src/main/java/com/hyrrapp/modules/webhook/recovery/WebhookRecoveryController.java:L14 — @GetMapping("/history") public ResponseEntity<ApiResponse<Page<WebhookRecoveryAuditResponse>>> history(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long endpointId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return ResponseEntity.ok(ApiResponse.success("Webhook recovery history retrieved",service.history(p,endpointId,page,size)));}
- src/main/java/com/hyrrapp/modules/webhook/recovery/WebhookRecoveryController.java:L15 — @GetMapping("/{deliveryId}") public ResponseEntity<ApiResponse<WebhookRecoveryResponse>> details(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long endpointId,@PathVariable String deliveryId){return ResponseEntity.ok(ApiResponse.success("Webhook recovery details retrieved",service.details(p,endpointId,deliveryId)));}
- src/main/java/com/hyrrapp/modules/webhook/recovery/WebhookRecoveryController.java:L16 — @PostMapping("/{deliveryId}/replay") public ResponseEntity<ApiResponse<WebhookRecoveryResponse>> replay(@AuthenticationPrincipal UserPrincipal p,@PathVariable Long endpointId,@PathVariable String deliveryId){return ResponseEntity.ok(ApiResponse.success("Webhook delivery queued for replay",service.replay(p,endpointId,deliveryId)));}

DTO candidates:

- src/main/java/com/hyrrapp/modules/webhook/delivery/WebhookDeliveryResponse.java
- src/main/java/com/hyrrapp/modules/webhook/dto/CreateWebhookEndpointRequest.java
- src/main/java/com/hyrrapp/modules/webhook/dto/UpdateWebhookEndpointRequest.java
- src/main/java/com/hyrrapp/modules/webhook/dto/WebhookEndpointResponse.java
- src/main/java/com/hyrrapp/modules/webhook/dto/WebhookEventCatalogResponse.java
- src/main/java/com/hyrrapp/modules/webhook/dto/WebhookEventResponse.java
- src/main/java/com/hyrrapp/modules/webhook/recovery/WebhookRecoveryAuditResponse.java
- src/main/java/com/hyrrapp/modules/webhook/recovery/WebhookRecoveryResponse.java
