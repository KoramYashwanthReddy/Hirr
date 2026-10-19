# HirrApp Subscription Platform — Module 06: Legacy Reconciliation & Zero Fake Ownership Policy

## 1. Zero Fake Ownership Principle (Mandatory Rule 3)

In mission-critical financial applications, data integrity must never be compromised for the sake of convenience or synthetic test metrics. 
> **Never assign financial ownership using arbitrary defaults such as hardcoded user IDs, company IDs, or the first record found in a database table.**

When reconciling existing subscriptions (`billing_subscriptions`) and invoices (`billing_invoices`) created prior to Module 06:
1. **Definitive Corporate Ownership**: Records with non-null `company_id` are linked to the authoritative company billing account (`getOrCreateCompanyAccount`).
2. **Definitive Individual Ownership**: Records with non-null `user_id` are linked to the authoritative individual billing account (`getOrCreateIndividualAccount`).
3. **Ambiguous/Orphan Records**: If a financial record possesses neither `company_id` nor `user_id`, the system **never** guesses or assigns an arbitrary owner. Instead, it:
   - Preserves the original record intact with `billing_account_id = null`.
   - Records the anomaly in [`ReconciliationReportDto.ambiguousRecordDetails`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/dto/ReconciliationReportDto.java).
   - Generates an audit notification for manual compliance inspection.

---

## 2. Reconciliation Execution

Reconciliation is executed via:
```http
POST /api/super-admin/billing/accounts/reconcile
```
Emitting:
```json
{
  "success": true,
  "message": "Legacy billing ownership reconciliation executed",
  "data": {
    "executedAt": "2026-10-17T20:25:00",
    "totalSubscriptionsScanned": 150,
    "subscriptionsLinkedToAccount": 150,
    "totalInvoicesScanned": 420,
    "invoicesLinkedToAccount": 420,
    "newlyCreatedAccountsCount": 12,
    "ambiguousRecordsCount": 0,
    "ambiguousRecordDetails": []
  }
}
```
