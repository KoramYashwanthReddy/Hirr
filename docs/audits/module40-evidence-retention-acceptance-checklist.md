# Module 40: Evidence History, Attachment Integrity & Secure Retention Policies Checklist

## Acceptance Criteria
- [x] Cryptographic SHA-256 calculation on upload and verification during download
- [x] Fail-closed download gating on checksum mismatch (setting status to INTEGRITY_FAILED)
- [x] Zero silent overwrite of expected checksum when mismatch is detected
- [x] Immutable append-only evidence history recording for all attachment operations
- [x] Configurable retention policies supporting Company, Category, and Global scopes
- [x] Deterministic precedence evaluation: Company > Category > Global
- [x] Retention holds prevent automated expiry deletion and manual agent deletion
- [x] Bounded expiry batch evaluation with quarantine preservation safeguards
- [x] REST endpoints for evidence, integrity verification, retention policies, and hold controls
- [x] Frontend agent workspace UI integration with badges, modals, timeline, and actions
- [x] Full automated backend and frontend test suite passes without regression

