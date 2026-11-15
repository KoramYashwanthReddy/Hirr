# SRUI-14 — Existing Conversation, Internal Notes, Attachments & Secure Evidence UI Integration

**Status:** COMPLETED  
**Date:** 2026-11-14  
**Module Code:** SRUI-14  
**Target Capabilities:** Customer Conversations (M36), Internal Support Notes (M34), Secure Attachments (M37), Malware Protection (M38), File Evidence & Cryptographic Integrity (M40).

---

## 1. Executive Summary

Module SRUI-14 implements and validates full-stack UI and API integration for existing HirrApp support communication, internal collaboration, and evidence governance. The implementation strictly adheres to role-based access boundaries, prevents accidental disclosure of privileged internal notes to external customers, enforces cryptographic verification of evidence artifacts, and complies with the Four-File Rule for company-owner support surfaces.

---

## 2. Repository Audit & Architecture Mapping

| Layer / Feature | Canonical Backend Controller / Service | Customer Surface (`frontend/app/user/help/` & `company-owner/tickets/`) | Agent Workspace Surface (`frontend/app/admin/support-tickets/`) |
| :--- | :--- | :--- | :--- |
| **Customer Conversations** (Module 36) | `SupportConversationController`<br>`/api/v1/support/tickets/{ref}/conversation/messages` | Public messaging only (`visibility == 'PUBLIC'`). Real-time timeline rendering, sanitization. | Dual-channel: Customer visible reply composition + threaded internal note pane. |
| **Internal Notes** (Module 34) | `SupportInternalNoteController`<br>`/api/v1/support/tickets/{ref}/internal-notes` | **STRICTLY EXCLUDED** (Zero calls, zero DOM containers, zero leakage). | Full threaded internal discussions, agent mentions, reply threads. |
| **Secure Attachments** (Module 37) | `SupportAttachmentController`<br>`/api/v1/support/tickets/{ref}/attachments` | Public attachments only (`PUBLIC`, `AVAILABLE`, `CLEAN`). Client-side 10MB limit. | All ticket attachments (public & internal), metadata badges, upload, delete. |
| **Malware Protection** (Module 38) | `SupportAttachmentController`<br>`/api/v1/support/attachments/{id}/rescan` | Quarantined files masked/blocked (`scanStatus == 'INFECTED'`). | Scan badges (`CLEAN`, `PENDING`, `INFECTED`), on-demand rescan trigger. |
| **Evidence & Integrity** (Module 40) | `SupportEvidenceRetentionController`<br>`/api/v1/support/attachments/{id}/evidence` | **STRICTLY EXCLUDED** | SHA-256 integrity check, on-demand verification, retention holds & policies. |

---

## 3. Key Implementation Details

### A. Customer & Company Owner Isolation
1. **Four-File Rule Compliance**:
   - `frontend/app/company-owner/tickets/` strictly maintains exactly 4 files:
     - `tickets.html`
     - `tickets.css`
     - `tickets.js`
     - `tickets.api.js`
2. **Confidentiality Guardrails**:
   - `tickets.api.js` connects directly to real backend endpoints using `apiClient.get`, `apiClient.post`, and `apiClient.upload`.
   - Contains zero endpoints or methods related to internal notes (`/internal-notes`), evidence verification (`/evidence`, `/integrity`), or retention holds (`/retention`).
   - Customer-visible attachments are strictly filtered: `visibility === 'PUBLIC'`, `status === 'AVAILABLE'`, and `scanStatus === 'CLEAN'`.
3. **Upload Controls**:
   - Client-side size guard enforcing maximum file size of 10 MB (`10 * 1024 * 1024` bytes) with immediate inline user feedback prior to network transmission.
   - Double-submit prevention and button locking during upload.

### B. Internal Support Agent Workspace (`frontend/app/admin/support-tickets/`)
1. **API Client Alignment (`api.js`)**:
   - Updated Modules 34, 36, 37, 38, and 40 API functions to strictly pass `getAuthHeaders()` with Bearer JWT tokens.
   - Removed artificial mock fallback returns on failure to guarantee fail-closed behavior.
2. **Sensitive State Cleanup (`script.js`)**:
   - When the ticket detail drawer is closed (`#btn-close-ticket-detail`), the workspace explicitly:
     - Resets `activeEditingReference = null`.
     - Clears the internal notes DOM list (`#container-internal-notes-list`).
     - Clears the conversation messages DOM list (`#drawer-conversation-messages`).
     - Clears the attachments DOM list (`#agent-attachments-list`).
     - Clears the timeline events container (`#container-ticket-timeline-drawer`).
   - Prevents stale or sensitive ticket data from leaking across ticket selection switches.
3. **Secure Evidence & Integrity Modal (Module 40)**:
   - Wired modal `#modal-attachment-evidence` for SHA-256 cryptographic verification and audit history.
   - Supports on-demand integrity recalculation (`#btn-verify-integrity-on-demand`) and legal retention holds (`#btn-toggle-apply-hold`, `#btn-confirm-apply-hold`, `#btn-remove-hold`).

---

## 4. Test & Governance Results

### Frontend Governance Suite (`frontend/tests/srui14-conversation-notes-attachments-governance.test.mjs`)
- **Suite 1**: Customer-Visible Ticket Conversations & Confidentiality Separation (Module 36) — **PASSED**
- **Suite 2**: Authorized Internal Support Notes & Case Discussions (Module 34) — **PASSED**
- **Suite 3**: Secure Attachment Upload, Validation & Malware Safeguards (Module 37 & 38) — **PASSED**
- **Suite 4**: Secure Evidence History, Cryptographic Integrity & Retention (Module 40) — **PASSED**
- **Suite 5**: Scope Boundaries, Sensitive State Cleanup & Four-File Rule Compliance — **PASSED**

### Total SRUI Regression Suites
- **43 tests** across SRUI-06, SRUI-07, SRUI-08, SRUI-09, SRUI-10, SRUI-11, SRUI-12, SRUI-13, and SRUI-14: **43 PASSED, 0 FAILED**.

---

## 5. Scope Boundaries & Next Steps
- **Excluded from SRUI-14**:
  - SRUI-15: Saved Replies, Macros, Knowledge Base & Pre-written Response Management (Module 39 / Module 26).
  - SRUI-16: Managerial Escalation, SLA Management & Advanced Governance.
- **Immediate Next Step**: Proceed with **SRUI-15** (Saved Replies, Response Templates & Knowledge Base Integration).

