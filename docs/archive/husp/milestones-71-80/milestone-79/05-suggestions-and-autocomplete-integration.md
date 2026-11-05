# HUSP Module 79 — Document 05
## Suggestions and Autocomplete Subsystem Integration

### 1. Integration with Module 76

Module 76 introduced intelligent search suggestions, spelling corrections, Boolean syntax assistance, and NLP query decomposition. Module 79 integrates these capabilities into a high-performance, accessible combobox dropdown:
- **Debounced Input Execution**: Keystroke input is debounced at 300ms to balance real-time responsiveness with backend request load.
- **In-Flight Cancellation**: Each new autocomplete request aborts any previous pending request via `AbortController`.
- **Zero-State Context**: When the user clicks or focuses an empty input bar, the dropdown surfaces recent searches and trending keywords.
- **Categorized Suggestion Types**: Suggestions are visually partitioned into Skills, Job Titles, Locations, Spelling Corrections, and Structured NLP Previews.

---

### 2. Combobox Keyboard Interaction Pattern

Following WAI-ARIA Combobox design patterns (`role="combobox"`, `role="listbox"`, `role="option"`):
- `ArrowDown`: Navigates to the next suggestion, updating `aria-activedescendant` and applying visual highlight class `.active`.
- `ArrowUp`: Navigates to the previous suggestion, wrapping around to the end of the list.
- `Enter`: Commits the currently active suggestion without submitting a malformed query.
- `Escape`: Closes the dropdown, resets the active index, and retains input focus.
- `Tab`: Closes the dropdown and advances focus to the Clear/Search buttons.

---

### 3. Stale Response Protection

Network latency variance can cause an older autocomplete request to complete after a newer request. `triggerAutocomplete` verifies that `signal.aborted` is false before touching DOM elements:
```javascript
if (autocompleteAbortController) {
    autocompleteAbortController.abort();
}
autocompleteAbortController = new AbortController();
const signal = autocompleteAbortController.signal;

const res = await searchApi.getAutocomplete(query, domain, 10, signal);
if (signal.aborted) return;
renderSuggestions(res.data);
```
This guarantees that slow or delayed network packets never overwrite newer typing suggestions.

