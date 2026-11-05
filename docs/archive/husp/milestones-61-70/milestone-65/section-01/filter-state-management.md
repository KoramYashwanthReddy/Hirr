# Module 65 — Filter State Management

## 1. Client State Structure
In `frontend/app/user/search/search.js`, dynamic filter state is held reactively:
```javascript
let dynamicFilterState = {
    combinator: 'AND',
    rules: [
        // { id, field, operator, values, secondaryValue, negated }
    ]
};
```

## 2. Synchronization Lifecycle
1. **Modal Composition**: Users add or edit rules in the modal dialog; the client invokes `/api/v1/search/filters/preview` to refresh human-readable and Boolean previews live.
2. **Search Execution**: Upon clicking "Apply Filters", the client calls `/api/v1/search/filters/execute` and renders active chips into the center column header.
3. **Chip Dismissal**: Clicking the `✕` on any filter chip prunes that individual rule from `dynamicFilterState.rules` and triggers an automatic re-execution without losing other criteria or the base search keywords.
4. **Clear All**: Clicking "Clear All" clears all dynamic filter rules and restores standard search execution.

