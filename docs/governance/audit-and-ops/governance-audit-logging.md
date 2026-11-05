# Module 40 — Audit Logging & Cryptographic Integrity Verification

## 1. Overview
Audit logs in HirrApp provide an immutable, verifiable ledger of all administrative and security actions across the platform.

---

## 2. Cryptographic Hash Chaining Specification

Each audit record contains:
1. `integrity_hash`: The SHA-256 HMAC of the current record data plus previous hash.
2. `previous_hash`: The `integrity_hash` of the immediately preceding record, or `"GENESIS_BLOCK"` for the root record.

### Hash Payload Formula
```
payload = previousHash + "|" + eventRef + "|" + timestamp + "|" + actorEmail + "|" + action + "|" + outcome + "|" + severity
hash = HMAC_SHA256(secretKey, payload)
```

Where:
- `secretKey`: Derived from `hyrrapp.governance.audit.integrity-secret`.
- `timestamp`: Normalized to seconds precision (`truncatedTo(ChronoUnit.SECONDS)`).

---

## 3. Tamper Detection & Verification Flow

1. **Sequential Chain Scan:** Query all records ordered by `timestamp ASC`.
2. **Deterministic Re-Evaluation:** For each record $i$, compute $H_i' = \text{computeHash}(L_i, H_{i-1})$.
3. **Integrity Validation:** If $H_i' \neq L_i.\text{integrityHash}$, record is marked as tampered and added to `corruptedEventReferences`.
4. **Outcome Reporting:** Return `chainValid`, `validRecordsCount`, and `tamperedRecordsCount`.

---

## 4. Sensitive Data Sanitization & Compliance
Prior to computing hashes and storing logs:
- JSON metadata and details strings are passed through `AuditIntegrityService.sanitizeMetadata`.
- Regex mask replaces sensitive keys (`password`, `secret`, `rawToken`, `refreshToken`, `cvv`, `token`, `apiKey`, `cardNumber`) with `[REDACTED]`.

---

## 5. CSV Export & Injection Safeguards
CSV exports (`GET /api/v1/audit/events/export`) format records according to RFC 4180 with UTF-8 BOM.
To prevent CSV Formula Injection in desktop spreadsheet tools (Excel, LibreOffice Calc):
- Any cell starting with `=`, `+`, `-`, `@`, `\t`, or `\r` is automatically prefixed with a single quote (`'`).
- Internal quotes are escaped as `""`.
