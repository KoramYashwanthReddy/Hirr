# Evidence History, Attachment Integrity & Secure Retention Policies

## Architectural Overview
Module 40 completes Phase 8 (Conversation & Attachment Services) of the HirrApp Enterprise Support System. It provides cryptographic content integrity verification, append-only operational evidence recording, and multi-tier retention policy lifecycle governance for all case attachments.

### Core Architectural Invariants
1. **Fail-Closed Download Gating**: Every attachment download calculates the SHA-256 digest of retrieved bytes against the recorded expected checksum. If any mismatch occurs, the download is blocked, attachment status transitions to `INTEGRITY_FAILED`, and an immutable security incident evidence record is persisted without overwriting the expected checksum.
2. **Append-Only Evidence Ledger**: All attachment lifecycle transitions (`ATTACHMENT_UPLOADED`, `ATTACHMENT_VALIDATED`, `MALWARE_SCANNED`, `INTEGRITY_VERIFIED`, `INTEGRITY_MISMATCH`, `ATTACHMENT_DOWNLOADED`, `RETENTION_HOLD_APPLIED`, `RETENTION_HOLD_REMOVED`, `DELETION_COMPLETED`) are recorded in an append-only audit table (`support_attachment_evidence`) with actor, role, timestamp, and metadata.
3. **Precedence Hierarchy for Retention Policies**: Retention policy evaluation strictly enforces:
   - **Company Tenant Scope** (highest priority)
   - **Ticket Category Scope** (medium priority)
   - **Global Default Scope** (fallback)
4. **Retention Hold Precedence**: Active legal and regulatory holds (`retention_hold = TRUE`) strictly prevent scheduled retention expiry deletion as well as manual agent deletions.
5. **Safe Quarantine & Tamper Isolation**: Expiry evaluation automatically preserves files in `QUARANTINED`, `SCAN_FAILED`, or `INTEGRITY_FAILED` status for compliance forensics.

