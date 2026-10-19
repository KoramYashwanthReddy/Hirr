# Module 23: Document Storage & Secure Download Engine

## 1. Document Storage Architecture

The invoice document storage subsystem is abstracted through `InvoiceStorageService` and implemented for local and on-prem deployments via `LocalFileSystemInvoiceStorageService`. The architecture supports seamless replacement with Amazon S3 or Google Cloud Storage.

### Storage Directory Layout
```text
${hyrrapp.billing.invoice.storage-dir:data/invoices}/
└── invoices/
    └── 2026/
        └── 10/
            ├── INV-202610-00043-v1-a8af901b.pdf
            └── INV-202610-00044-v1-21cef781.pdf
```
- **Partitioning**: Partitioned by year and month (`yyyy/MM`) to prevent filesystem inode saturation.
- **Naming Pattern**: `{invoiceNumber}-v{version}-{randomSuffix}.pdf` to eliminate collision risks while preserving human recognizability in filesystem audits.
- **Atomic File Writing**: Files are written to a temporary `.tmp` file in the target partition and then atomically swapped into place via `StandardCopyOption.ATOMIC_MOVE`. This prevents reading half-written files during concurrent download operations.

---

## 2. Cryptographic Integrity & Anti-Tampering

1. **SHA-256 Digest Computation**:
   - Immediately following PDF byte generation, `MessageDigest.getInstance("SHA-256")` computes the 64-character hexadecimal digest.
   - The digest is persisted in `billing_invoice_documents.checksum_sha256` and mirrored in `billing_invoices.document_hash`.
2. **On-Demand Integrity Verification**:
   - Super Admins can invoke `GET /api/v1/billing/admin/invoices/{id}/verify-integrity`.
   - The server reads the stored file, recomputes the SHA-256 digest, compares with the database record, and reports whether the stored document matches, is corrupted, or is missing.

---

## 3. Path Traversal & Security Validation

All storage paths and user inputs pass through canonical normalization in `resolveAndValidate(String storageReference)`:
1. **Null-Byte Protection**: Rejects strings containing `\0`.
2. **Separator Normalization**: Converts backslashes `\` to forward slashes `/`.
3. **Canonical Path Escaping Detection**: Resolves against `basePath` and asserts `resolved.startsWith(basePath)`. If `../` attempts to climb out of the storage root, a `SecurityException` is thrown and logged as a security alert.

---

## 4. Authenticated Streaming Download Engine

Downloads are served through:
- Customer Endpoint: `GET /api/v1/billing/customer/invoices/{id}/download`
- Super Admin Endpoint: `GET /api/v1/billing/admin/invoices/{id}/download`

### Security Headers
All download responses enforce enterprise HTTP headers:
- `Content-Type: application/pdf`
- `Content-Disposition: attachment; filename="Invoice-INV-202610-00043.pdf"`
- `X-Content-Type-Options: nosniff` (prevents MIME sniffing exploits)
- `Cache-Control: private, no-cache, no-store, must-revalidate`
- `Pragma: no-cache`
- `Expires: 0`

### Access Control Rules
1. **Customer Invoices (Individual)**: Requesting user ID must match `invoice.user_id`.
2. **Customer Invoices (Company)**: Requesting user must be an active company member with `OWNER`, `ADMIN`, or delegated billing privileges in `company_members`. Non-billing company staff are denied with `403 Forbidden` (`TenantAccessViolationException`).
3. **Super Admin**: Evaluated via Spring Security `@PreAuthorize("hasRole('SUPER_ADMIN')")`. Access is logged with audit trails.
