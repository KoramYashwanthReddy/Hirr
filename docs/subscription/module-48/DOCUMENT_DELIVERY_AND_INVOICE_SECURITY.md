# HirrApp Module 48: Document Delivery & Invoice Security

## 1. Document Access Control & Path Traversal Defense

Invoice PDFs represent sensitive statutory financial documents. Access is governed under strict fail-closed constraints:

1. **Authentication Required**: Every download and metadata request requires a valid, authenticated JWT token.
2. **IDOR & Tenant Isolation**: `BillingOwnershipGuard.assertCanAccessInvoice(auth, invoiceId)` checks:
   - For individual candidate invoices: `invoice.userId == actor.id`.
   - For company organization invoices: actor must be an active `COMPANY_OWNER` or `COMPANY_ADMIN` of `invoice.companyId`.
   - Cross-tenant attempts immediately trigger `TenantAccessViolationException` (`403 Forbidden`) and log high-severity security audit events.
3. **No Direct Filesystem Paths**: The API never accepts arbitrary file paths or storage URLs from the client. The server resolves document bytes internally via `InvoiceDocumentManagementService`.
4. **Content-Type & Disposition Headers**:
   - `Content-Type: application/pdf`
   - `Content-Disposition: attachment; filename="Invoice-INV-XXXX.pdf"`
   - `X-Content-Type-Options: nosniff`
   - `Cache-Control: private, no-cache, no-store, must-revalidate`

---

## 2. Document Generation States & Resiliency

| Status (`InvoiceDocumentStatus`) | API Behavior | Customer UI Behavior |
|:---|:---|:---|
| `GENERATED` | Streams official PDF binary bytes | Immediate download button enabled |
| `PENDING_GENERATION` | Returns document metadata with pending status | Displays "Document generation in progress; please check back shortly" |
| `FAILED` | Returns error status with retry option | Notifies user and triggers automated snapshot re-rendering |

---

## 3. Cryptographic Snapshot Hash Verification

Each generated invoice document computes an immutable SHA-256 checksum over the raw PDF binary bytes and links it to the persisted `InvoiceEntity` and `InvoiceDocumentEntity`.

This guarantees:
- Non-repudiation of financial line items, taxes, discounts, and payable amounts.
- Detection of any unauthorized post-finalization tampering.
- Seamless audit reconciliation with tax authorities.
