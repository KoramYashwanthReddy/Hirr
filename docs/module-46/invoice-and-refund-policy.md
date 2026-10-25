# MODULE 46: INVOICES, RECEIPTS & REFUND POLICY

**System:** HirrApp Billing Platform  
**Compliance Context:** Indian Goods and Services Tax (GST) & Financial Audit Standards  
**Status:** Authoritative Policy  

---

## 1. Invoice Generation & Historical Immutability

### 1.1 Generation Invariants
1. **Invoice Numbering:** Deterministic, sequential alphanumeric numbers formatted as `INV-YYYYMM-XXXXXX`.
2. **Historical Immutability:** Once an invoice is generated and marked `PAID`, its financial line items, subtotal, tax percentages, tax values, customer billing address, and total amount become strictly immutable.
3. **No Dynamic Price Recalculation:** Historical invoices are **never** updated when catalog plan prices, currency rates, or tax rules change.
4. **Zero Float Arithmetic:** All calculations are performed in `BigDecimal` with half-up rounding to 2 decimal places.

### 1.2 Invoice Line-Item Structure
```
Subtotal:              ₹ 4,999.00
Discount (Coupon):    -₹   500.00
Net Taxable Amount:    ₹ 4,499.00
Taxes:
  - CGST (9.0%):       ₹   404.91
  - SGST (9.0%):       ₹   404.91
Total Amount Paid:     ₹ 5,308.82
```

### 1.3 Tenant Security & IDOR Defense
- Invoices are accessed via `GET /api/v1/invoices/{invoiceId}` and `GET /api/v1/invoices/{invoiceId}/document`.
- `BillingOwnershipGuard.assertCanAccessInvoice(auth, invoiceId)` verifies that the requesting user is either the individual purchaser or an authorized administrator of the company associated with the billing account.
- Cross-tenant invoice inspection is rejected with `AccessDeniedException` (HTTP 403 Forbidden).

---

## 2. Refund Workflow & Separation of Duties

### 2.1 Separation of Duties
To protect against internal financial fraud:
- A user who requests a refund cannot approve that refund (`RefundApprovalServiceImpl`).
- Operational refund approval requires an authorized role (`SUPER_ADMIN` or `FINANCE_ADMIN`).

### 2.2 Refund Lifecycle States
- `PENDING_APPROVAL`: Refund initiated by customer or account manager.
- `APPROVED`: Authorized by financial controller.
- `REJECTED`: Rejected with documented reason.
- `PROCESSING`: Transmitted to payment gateway API.
- `SUCCEEDED`: Gateway settled refund confirmation received (via synchronous response or webhook).
- `FAILED`: Gateway declined refund.
- `REQUIRES_RECONCILIATION`: Gateway timeout or ambiguous outcome flagged for administrative audit.

### 2.3 Entitlement Consequences of Refunds
1. **Full Refund:** Transitions active subscription to `CANCELLED` and resets company posting and seat limits to canonical Free tier.
2. **Partial Refund / Billing Adjustment:** Preserves active subscription; records credit ledger entry and updates invoice balance.
