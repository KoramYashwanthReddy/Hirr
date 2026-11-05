# Module 17 — Privacy and Field-Allowlist Validation

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 17 — Search Data Validation and Source-to-Index Consistency  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Prohibited Sensitive Field Guard

Search indices must never store credentials, authentication secrets, tokens, or unapproved PII. `PrivacyAndAllowlistValidator.java` inspects every document envelope and indexed JSON structure for prohibited terms:

### Forbidden Key Terms:
- `password`, `passwd`
- `secret`
- `token`, `auth_token`
- `credential`
- `apikey`, `api_key`
- `ssn`
- `private_contact`
- `salary_offer_internal`
- `private_notes`

---

## 2. Zero-Leakage Audit Reporting

If a prohibited field is detected:
1. **Finding Recorded:**
   - **Rule ID:** `RULE_PRIVACY_PROHIBITED_FIELD`
   - **Severity:** `CRITICAL`
   - **Category:** `PRIVACY`
   - **Status:** `[PROHIBITED_FIELD_EXPOSED]`
2. **Value Masking Invariant:**
   - The actual secret or sensitive value is **strictly suppressed and masked**.
   - Audit logs, reports, and exception messages record only the offending field name and metadata, never the credential payload.

