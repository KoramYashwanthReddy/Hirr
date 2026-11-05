# Module 35 — Storage and Privacy Strategy

## 1. Overview
Module 35 establishes clear responsibilities across URL state, in-memory state, session storage, and persistent backend storage, strictly preventing privacy leaks or unauthorized data exposure.

---

## 2. Storage Tier Responsibilities

| Storage Tier | Scope | Responsibilities | Data Retained | Prohibited Data |
|---|---|---|---|---|
| **URL Parameters** | Public / Shareable | Restorable search context across bookmarks, shared links, and browser history. | `q`, `type`, `page`, `sort`, `location`, `workMode`, `company`, `experience`. | Auth tokens, credentials, internal IDs, raw candidate profiles. |
| **In-Memory State** | Tab / Execution | Ephemeral UI lifecycle, active search request tracking, and DOM coordination. | `submittedQuery`, `typedQuery`, `status`, `requestId`, `totalCount`, `errorMessage`. | Long-term history across user accounts. |
| **Session Storage** | Tab / Session | Transient draft inputs or scroll positions if needed within the active browser tab. | Ephemeral draft text. | Sensitive candidate documents or authentication tokens. |
| **Local Storage** | Browser / Device | Global user preferences (dark/light theme) and authenticated session token managed by `authManager`. | `hyrr_access_token`, `theme`. | Search result payloads, query history, candidate records. |
| **Module 33 Backend** | Persistent / Tenant | Authoritative personal recent search history and aggregated trending popular queries. | Bounded recent searches (20 max), aggregated popular queries. | Unencrypted client-side query logs. |

---

## 3. Privacy & Multi-User Session Isolation
1. **Zero Client-Side History DB**:
   - The browser does not store a duplicate copy of the user's search history in `localStorage`.
   - All recent search operations strictly call Module 33's authenticated backend endpoints (`/api/v1/search/recent`).
2. **Account Switching & Logout Hygiene**:
   - When the user logs out or switches accounts, `searchState.clearSessionState()` resets all in-memory search parameters, aborts active requests, and clears recent chips.
   - Prevents one user's private search terms or filtered queries from leaking into another user's session on a shared computer.

