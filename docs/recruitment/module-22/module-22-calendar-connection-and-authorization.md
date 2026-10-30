# Module 22 — Calendar Connection & Authorization Management

## 1. Connection Lifecycle & States

In HirrApp, an external calendar connection links an authenticated HirrApp user (`User`) to an external calendar account (Google or Microsoft) via OAuth 2.0 authorization tokens.

The lifecycle of a `CalendarConnection` is governed by explicit status transitions:

```mermaid
stateDiagram-v2
    [*] --> CONNECTING: initiateOAuth()
    CONNECTING --> CONNECTED: handleCallback()
    CONNECTED --> CONNECTED: refreshAccessToken()
    CONNECTED --> EXPIRED: token refresh fails
    EXPIRED --> CONNECTED: re-authenticate / callback
    CONNECTED --> DISCONNECTED: disconnect()
    EXPIRED --> DISCONNECTED: disconnect()
    DISCONNECTED --> [*]: Connection Terminated
```

| State | Description | Inbound/Outbound Sync Permitted |
| :--- | :--- | :--- |
| `CONNECTING` | OAuth state created, user redirected to provider consent screen. | No |
| `CONNECTED` | Access and refresh tokens encrypted and active. | Yes |
| `EXPIRED` | Refresh token expired, revoked externally, or invalid. | No (user prompted to reconnect) |
| `DISCONNECTED` | User revoked integration in HirrApp; credentials cleared. | No |

---

## 2. OAuth 2.0 Security & PKCE / State Protections

Calendar integrations adhere to strict OAuth 2.0 security standards:

1. **Anti-CSRF State Parameter**:
   - When `initiateOAuth(provider, userEmail)` is called, a high-entropy UUID state token is generated and persisted in `OAuthState`:
     ```java
     OAuthState oauthState = OAuthState.builder()
             .state(UUID.randomUUID().toString())
             .user(user)
             .provider(provider)
             .expiresAt(LocalDateTime.now().plusMinutes(10))
             .used(false)
             .build();
     ```
   - On callback receipt, the state is verified for exact match, ownership, single-use (`used == false`), and validity window (`expiresAt > now`).
2. **Replay & Hijacking Defense**:
   - An authorization code and state token cannot be replayed. Once processed, `oauthState.setUsed(true)` is committed immediately.
3. **Encrypted Token Storage**:
   - Access tokens and refresh tokens are encrypted at rest using AES-256 via `TokenEncryptionService`:
     ```java
     connection.setAccessToken(tokenEncryptionService.encrypt(tokenResult.getAccessToken()));
     connection.setRefreshToken(tokenEncryptionService.encrypt(tokenResult.getRefreshToken()));
     ```
   - Plaintext tokens are NEVER stored in the database, logged in logs, or returned in API responses.

---

## 3. Ownership & Tenant Boundaries

- **User Ownership**: Every `CalendarConnection` has a non-nullable `user_id` foreign key. A user can only inspect, list, select calendars, or disconnect their own connections:
  ```java
  CalendarConnection connection = calendarConnectionRepository.findByIdAndUserId(connectionId, user.getId())
          .orElseThrow(() -> new ResourceNotFoundException("Calendar connection not found with ID: " + connectionId));
  ```
- **Cross-Tenant Isolation**: Users belonging to Company A cannot view or manipulate calendar connections belonging to Company B.
- **Principle of Least Privilege Scopes**:
  - Google: Only `https://www.googleapis.com/auth/calendar.events` (managing interview events) is requested. Full Google Drive, Gmail, or Contact access is strictly avoided.
  - Microsoft: Only `Calendars.ReadWrite`, `offline_access`, and `User.Read` are requested.

---

## 4. Disconnect Invariants & Historical Preservation

When a user calls `DELETE /api/calendar/connections/{id}`:
1. `connection.setStatus(CalendarConnectionStatus.DISCONNECTED)`.
2. `connection.setAccessToken(null)` and `connection.setRefreshToken(null)` are wiped to prevent any future outbound synchronization attempts.
3. **Historical Record Preservation**: Canonical interview records (`interviews`), status histories (`interview_status_history`), and existing external mappings (`external_calendar_events`) remain intact in the HirrApp database for audit and compliance.
4. Disconnecting a calendar NEVER deletes or cancels canonical internal interviews.

