# Hirr Unified Search Platform (HUSP) — Module 36: Accessibility Audit

## 1. Compliance Baseline
This accessibility audit evaluates the search frontend against the **W3C Web Content Accessibility Guidelines (WCAG) 2.1 Level AA** standards and the **WAI-ARIA 1.2 Authoring Practices Guide (APG)**.

---

## 2. Audit Dimension Analysis

### 2.1 Landmark Regions & Semantic Structure (WCAG 1.3.1, 1.3.6)
- **Search Landmark**: `<header class="srch-hero-card" role="search" aria-label="Search controls">` correctly designates the search query input and primary controls.
- **Main Region**: `<main class="srch-col-center" aria-live="polite">` houses search results, dynamic banners, and pagination.
- **Complementary Asides**:
  - `<aside class="srch-col-left" id="srch-col-left" aria-label="Search filters">` provides distinct identification for filter controls.
  - `<aside class="srch-col-right" aria-label="Search suggestions and trends">` provides distinct identification for trending widgets.
- **Headings Flow**:
  - `<h1>`: Unique primary page title displaying the search query and total count (`#srch-summary-text`).
  - `<h2>`: Subordinate state headings for error (`.srch-error-title`) and empty state (`#srch-empty-title`).
  - `<h3>`: Section headers for sidebar widgets (`.srch-card-title`).

### 2.2 WAI-ARIA Combobox 1.2 Pattern (WCAG 4.1.2)
- **Input Combobox**:
  - `role="combobox"`
  - `aria-autocomplete="list"`
  - `aria-expanded="false"` (updates dynamically to `"true"` when suggestions open)
  - `aria-controls="srch-autocomplete-dropdown"`
  - `aria-activedescendant="srch-opt-{idx}"` dynamically bound to the highlighted option during keyboard traversal.
- **Listbox Container**:
  - `id="srch-autocomplete-dropdown"`
  - `role="listbox"`
  - `aria-label="Search suggestions"`
- **Options**:
  - Each suggestion element receives `role="option"`, unique `id="srch-opt-{idx}"`, and `aria-selected="true"|"false"`.

### 2.3 Live Announcements & Assistive Technology Feedback (WCAG 4.1.3)
- Dedicated announcement region: `<div id="srch-live-status" class="srch-sr-only" role="status" aria-live="polite" aria-atomic="true"></div>`.
- Life-cycle events announced dynamically:
  - Query dispatch: `"Searching for \"{query}\"..."`
  - Results arrival: `"Search completed. Showing {count} results for \"{query}\"."`
  - Zero results: `"No results found for \"{query}\"."`
  - Transient failure: `"Search is temporarily unavailable. Please try again."`
  - Filter drawer status: `"Filters opened."` / `"Filters closed."`

### 2.4 Keyboard Operability & Focus Management (WCAG 2.1.1, 2.1.2, 2.4.7)
- **Global Shortcut**: `⌘K` or `Ctrl+K` immediately transfers focus to `#srch-query-input`.
- **Autocomplete Traversal**:
  - `ArrowDown` / `ArrowUp`: Cycles active selection through options with wrapping and sets `aria-activedescendant`.
  - `Escape`: Closes autocomplete dropdown immediately and retains focus in `#srch-query-input`.
  - `Enter`: Selects the highlighted suggestion or executes a new search if none is selected.
- **Radio Group Navigation**:
  - Work mode pills (`.srch-mode-pills`) adhere to the WAI-ARIA Radio Group pattern, permitting `ArrowLeft`/`ArrowUp` and `ArrowRight`/`ArrowDown` navigation between radio options.
- **Visible Focus Rings**:
  - Every interactive element features an explicit `:focus-visible` outline: `2px solid #0A66C2` with `outline-offset: 2px` (and `#004182` for high contrast against white controls).

### 2.5 Non-Text Content & Decorative Icon Marking (WCAG 1.1.1)
- All inline SVG icons are marked with `aria-hidden="true"`, ensuring screen readers ignore purely decorative graphics and read only explicit labels.

