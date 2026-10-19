# Module 23: Invoice PDF, Download & Document Delivery Engine — Architecture

## 1. System Overview
Module 23 extends HirrApp's subscription billing infrastructure by managing the complete lifecycle of invoice documents:
1. **Professional PDF Document Generation**: Generates compliant, multi-page, Unicode-normalized PDF-1.4 documents strictly from Module 22's immutable financial snapshots (`InvoiceFinancialSnapshotDto`).
2. **Secure Document Storage**: Provides an atomic filesystem/object storage abstraction with path-traversal prevention, SHA-256 cryptographic content verification, and metadata indexing.
3. **Authenticated Streaming Downloads**: Enforces tenant-isolated IDOR protection, delegated company billing permission checks, and streams PDF documents with strict security headers (`Content-Disposition: attachment`, `X-Content-Type-Options: nosniff`, `Cache-Control: private, no-cache`).
4. **Resilient Asynchronous Delivery Engine**: Delivers invoices via responsive HTML emails containing secure download links, durable retry scheduling with exponential backoff, duplicate-delivery deduplication, and failure classification.
5. **Audited Recovery & Administration**: Equips Super Admins with operational metrics, storage retries, audited PDF regenerations, and notification resend capabilities.

---

## 2. Component Interaction Architecture

```mermaid
sequenceDiagram
    autonumber
    participant Orch as InvoiceOrchestrationService (Module 22)
    participant DocMgr as InvoiceDocumentManagementService
    participant PDF as InvoicePdfGenerator
    participant Store as InvoiceStorageService
    participant Deliv as InvoiceDocumentDeliveryService
    participant Email as EmailCommunicationService
    participant Cust as Customer / Admin UI

    Orch->>DocMgr: ensureDocumentGenerated(invoice, actor)
    DocMgr->>DocMgr: Check existing STORED document (Idempotency)
    alt Already Stored
        DocMgr-->>Orch: Return existing document
    else Generate Document
        DocMgr->>PDF: generatePdf(immutableSnapshot)
        PDF-->>DocMgr: byte[] (PDF-1.4 binary)
        DocMgr->>Store: storeDocument(invoiceNumber, version, pdfBytes)
        Store-->>DocMgr: storageReference
        DocMgr->>Store: verifyIntegrity(storageReference, sha256)
        Store-->>DocMgr: verified (boolean)
        DocMgr-->>Orch: InvoiceDocumentEntity (STORED)
    end

    Orch->>Deliv: queueInvoiceDelivery(invoice, document, AUTOMATIC, actor)
    Deliv->>Deliv: Check duplicate idempotency key
    alt Already Queued/Sent
        Deliv-->>Orch: Return existing delivery
    else Queue & Send
        Deliv->>Email: sendEmail(SendEmailRequest)
        alt Success
            Email-->>Deliv: EmailResponse (SUCCESS)
            Deliv->>Deliv: status = SENT
        else Transient Failure
            Email-->>Deliv: Exception (Timeout)
            Deliv->>Deliv: status = RETRY_PENDING, nextAttemptAt = now + backoff
        end
        Deliv-->>Orch: InvoiceDeliveryEntity
    end

    Cust->>DocMgr: GET /api/v1/billing/customer/invoices/{id}/download
    DocMgr->>Cust: Stream PDF binary with secure headers
```

---

## 3. Core Principles & Non-Negotiable Invariants

1. **Snapshot Immutability Separation**:
   - The financial invoice snapshot (`InvoiceEntity` and `InvoiceLineEntity` / `snapshot_json`) is completely decoupled from document rendering.
   - Re-generating or downloading a PDF never recalculates product prices, discounts, taxes, or invoice totals from active catalog tables.
2. **Deterministic Cryptographic Verification**:
   - Every stored PDF has its SHA-256 hash computed upon generation and recorded in `billing_invoice_documents.checksum_sha256`.
   - Before downloads or during admin health checks, the document on disk can be cryptographically verified against the recorded hash.
3. **Path Traversal & IDOR Defense**:
   - Absolute file paths are never accepted from clients or exposed over HTTP.
   - Storage references are sanitized and validated against the configured base directory.
   - Customers may only access documents belonging to their own user account or companies where they possess verified billing permissions.
4. **Idempotent Asynchronous Operations**:
   - Document generation is idempotent on `(invoice_id, document_version)`.
   - Automatic invoice notifications use deterministic idempotency keys (`INV_DELIV_AUTO_{invoiceId}_{documentId}`).
   - Duplicate webhook or invoice-finalized events never cause duplicate emails or duplicate invoices.
