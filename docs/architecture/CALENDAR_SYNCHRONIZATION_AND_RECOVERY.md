# CALENDAR SYNCHRONIZATION AND RECOVERY ARCHITECTURE

**Module:** 31 of 50 — Calendar Integration & Working Hours Sync  
**Architecture Standard:** HirrApp Enterprise Microservices  
**Date:** 2026-10-25  

---

## 1. Synchronization Lifecycle

Synchronization between HirrApp and external calendar providers (Google Calendar, Microsoft Outlook) operates in two modes:

1. **Incremental Synchronization (Delta Sync):**
   - Uses provider sync tokens (`nextSyncToken` in Google Calendar, `@odata.deltaLink` in Microsoft Graph).
   - Only events added, modified, or deleted since the last checkpoint are retrieved and applied.
   - Prevents full calendar re-crawling and reduces provider rate-limit consumption.

2. **Full Resynchronization (Recovery Mode):**
   - Triggered when the sync token expires (`410 Gone` from Google API or delta sync error from Microsoft).
   - Re-queries the active bounded window (default: 30 days past to 90 days future) and re-establishes a fresh synchronization cursor.

---

## 2. Resilience and Retry Policies

- **Rate Limit Handling:** Exponential backoff with full jitter when external providers return HTTP 429 Too Many Requests or HTTP 503 Service Unavailable.
- **Circuit Breaker:** Resilience4j circuit breakers trip if provider failure rate exceeds 50% over a sliding window of 20 calls, gracefully falling back to cached availability and notifying the user.
- **Token Refresh Coordination:** Access tokens have an expiration timestamp. When within 5 minutes of expiration, the synchronization engine automatically executes an OAuth refresh token exchange before calling external APIs.\n