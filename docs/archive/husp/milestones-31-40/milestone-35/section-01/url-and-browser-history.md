# Module 35 — URL and Browser History Management

## 1. Overview
The URL serves as a restorable, shareable representation of the committed search context. Module 35 implements strict serialization, parsing, and browser history synchronization via `history.pushState()`, `history.replaceState()`, and the `popstate` event.

---

## 2. URL Serialization Rules

### 2.1 Shareable Non-Sensitive Parameters
Only non-sensitive, committed search parameters are serialized into the URL:
- `q`: Search query (omitted if blank).
- `type`: Search domain (omitted if `ALL`).
- `page`: Page index (omitted if `0`).
- `sort`: Sort key (omitted if `relevance`).
- `location`, `workMode`, `company`, `experience`: Active filter constraints (omitted if blank).

### 2.2 Parameters Excluded from URL
- Authentication tokens, API keys, and session secrets.
- Transient UI state (e.g. `loading`, open dropdown panels, hover indicators, active suggestion index).
- Request identifiers and internal performance timings.
- Sensitive candidate profile bodies or private company records.

---

## 3. Browser Back / Forward (`popstate`) Navigation

### 3.1 Loop-Free History Restoration
When the user clicks the browser Back or Forward button:
1. The browser emits a `popstate` event containing `event.state`.
2. `SearchStateManager.handlePopState(event)` engages an internal guard:
   ```javascript
   this.isNavigatingHistory = true;
   try {
       // Restore canonical state snapshot from event.state or URL
       this.fromSearchParams(window.location.search);
   } finally {
       this.isNavigatingHistory = false;
   }
   ```
3. During this transition, `syncUrl()` is bypassed, preventing duplicate history entries or infinite push loops.
4. UI controls (input value, category tabs, filter inputs, sort dropdown) synchronize immediately with the restored state.
5. `executeSearch()` is called to fetch the corresponding result set.

### 3.2 Autocomplete & Keystroke Isolation
- Autocomplete keystrokes and suggestion dropdown toggling **never** call `history.pushState()`.
- Browser history contains only deliberate, committed search actions.

