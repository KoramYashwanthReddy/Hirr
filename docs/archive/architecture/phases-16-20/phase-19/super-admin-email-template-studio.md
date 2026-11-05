# Module 19 — Super Admin Email Template Studio

## 1. Purpose & Scope

Module 19 delivers HirrApp's **Super Admin Email Template Studio, Preview, Controlled Test Sending, Immutable Publishing & Auditable Version Rollback** capability inside `services/hyrrapp-notification-service` and the Super Admin frontend workspace (`/app/superadmin/email-template-studio/`).

It builds directly upon **Module 18 (`EmailTemplateRenderingEngine`)** as the single authoritative rendering, localization, accessibility, and security foundation—never introducing a competing renderer or duplicate template system.

---

## 2. Implemented Capabilities

1. **Template Library & Search**:
   - Seeds all 7 canonical Module 18 templates (`tpl-security-alert-v1`, `tpl-verification-workflow-v1`, `tpl-application-update-v1`, `tpl-interview-schedule-v1`, `tpl-calendar-reminder-v1`, `tpl-company-invitation-v1`, `tpl-general-notice-v1`) across English (`en`) and Arabic RTL (`ar`) variants on initialization.
   - Supports search by key, name, description, or family, plus filtering by `family`, `locale`, and `status` with bounded pagination.
2. **Draft Editing & Active Version Isolation**:
   - Saving a draft creates a new immutable version (`versionNumber = latestVersionNumber + 1`) with status `VALIDATED` or `VALIDATION_FAILED` while leaving `activeVersionNumber` and active published fields completely unchanged.
3. **Module 18 Validation & Isolated Sandboxed Preview**:
   - Validates required fields, variable contracts, unresolved `{{...}}` placeholders, URL scheme/host allowlists, CR/LF header injection, and XSS markup (`<script>`, `<iframe>`, `on*=`).
   - Renders HTML and plain-text previews using synthetic sample fixtures inside an isolated `<iframe sandbox="">` (`srcdoc`) with desktop (`600px`) and mobile (`375px`) viewport controls.
4. **Immutable Publication & Auditable Rollback**:
   - Enforces explicit confirmation, mandatory audit `changeReason`, optimistic locking (`expectedLockVersion` -> `409 Conflict` on stale edits), and pre-publication Module 18 validation gates.
   - Rollback re-validates a historical version and activates it by creating a new monotonically numbered immutable version (`restoredFromVersion = targetVersion`), preserving full publication history.
5. **Controlled Safe Test Sending**:
   - Enforces Super Admin authorization, server-side test recipient allowlisting (`superadmin@hyrrapp.com`, `qa-sandbox@hyrrapp.com`, `*@sandbox.hyrrapp.test`), idempotency keys, and per-administrator rate limiting (`5/min`).
   - Truthfully reports `BLOCKED_SMTP_PROVIDER_DISABLED` (`sent = false`) when live provider delivery is disabled in configuration (`hyrrapp.email.enabled=false`, pending Module 21), never fabricating a sent email.

