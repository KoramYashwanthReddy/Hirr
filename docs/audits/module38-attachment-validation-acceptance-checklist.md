# Module 38: Attachment Validation, Malware Scanning & Sensitive Data Protection — Acceptance Checklist

| Item | Requirement | Verification Method | Status |
|------|-------------|---------------------|--------|
| **1** | Multi-Tier Scanning Architecture | `AttachmentValidationPipelineImpl`, `ClamAvAttachmentScanner`, `RuleBasedAttachmentScanner` | ✅ Completed |
| **2** | ClamAV Network Daemon Integration | TCP socket with `zINSTREAM\0` chunked protocol and `zPING` health check | ✅ Completed |
| **3** | Heuristic & File Signature Inspection | EICAR detection, PE/MZ executable headers, Zip Slip, Decompression bomb protection | ✅ Completed |
| **4** | Sensitive Data Protection | Luhn-validated credit card PANs, SSNs, credentials flagged without raw text leakage | ✅ Completed |
| **5** | Fail-Closed Invariant | Attachments blocked if scanning times out, encounters errors, or is skipped | ✅ Completed |
| **6** | Quarantine Isolation | Quarantined files permanently barred from download; customers receive 404 anti-enumeration | ✅ Completed |
| **7** | Database Migration & Indexing | `V251_1` adds `validation_status`, `scan_status`, `scanned_at`, `scanner_name`, etc. | ✅ Completed |
| **8** | Staff Rescan REST Endpoint | `POST /api/v1/support/attachments/{attachmentId}/rescan` with staff authorization | ✅ Completed |
| **9** | Agent Workspace UI Integration | Security badges (`CLEAN`, `QUARANTINED`, `SENSITIVE`), disabled downloads, rescan button | ✅ Completed |
| **10** | Customer Portal UI Safety | Verified safe indicators, clean attachment filtering, safe quarantine notifications | ✅ Completed |
| **11** | Automated Backend Tests | `AttachmentSecurityScanTest` covering clean, EICAR, disguised binaries, zip slips, fail-closed, rescan | ✅ Completed |
| **12** | Automated Frontend Tests | `support-attachment-security-scan-governance.test.mjs` (18/18 tests passing) | ✅ Completed |
| **13** | Regression Safety | All 12 support frontend test suites passing (87/87 tests) | ✅ Completed |

