# Module 37 — Secure Attachment Service, File Storage & Access-Controlled Downloads

## 1. Architectural Purpose & Objectives

Module 37 establishes the enterprise file attachment subsystem for HirrApp's Customer Support System (Phase 8, Module 2 of 5). It provides secure, private file storage, fine-grained access control, tenant isolation, and auditable attachment associations for canonical support tickets (`TICK-...`), customer-visible conversation messages (Module 36), and authorized internal notes (Module 34).

---

## 2. Invariants & Security Principles

1. **Canonical Ticket Binding**: Every attachment belongs to an authoritative canonical ticket reference (`ticketReference`). An attachment cannot exist as a disconnected orphan file.
2. **Strict Visibility Partitioning (`PUBLIC` vs `INTERNAL`)**:
   - `PUBLIC`: Customer-visible attachments (screenshots, customer error logs, receipts, public PDFs). Accessible to ticket requester and authorized support staff.
   - `INTERNAL`: Internal diagnostics, confidential staff records, and attachments associated with Module 34 internal notes. **Strictly inaccessible to customers.** Attempted customer listing or direct IDOR download returns `404 Not Found` (anti-enumeration).
3. **Authenticated Server-Derived Attribution**:
   - Uploader user ID, email, display name, role, and type (`CUSTOMER` vs `AGENT`) are extracted strictly from the security context (`UserPrincipal` / Spring Security `Authentication`).
   - Customers cannot submit `visibility = 'INTERNAL'` or associate files with internal notes (`noteId`).
4. **Opaque Storage Keys & Path Traversal Protection**:
   - Storage keys are independently generated (e.g. `tickets/{ticketReference}/{yearMonth}/{attachmentId}-{sanitizedFilename}`) and completely uncoupled from raw user input.
   - Path normalization rejects null bytes (`\0`), directory traversal sequences (`..`), and ensures containment within the configured storage root.
5. **Safe Download Headers**:
   - Downloads return `X-Content-Type-Options: nosniff`, `Cache-Control: private, no-cache, no-store, must-revalidate`, `Content-Disposition: attachment; filename="sanitized"`, and validated `Content-Type`.
6. **Storage Consistency & Integrity**:
   - Only attachments in lifecycle status `AVAILABLE` may be downloaded. Incomplete (`PENDING`), `REJECTED`, or `DELETED` records reject download requests.
   - SHA-256 integrity checksums are computed and stored upon upload.

---

## 3. Subsystem Architecture & Data Flow

```mermaid
flowchart TD
    subgraph Frontend Clients
        CP["Customer Support Portal\n(/user/help/help.html)"]
        AW["Agent Workspace Drawer\n(/admin/support-tickets/index.html)"]
    end

    subgraph REST API & Security
        CTRL["SupportAttachmentController\n(/api/v1/support/tickets/{ref}/attachments\n/api/v1/support/attachments/{id}/download)"]
        SEC["SecurityUtils (Principal Derivation)"]
        AUTH["Anti-IDOR & Tenant Authorization"]
        AUDIT["TicketHistoryService (Activity Audit Trail)"]
    end

    subgraph Service & Storage Layer
        SVC["SupportAttachmentServiceImpl"]
        STORE["LocalFileSystemSupportAttachmentStorageService\n(data/support-attachments)"]
    end

    subgraph Persistence
        SA[("support_attachments\n(PostgreSQL)")]
        ST[("support_tickets\n(Canonical Ticket)")]
    end

    CP -->|Multipart POST /attachments\nGET /download| CTRL
    AW -->|Multipart POST /attachments\nGET /download| CTRL
    CTRL --> SEC
    CTRL --> AUTH
    CTRL --> SVC
    SVC --> STORE
    SVC --> SA
    SVC -.->|Logs ATTACHMENT_UPLOADED| AUDIT
    AUTH -.->|Validates Ownership & Scope| ST
```

---

## 4. Entity-Relational Model

```mermaid
erDiagram
    SUPPORT_TICKETS ||--o{ SUPPORT_ATTACHMENTS : "has 0..*"
    SUPPORT_CONVERSATIONS ||--o{ SUPPORT_ATTACHMENTS : "optionally references"
    SUPPORT_MESSAGES ||--o{ SUPPORT_ATTACHMENTS : "optionally bound to"
    SUPPORT_INTERNAL_NOTES ||--o{ SUPPORT_ATTACHMENTS : "optionally bound to"

    SUPPORT_ATTACHMENTS {
        bigint id PK
        varchar attachment_id UK "ATT-..."
        varchar ticket_reference FK
        varchar conversation_id
        varchar message_id
        varchar note_id
        bigint uploader_user_id
        varchar uploader_email
        varchar uploader_name
        varchar uploader_role
        varchar uploader_type "CUSTOMER | AGENT | SYSTEM"
        varchar company_id
        varchar original_filename
        varchar sanitized_filename
        varchar media_type
        bigint file_size
        varchar storage_key
        varchar storage_provider "LOCAL_FILESYSTEM"
        varchar visibility "PUBLIC | INTERNAL"
        varchar status "AVAILABLE | PENDING | REJECTED | DELETED"
        varchar sha256_checksum
        timestamp created_at
        timestamp updated_at
        bigint version
    }
```

---

## 5. REST API Specifications

| Method | Endpoint | Authorization | Description |
|---|---|---|---|
| `POST` | `/api/v1/support/tickets/{ticketReference}/attachments` | Authenticated Participant / Support Staff | Uploads a multipart attachment (`file`), optional `messageId`, `noteId`, `visibility`. |
| `GET` | `/api/v1/support/tickets/{ticketReference}/attachments` | Authenticated Participant / Support Staff | Lists attachments for ticket. Customers receive only `PUBLIC` attachments. |
| `GET` | `/api/v1/support/tickets/{ticketReference}/attachments/summary` | Authenticated Participant / Support Staff | Returns counts of public and internal attachments and total bytes. |
| `GET` | `/api/v1/support/attachments/{attachmentId}` | Authenticated Participant / Support Staff | Retrieves attachment metadata. Internal attachments return 404 to non-staff. |
| `GET` | `/api/v1/support/attachments/{attachmentId}/download` | Authenticated Participant / Support Staff | Streams file bytes with safe attachment download headers. |
| `DELETE` | `/api/v1/support/attachments/{attachmentId}` | Original Uploader / Support Staff | Soft-deletes attachment metadata (`status = 'DELETED'`). |

---

## 6. Allowed & Prohibited File Extensions

- **Allowed Formats**: `.png`, `.jpg`, `.jpeg`, `.gif`, `.webp`, `.pdf`, `.txt`, `.csv`, `.docx`, `.xlsx`, `.log`, `.json`.
- **Prohibited Dangerous Extensions**: `.exe`, `.bat`, `.cmd`, `.sh`, `.ps1`, `.vbs`, `.js`, `.jar`, `.war`, `.php`, `.py`, `.dll`, `.so`, `.com`, `.scr`.
- **Maximum File Size**: 10 Megabytes (10,485,760 bytes).

