# FINANCIAL_RECONCILIATION_VIEW workflow in referral

Mapping candidates:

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

Full workflow and failure/recovery paths are unverified.

```mermaid
flowchart TD
 A[Role caller] --> B[Security checks]
 B --> C[Controller mapping]
 C --> D[Operation detail requires method audit]
```
