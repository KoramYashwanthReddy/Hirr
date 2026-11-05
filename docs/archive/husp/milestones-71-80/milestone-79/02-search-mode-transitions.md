# HUSP Module 79 — Document 02
## Search Mode Transitions and Query Preservation

### 1. Conceptual Framework

HirrApp supports four distinct search paradigms across HUSP:
1. **Standard Search**: Keyword-based search augmented with structured sidebar/facet filters (`/api/v1/search`).
2. **Boolean AST Search (Module 61)**: Formally parsed Boolean syntax with explicit logical operators (`AND`, `OR`, `NOT`), field tokens (`skills:"Java"`, `location:"Bengaluru"`), phrase quotes, and nested parentheses (`/api/v1/search/boolean`).
3. **Structured Query Builder (Module 63)**: Visual block-based condition tree supporting domain selection, field operators (`EQUALS`, `CONTAINS`, `BETWEEN`, `GREATER_THAN`), combinators (`AND`, `OR`), negation, and condition nesting (`/api/v1/search/query-builder`).
4. **Natural Language Search (Module 62 & 76)**: Conversational search queries parsed into structured candidate attributes with parameter extraction previews (`/api/v1/search/suggestions/nlp-assistance`).

Prior to Module 79, users had to choose a mode up front, and switching modes required re-entering criteria from scratch. Module 79 establishes a bidirectional translation protocol that preserves search criteria across mode transitions without silent data loss.

---

### 2. Transition State Matrix

| From Mode | To Mode | Translation Behavior | Information Preservation | Non-Destructive Warning |
|---|---|---|---|---|
| **Standard** | **Boolean (AST)** | Wraps raw keywords in quotes if multi-word; maps active filters (`location`, `company`, `skills`) to field tokens concatenated with `AND`. | 100% Full Fidelity | None required. |
| **Standard** | **Query Builder** | Populates QB domain from active domain; adds conditions for keywords and active filters (`location`, `company`, `skills`). | 100% Full Fidelity | None required. |
| **Standard** | **Natural Language** | Preserves keywords; appends filter terms into conversational query (e.g. "Looking for roles in Bengaluru"). | 100% Full Fidelity | None required. |
| **Boolean** | **Standard** | Extracts simple field tokens into sidebar filters; strips boolean operators for search input; detects nested clauses or `NOT`. | Partial / Simplified | Warning banner shown: "Complex nested or negative Boolean clauses were simplified for Standard Search mode." Original query retained. |
| **Boolean** | **Query Builder** | Parses top-level `AND`/`OR` clauses into condition blocks where syntax maps to canonical schema. | High Fidelity | If nested groups exceed QB nesting depth, user receives non-destructive notice. |
| **Query Builder** | **Boolean** | Serializes condition tree into Boolean AST string (`field:"value" AND ...`). | 100% Full Fidelity | None required. |
| **Query Builder** | **Standard** | Maps simple root conditions to sidebar filters and main query. | High Fidelity | Warns if complex nested sub-trees cannot be represented in linear standard mode. |
| **Natural Language** | **Standard / Boolean / QB** | Extracts parsed title, skills, location, and experience ranges directly into respective mode inputs. | 100% Full Fidelity | None required. |

---

### 3. Transition Implementation Details

Within `SearchStateManager` (`frontend/app/user/search/search-state.js`):
```javascript
setSearchMode(mode, { preserveCriteria = true, pushHistory = true } = {}) {
    const targetMode = this.normalizeMode(mode);
    const prevMode = this.state.searchMode;
    if (targetMode === prevMode) return this.getState();

    this.state.modeConversionWarning = null;

    if (preserveCriteria) {
        this._preserveCriteriaAcrossModes(prevMode, targetMode);
    }

    this.state.searchMode = targetMode;
    this.state.page = 0;

    if (pushHistory) {
        this.syncUrl(true);
    }
    this.notify('SEARCH_MODE_CHANGED');
    return this.getState();
}
```

The UI controller listens for `'SEARCH_MODE_CHANGED'`, updates the active tab in `.srch-mode-tabs-container`, updates the toolbar mode badge `#srch-toolbar-mode-badge`, displays `#srch-mode-warning-banner` if `modeConversionWarning` is present, and dispatches a fresh search execution.

