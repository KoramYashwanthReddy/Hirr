# Business requirement evidence: screening

No authoritative product requirements were verified. Controller mappings below are implementation evidence, not business intent.

- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L38 — @PostMapping({"/api/v1/security/email-domain-checks", "/api/security/email-domain-checks"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L51 — @PostMapping({"/api/v1/accounts/{accountId}/screenings", "/api/accounts/{accountId}/screenings"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L64 — @GetMapping({"/api/v1/accounts/{accountId}/screenings", "/api/accounts/{accountId}/screenings"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L82 — @PostMapping({"/api/v1/candidates/{candidateId}/screenings", "/api/candidates/{candidateId}/screenings"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L98 — @GetMapping({"/api/v1/candidates/{candidateId}/screenings", "/api/candidates/{candidateId}/screenings"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L117 — @GetMapping({"/api/v1/screening-findings/{findingId}", "/api/screening-findings/{findingId}"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L128 — @GetMapping({"/api/v1/screening/company/{companyId}/overview", "/api/screening/company/{companyId}/overview"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L143 — @GetMapping({"/api/v1/admin/email-domains", "/api/admin/email-domains"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L157 — @PostMapping({"/api/v1/admin/email-domains", "/api/admin/email-domains"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L168 — @PutMapping({"/api/v1/admin/email-domains/{id}", "/api/admin/email-domains/{id}"})
- src/main/java/com/hyrrapp/modules/screening/controller/AccountScreeningController.java:L180 — @DeleteMapping({"/api/v1/admin/email-domains/{id}", "/api/admin/email-domains/{id}"})
