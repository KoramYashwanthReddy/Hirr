# Module 37 — Acceptance Checklist: Secure Attachment Service, File Storage & Access-Controlled Downloads

## 1. Architectural & Database Integrity

- [x] **Canonical Ticket Binding**: Every attachment is bound to an authoritative canonical ticket reference (`ticketReference`).
- [x] **Database Migration**: `V250_1__support_attachment_service_and_storage.sql` creates `support_attachments` table with appropriate columns, constraints, and indexes.
- [x] **Schema Parity**: Appended canonical DDL directly into `src/main/resources/db/schema.sql`.
- [x] **Architectural Catalog**: Created `src/main/resources/architecture/support-attachment-governance-catalog.json` with seed attachments, allowed media types, and constraints.
- [x] **Strict Visibility Partitioning**: `visibility = 'PUBLIC'` for customer-visible files; `visibility = 'INTERNAL'` for staff-only files. Internal files are never returned to customers or accessible via IDOR.

---

## 2. Storage & Upload Process

- [x] **Storage Abstraction**: `SupportAttachmentStorageService` and `LocalFileSystemSupportAttachmentStorageService` implement provider-neutral storage abstraction with externalized `StorageProperties`.
- [x] **Opaque Storage Keys**: Storage paths generated independently of user filenames (`tickets/{ref}/{yearMonth}/{attId}-{sanitizedFilename}`).
- [x] **Path Traversal Protection**: Rejects null bytes, `..`, and ensures resolved path remains inside storage root.
- [x] **Upload Validation**:
  - Empty files rejected (`BadRequestException`).
  - Oversized files (>10MB) rejected (`BadRequestException`).
  - Dangerous extensions (`.exe`, `.sh`, `.bat`, etc.) rejected.
  - Allowed extensions (`png`, `jpg`, `pdf`, `docx`, `txt`, `csv`, `xlsx`, `log`, `json`) enforced.
  - Filename length and characters validated and sanitized.
- [x] **SHA-256 Checksum**: Computed and persisted with attachment metadata.
- [x] **Audit Trail**: Dispatches `ATTACHMENT_UPLOADED` activity record to `TicketHistoryService`.

---

## 3. Access-Controlled Downloads & API Governance

- [x] **Authenticated Endpoints**:
  - `POST /api/v1/support/tickets/{ticketReference}/attachments`
  - `GET /api/v1/support/tickets/{ticketReference}/attachments`
  - `GET /api/v1/support/tickets/{ticketReference}/attachments/summary`
  - `GET /api/v1/support/attachments/{attachmentId}`
  - `GET /api/v1/support/attachments/{attachmentId}/download`
  - `DELETE /api/v1/support/attachments/{attachmentId}`
- [x] **Anti-IDOR & Tenant Isolation**: Verifies ticket requester / company scope. Non-authorized callers receive `404 Not Found` (anti-enumeration).
- [x] **Customer Internal Note Protection**: Customers attempting to list or download `INTERNAL` attachments receive `404 Not Found`.
- [x] **Download Safety Headers**: `Content-Disposition: attachment; filename="..."`, `X-Content-Type-Options: nosniff`, `Cache-Control: private, no-cache, no-store, must-revalidate`.
- [x] **Lifecycle Enforcement**: Only `AVAILABLE` attachments can be downloaded; `DELETED` or missing objects produce safe errors.

---

## 4. Frontend Integration

- [x] **Customer Support Portal (`help.html` & `help.js`)**:
  - Added attachment controls to message composer (`#input-customer-message-file`, `#btn-customer-attach-file`, `#customer-file-selected-chip`).
  - Added dedicated ticket attachments list (`#hlp-attachments-section`, `#hlp-attachments-list`).
  - Download handling via `downloadAttachmentBlob`.
  - Max 10MB client check and safe HTML escaping.
- [x] **Support Agent Workspace (`index.html` & `script.js`)**:
  - Dedicated `#panel-ticket-attachments` in ticket details drawer.
  - Public vs Internal badges (`[PUBLIC — CUSTOMER VISIBLE]` in cyan vs `[INTERNAL ONLY]` in amber).
  - Visibility selector (`PUBLIC` vs `INTERNAL`) during agent file upload.
  - Full download and reload wiring.

---

## 5. Scope Boundary Compliance

- [x] **Module 37 Scope Honored**: Focuses strictly on secure attachments, storage, and access-controlled downloads.
- [x] **Module 38 Deferred**: Full malware scanning, antivirus engines, and quarantine pipelines have NOT been started.
- [x] **Subsequent Modules Untouched**: Modules 39-45, 92, 103 remain completely untouched.

