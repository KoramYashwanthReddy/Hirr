# CALENDAR SECURITY AND PRIVACY SPECIFICATION

**Module:** 31 of 50 — Calendar Integration & Working Hours Sync  
**Architecture Standard:** HirrApp Enterprise Microservices  
**Date:** 2026-10-25  

---

## 1. Credential Security & Encryption at Rest

1. **AES-256 Encryption:** All OAuth access tokens and refresh tokens are encrypted using AES-256 with Galois/Counter Mode (GCM) or CBC before storage in the `calendar_connections` table.
2. **Key Derivation:** Master encryption keys are derived from high-entropy environment variables (`APP_SECURITY_ENCRYPTION_KEY`) and are never hardcoded in source control.
3. **No Credential Leakage:** API response DTOs (`CalendarConnectionDto`) explicitly omit access and refresh tokens. Serializers use `@JsonIgnore` and selective projection.

---

## 2. OAuth 2.0 State & CSRF Protection

1. **Cryptographic State Parameter:** During OAuth initiation (`/api/v1/calendar/connect/{provider}`), the server generates a cryptographically random UUID or signed token stored in the user's session.
2. **Callback Validation:** In the OAuth callback (`/api/v1/calendar/callback/{provider}`), the returned `state` parameter must match the expected state. Mismatched or missing states are rejected with HTTP 400 Bad Request.
3. **Exact Redirect URI Matching:** Registered redirect URIs are strictly validated against allowlisted URLs configured in application properties.

---

## 3. Privacy & Data Minimization

1. **Free/Busy Minimization:** The calendar synchronization engine ingests only start time, end time, and busy/free status. Meeting descriptions, attendee email lists, meeting attachments, and non-interview meeting titles are stripped and never stored.
2. **Access Control:** Interviewers can only view and manage their own calendar connections and working hours. Company recruiters may view availability slots for interview scheduling purposes, but cannot modify an interviewer's personal calendar connection.\n