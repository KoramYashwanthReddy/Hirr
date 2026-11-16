# Business requirement evidence: identity

No authoritative product requirements were verified. Controller mappings below are implementation evidence, not business intent.

- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L17 — @GetMapping("/providers")
- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L20 — @GetMapping("/companies/{companyId}/providers")
- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L23 — @PutMapping("/providers")
- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L26 — @GetMapping("/providers/{providerId}/authorize")
- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L29 — @GetMapping("/providers/{providerId}/callback")
- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L32 — @GetMapping("/linked")
- src/main/java/com/hyrrapp/modules/identity/controller/IdentityController.java:L35 — @DeleteMapping("/linked/{identityId}")
