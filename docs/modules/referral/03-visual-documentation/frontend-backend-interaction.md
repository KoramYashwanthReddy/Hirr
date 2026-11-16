# referral frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L18 — @RequestMapping("/api/v1/companies/{companyId}")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L24 — @GetMapping("/financial-limits")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L34 — @GetMapping("/referral-campaigns/{campaignId}/financial-limits")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L45 — @PutMapping("/financial-limits")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L56 — @PutMapping("/referral-campaigns/{campaignId}/financial-limits")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L68 — @PostMapping("/financial-limits/lock")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L79 — @PostMapping("/referral-campaigns/{campaignId}/financial-limits/lock")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L91 — @PostMapping("/reservations/expire-stale")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L101 — @GetMapping("/consumptions")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/BudgetConsumptionAndLimitController.java:L112 — @GetMapping("/referral-campaigns/{campaignId}/consumptions")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L19 — @RequestMapping("/api/v1/companies/{companyId}/referral-campaigns/{campaignId}")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L25 — @GetMapping("/budget")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L37 — @PostMapping("/budget/allocations")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L49 — @PatchMapping("/budget")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L61 — @GetMapping("/budget/allocations")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L73 — @PostMapping("/reservations")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L85 — @PostMapping("/reservations/{reservationReference}/release")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L98 — @PostMapping("/reservations/{reservationReference}/consume")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L111 — @GetMapping("/reservations/{reservationReference}")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L123 — @GetMapping("/reservations")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/CampaignBudgetReservationController.java:L136 — @GetMapping("/budget/audit-logs")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/ReferralFinancialConcurrencyController.java:L14 — @RequestMapping("/api/v1/referral/concurrency")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/ReferralFinancialConcurrencyController.java:L21 — @GetMapping("/diagnostics")
- src/main/java/com/hyrrapp/modules/referral/budget/controller/ReferralFinancialConcurrencyController.java:L28 — @PostMapping("/diagnostics/reset")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L19 — @RequestMapping("/api/v1/referral-compensation")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L25 — @PostMapping("/evaluate")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L36 — @PostMapping("/process")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L47 — @PostMapping("/batch-process")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L56 — @GetMapping("/records/{reference}")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L67 — @GetMapping("/records/by-payable/{payableId}")
- src/main/java/com/hyrrapp/modules/referral/compensation/controller/ReferralRewardCompensationController.java:L78 — @GetMapping("/records")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L23 — @RequestMapping("/api/v1/referral/consent")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L29 — @PostMapping("/capture")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L42 — @PostMapping("/{consentId}/withdraw")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L56 — @GetMapping("/{consentId}")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L66 — @GetMapping("/candidate/{candidateUserId}")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L76 — @GetMapping("/application/{applicationId}")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L86 — @PostMapping("/disclosure/acknowledge")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralCandidateConsentController.java:L99 — @GetMapping("/disclosure/application/{applicationId}")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceAdminController.java:L25 — @RequestMapping("/api/v1/admin/referral/evidence")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceAdminController.java:L31 — @GetMapping("/pending-review")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceAdminController.java:L43 — @GetMapping("/{evidenceId}/audit-trail")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L23 — @RequestMapping("/api/v1/referral/evidence")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L29 — @PostMapping("/submit")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L40 — @PostMapping("/{evidenceId}/review")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L52 — @GetMapping("/{evidenceId}")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L66 — @GetMapping("/application/{applicationId}")
- src/main/java/com/hyrrapp/modules/referral/consent/controller/ReferralVerificationEvidenceController.java:L76 — @GetMapping("/application/{applicationId}/compliance-summary")
- src/main/java/com/hyrrapp/modules/referral/controller/CandidateReferralCenterController.java:L29 — @RequestMapping("/api/v1/referrals/candidate-center")
- src/main/java/com/hyrrapp/modules/referral/controller/CandidateReferralCenterController.java:L40 — @GetMapping("/dashboard")
- src/main/java/com/hyrrapp/modules/referral/controller/CandidateReferralCenterController.java:L57 — @GetMapping("/campaigns/discover")
- src/main/java/com/hyrrapp/modules/referral/controller/CandidateReferralCenterController.java:L78 — @PostMapping("/links")
- src/main/java/com/hyrrapp/modules/referral/controller/CandidateReferralCenterController.java:L96 — @GetMapping("/campaigns/{campaignId}/share-details")
- src/main/java/com/hyrrapp/modules/referral/controller/CandidateReferralCenterController.java:L113 — @GetMapping("/progress/summary")
- src/main/java/com/hyrrapp/modules/referral/controller/CandidateReferralCenterController.java:L126 — @GetMapping("/progress")
- src/main/java/com/hyrrapp/modules/referral/controller/CandidateReferralCenterController.java:L145 — @GetMapping("/progress/{submissionId}")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L26 — @RequestMapping({"/api/v1/admin/referral", "/api/admin/referral"})
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L33 — @GetMapping("/readiness")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L40 — @GetMapping("/components")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L47 — @GetMapping("/components/{id}")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L58 — @GetMapping("/modules")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L65 — @GetMapping("/risks")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L72 — @GetMapping("/diagnostics")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L79 — @PostMapping("/verify")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L86 — @GetMapping("/findings")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L95 — @GetMapping("/findings/{id}")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L106 — @PostMapping("/findings")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L122 — @PutMapping("/findings/{id}")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L133 — @PostMapping("/findings/{id}/remediate")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAdminController.java:L144 — @PostMapping("/findings/{id}/verify")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralApiController.java:L22 — @RequestMapping({"/api/v1/referrals/api", "/api/v1/admin/referral/api"})
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralApiController.java:L29 — @GetMapping("/overview")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralApiController.java:L36 — @GetMapping("/endpoints")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralApiController.java:L43 — @GetMapping("/errors")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralApiController.java:L50 — @PostMapping("/validate-payload")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralApiController.java:L58 — @PostMapping("/simulate-error")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAttributionConflictController.java:L29 — @GetMapping({"/api/v1/referrals/attribution-conflicts", "/api/referrals/attribution-conflicts"})
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAttributionConflictController.java:L50 — @GetMapping({"/api/v1/referrals/attribution-conflicts/{conflictId}", "/api/referrals/attribution-conflicts/{conflictId}"})
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAttributionConflictController.java:L66 — @PostMapping({"/api/v1/referrals/attribution-conflicts/{conflictId}/resolve", "/api/referrals/attribution-conflicts/{conflictId}/resolve"})
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAttributionConflictController.java:L86 — @PostMapping({"/api/v1/referrals/attributions/{id}/correct", "/api/referrals/attributions/{id}/correct"})
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAttributionConflictController.java:L106 — @GetMapping({"/api/v1/referrals/attribution-interactions", "/api/referrals/attribution-interactions"})
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAttributionController.java:L33 — @GetMapping("/r/{token}")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAttributionController.java:L69 — @PostMapping("/api/v1/referrals/attributions/establish")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAttributionController.java:L86 — @PostMapping("/api/v1/referrals/attributions/associate-application")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAttributionController.java:L110 — @GetMapping("/api/v1/referrals/attributions/me")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAttributionController.java:L124 — @GetMapping("/api/v1/referrals/attributions")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAttributionController.java:L144 — @GetMapping("/api/v1/referrals/attributions/{id}")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAuditController.java:L32 — @RequestMapping({"/api/v1/referrals", "/api/v1/admin/referral"})
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAuditController.java:L39 — @GetMapping("/audit-history/overview")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAuditController.java:L48 — @GetMapping("/audit-history/catalogue")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAuditController.java:L56 — @GetMapping("/{referralId}/audit-history")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAuditController.java:L70 — @GetMapping("/{referralId}/audit-history/{auditId}")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAuditController.java:L82 — @GetMapping({"/audit-history", "/referral-audit-history"})
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAuditController.java:L117 — @PostMapping("/{referralId}/audit-actions")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAuditController.java:L129 — @PutMapping({"/audit-history/{auditId}", "/{referralId}/audit-history/{auditId}"})
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralAuditController.java:L137 — @DeleteMapping({"/audit-history/{auditId}", "/{referralId}/audit-history/{auditId}"})
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralBountyRuleController.java:L23 — @RequestMapping("/api/v1/referrals")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralBountyRuleController.java:L31 — @GetMapping("/campaigns/{campaignId}/bounty-rules")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralBountyRuleController.java:L46 — @PostMapping("/campaigns/{campaignId}/bounty-rules")
- src/main/java/com/hyrrapp/modules/referral/controller/ReferralBountyRuleController.java:L64 — @GetMapping("/bounty-rules/{ruleId}")

Frontend candidates:

- frontend\app\admin\referral\anomaly.api.js
- frontend\app\admin\referral\anomaly.css
- frontend\app\admin\referral\anomaly.html
- frontend\app\admin\referral\anomaly.js
- frontend\app\admin\referral\api.api.js
- frontend\app\admin\referral\api.css
- frontend\app\admin\referral\api.html
- frontend\app\admin\referral\api.js
- frontend\app\admin\referral\audit.api.js
- frontend\app\admin\referral\audit.css
- frontend\app\admin\referral\audit.html
- frontend\app\admin\referral\audit.js
- frontend\app\admin\referral\campaigns.api.js
- frontend\app\admin\referral\campaigns.css
- frontend\app\admin\referral\campaigns.html
- frontend\app\admin\referral\campaigns.js
- frontend\app\admin\referral\config.api.js
- frontend\app\admin\referral\config.css
- frontend\app\admin\referral\config.html
- frontend\app\admin\referral\config.js

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as referral controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
