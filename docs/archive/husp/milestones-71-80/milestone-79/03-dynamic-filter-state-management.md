# HUSP Module 79 — Document 03
## Dynamic Filter State Management and Metadata Integration

### 1. Architectural Strategy

In HUSP Module 65 (Advanced Dynamic Filters), metadata-driven filter definitions were introduced via `/api/v1/search/filters/definitions`. Module 79 establishes a cohesive client-side state manager that:
1. Avoids hardcoding domain-specific fields in the DOM.
2. Synchronizes sidebar filter inputs, dynamic facet filters, and active filter chips with `SearchStateManager`.
3. Ensures immediate validation and conflict prevention.
4. Preserves active filters during domain, pagination, and sorting updates.

---

### 2. Supported Canonical Filter Categories

Dynamic filters are organized into canonical categories supported by backend schema models:
- **Location**: Free-text city/country input, verified quick-filter checkboxes (`Bengaluru`, `Hyderabad`, `Remote`), geo-distance filters where enabled.
- **Current Company**: Canonical company autocomplete, checkbox quick picks (`Google`, `Microsoft`, `BHU Cloud Labs`).
- **Experience Level / Range**: Structured tiers (`entry`, `mid`, `senior`, `lead`) and numeric ranges (`minYears`, `maxYears`).
- **Work Mode**: Segmented selection (`onsite`, `hybrid`, `remote`).
- **Skills & Competencies**: Multi-value facet arrays (`Spring Boot`, `PostgreSQL`, `Kafka`), synonym-aware matching.
- **Employment Type & Department**: Canonical taxonomy filters loaded dynamically per domain (`JOB`, `CANDIDATE`, `COMPANY`).

---

### 3. Filter Immutability & State Synchronization

Filters are managed via the canonical state methods:
- `applyFilters(newFilters, pushHistory)`: Deep merges structured filter inputs and resets pagination index to 0.
- `removeFilter(category, value, pushHistory)`: Selectively removes an individual filter property or removes a specific element from a multi-value facet array (e.g. removing one skill without clearing other skills).
- `clearFilterGroup(groupKey, pushHistory)`: Wipes an entire category group while retaining all other filter parameters.
- `resetFilters(pushHistory)`: Reverts all filters to blank/empty defaults.

All filter state mutations trigger `'FILTERS_CHANGED'`, which synchronously updates:
- Checkbox checked attributes in `#srch-col-left`.
- Filter input values (`#flt-loc-input`, `#flt-comp-input`, `#flt-exp-select`).
- Active filter count badges on the sidebar and mobile drawer.
- The Unified Active Filters Summary Bar (`#srch-active-filters-bar`).
- Browser URL query parameters via `syncUrl(push)`.

