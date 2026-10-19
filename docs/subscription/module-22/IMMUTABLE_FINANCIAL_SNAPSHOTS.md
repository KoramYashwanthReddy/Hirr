# HirrApp Module 22: Immutable Financial Snapshots & Audit Integrity

## 1. The Immutability Challenge

In subscription management platforms, changes to subscription plans, catalog prices, promotional coupons, organizational addresses, and jurisdictional tax rates frequently occur. If invoices are rendered on-the-fly from live relational records, historical accounting values drift, violating tax compliance regulations and corporate financial auditability.

Module 22 solves this with an immutable financial snapshot architecture. When an invoice transitions to `FINALIZED` or `ISSUED`, the server captures and serializes the complete financial state into `billing_invoices.snapshot_json`.

---

## 2. Snapshot Schema & Composition

The `InvoiceFinancialSnapshotDto` structure encapsulates:

| Category | Fields Captured in Snapshot |
|---|---|
| **Invoice Identity** | `invoiceId`, `invoiceNumber`, `issuedAt`, `periodStart`, `periodEnd`, `dueDate`, `currency`, `status`, `paymentTerms` |
| **Seller Identity** | `sellerLegalName`, `sellerTradeName`, `sellerAddress`, `sellerTaxId` (GSTIN/VAT), `sellerEmail`, `sellerPhone`, `sellerJurisdiction` |
| **Customer Identity** | `billingAccountId`, `companyId`, `userId`, `customerLegalName`, `customerEmail`, `customerBillingAddress`, `customerTaxId`, `customerTaxStatus` |
| **Line Items** | List of `InvoiceLineSnapshotDto`: `lineNumber`, `lineType`, `productCode`, `productName`, `planVersionId`, `description`, `quantity`, `unitPrice`, `grossAmount`, `discountAmount`, `taxableAmount`, `taxRate`, `taxAmount`, `netTotal`, `periodStart`, `periodEnd` |
| **Totals** | `subtotal`, `discountAmount`, `taxableSubtotal`, `taxRate`, `taxLabel`, `taxAmount`, `additionalCharges`, `creditsApplied`, `totalAmount`, `amountPaid`, `amountRefunded`, `amountDue` |
| **Context & Audit** | `billingEventType`, `businessEventId`, `idempotencyKey`, `pricingVersion`, `finalizedAt`, `documentHash` (SHA-256) |

---

## 3. Cryptographic Verification & Hash Integrity

When the snapshot is compiled:
1. The snapshot DTO is serialized to canonical JSON via Jackson `ObjectMapper` (with ISO-8601 timestamps and null exclusions).
2. The document binary stream is generated and its cryptographic SHA-256 digest is computed.
3. The resulting 64-character hexadecimal digest is stored in `billing_invoices.document_hash`.
4. Any subsequent download or regeneration recalculates this digest to verify byte-level document integrity.

---

## 4. Immutability Verification Evidence

Automated regression tests in `InvoiceSnapshotSecurityTest.java` prove that:
- Updating a subscription plan's price from ₹4,999 to ₹8,999 in the catalog leaves issued invoices at ₹4,999.
- Updating tax configuration from 18% to 28% in the settings table leaves historical invoice tax amounts untouched.
- Updating a customer's registered company name does not alter existing issued invoice documents.
