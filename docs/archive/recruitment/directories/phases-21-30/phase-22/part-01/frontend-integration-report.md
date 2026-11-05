# Module 22: Frontend Client Adapter & User Experience Report

## 1. Overview

In alignment with HirrApp's architectural guidelines (Vanilla JavaScript, zero modern build toolchains, zero external frontend dependencies), Module 22 introduces a native frontend API client:
- Location: `src/main/resources/static/app/recruiter/calendar-sync.api.js`
- Target users: Recruiters, Hiring Managers, Interviewers, and Platform Administrators.

---

## 2. Frontend Architecture & API Client Design

The `CalendarSyncApi` module exposes an asynchronous object literal wrapping standard browser `fetch` calls, automatically injecting Bearer JWT tokens from `localStorage.getItem('token')` or `sessionStorage.getItem('token')`.

### Public Methods:
1. `getConnections()`:
   Fetches all active calendar provider links for the authenticated recruiter.
2. `disconnect(connectionId)`:
   Sends `DELETE /api/v1/calendar/connections/{connectionId}` and triggers UI update.
3. `initiateOAuth(provider, redirectUri)`:
   Requests authorization URL and initiates OAuth consent window or redirect.
4. `syncInterview(interviewId)`:
   Triggers manual on-demand re-synchronization (`POST /api/v1/calendar/interviews/{interviewId}/sync`).
5. `downloadIcs(interviewId)`:
   Streams raw `.ics` file as an automatic browser download trigger without page reloading.

---

## 3. UI Component Integration & Error Handling

### 3.1 Connection Management Pill
- Renders provider status badges:
  - `CONNECTED`: Green indicator, showing email account and last sync time.
  - `EXPIRED`: Amber indicator with a **"Reconnect"** CTA button when an OAuth token has been revoked or expired.
  - `DISCONNECTED`: Gray indicator with **"Connect Google Calendar"** or **"Connect Microsoft Outlook"** buttons.

### 3.2 Interview Detail Sync Widget
- In the Interview Detail modal, recruiters and interviewers can view:
  - Sync status indicator: `Synced to Google Calendar` / `Pending Sync` / `Failed`.
  - **"Re-sync Calendar"** action button with spinner state during execution.
  - **"Download .ics"** button for offline calendar importing.

### 3.3 Defensive Error Feedback
- If third-party sync encounters network timeout or provider downtime, the UI displays a non-blocking toast:
  > *"Interview scheduled successfully. External calendar sync is queued for retry."*
  This reinforces failure isolation to the recruiter—the interview itself is safely scheduled regardless of calendar API availability.

