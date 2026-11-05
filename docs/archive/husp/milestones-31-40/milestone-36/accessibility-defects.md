# Hirr Unified Search Platform (HUSP) — Module 36: Accessibility Defects & Remediation Log

## 1. Summary of Identified Defects

| Defect ID | Severity | Category | Description | Remediation Status |
| :--- | :--- | :--- | :--- | :--- |
| **DEF-01** | **High** | WAI-ARIA Combobox | Autocomplete dropdown lacked dynamic `id` on options and `aria-activedescendant` on the combobox input. | **RESOLVED** |
| **DEF-02** | **High** | Screen Reader | Search state transitions (loading, counts, empty, errors) were not announced politely to assistive technologies. | **RESOLVED** |
| **DEF-03** | **Medium** | Focus Management | Global focus rings were inconsistent; native outline was suppressed on some buttons without replacement. | **RESOLVED** |
| **DEF-04** | **Medium** | Mobile Touch Targets | Sub-44px touch targets on pagination (`36px`), clear button (`24px`), and history delete buttons. | **RESOLVED** |
| **DEF-05** | **High** | Mobile Usability | On screens $\le 768\text{px}$, filter sidebar had `display: none` without any toggle trigger button. | **RESOLVED** |
| **DEF-06** | **Low** | Keyboard A11y | Radio group work mode pills lacked arrow key navigation per WAI-ARIA Radio Group pattern. | **RESOLVED** |
| **DEF-07** | **Low** | Screen Reader | Certain decorative SVG icons in empty/error cards lacked explicit `aria-hidden="true"`. | **RESOLVED** |
| **DEF-08** | **Medium** | Responsive / Zoom | Fixed paddings on 320px screens risked horizontal overflow; toolbars lacked wrap protection under 200% zoom. | **RESOLVED** |
| **DEF-09** | **Low** | Vestibular / Motion | Reduced motion CSS media query only covered 3 classes, omitting skeletons and interactive transitions. | **RESOLVED** |

---

## 2. Remediation Details

### DEF-01: WAI-ARIA Combobox 1.2 Compliance
- **Cause**: In `search.js`, arrow key navigation only added a CSS class `.active` without binding option IDs or updating ARIA attributes.
- **Fix**:
  - Assigned each option element an `id="srch-opt-${idx}"`, `role="option"`, and `aria-selected="false"`.
  - In `updateActiveSuggestion()`, set `aria-selected="true"` on the selected option and updated `aria-activedescendant` on `#srch-query-input`.
  - In `hideAutocompleteDropdown()`, removed `aria-activedescendant` and reset `aria-expanded` to `"false"`.

### DEF-02: Screen Reader Live Announcements
- **Cause**: Results container was dynamically overwritten without an atomic polite live region, resulting in silent or unreadable changes.
- **Fix**:
  - Added `<div id="srch-live-status" class="srch-sr-only" role="status" aria-live="polite" aria-atomic="true"></div>`.
  - Implemented `announceStatus(message)` invoked on loading, search completion, empty state, and error recovery.

### DEF-03: High-Contrast Visible Focus Rings
- **Cause**: Some interactive components lacked `:focus-visible` styling or relied on light grey focus rings.
- **Fix**:
  - Added global `:focus-visible` rule with `outline: 2px solid #0A66C2 !important; outline-offset: 2px !important;`.
  - Added dedicated high-contrast `#004182` focus rules for buttons, tabs, chips, and links.

### DEF-04: Touch Target Sizing ($\ge 44 \times 44\text{px}$)
- **Cause**: Controls such as `.srch-page-btn` had `min-width: 36px; height: 36px`.
- **Fix**:
  - Updated `.srch-page-btn` to `min-width: 44px; min-height: 44px;`.
  - Updated `.srch-clear-btn` to `min-width: 44px; min-height: 44px;`.
  - Updated `.srch-submit-btn` to `min-height: 44px;`.
  - Updated `.srch-mobile-filter-btn` and `.srch-mobile-close-btn` to `min-height: 44px;`.

### DEF-05: Mobile Filter Drawer
- **Cause**: On viewports $\le 768\text{px}$, filters were inaccessible due to missing toggle button.
- **Fix**:
  - Added `<button id="srch-btn-toggle-filters" aria-expanded="false" aria-controls="srch-col-left">` in header.
  - Added `#srch-btn-close-filters` inside sidebar header.
  - Added toggle handlers with `Escape` key close support in `search.js`.

### DEF-06: WAI-ARIA Radio Group Arrow Navigation
- **Cause**: Work mode pills were radio buttons in markup but lacked keyboard arrow traversal.
- **Fix**: Added `ArrowRight`/`ArrowDown` (next) and `ArrowLeft`/`ArrowUp` (previous) keydown handlers in `search.js`.

### DEF-07: Decorative Icon Marking
- **Cause**: Empty/error card SVGs had no `aria-hidden="true"`, causing screen readers to read raw SVG tags.
- **Fix**: Added `aria-hidden="true"` to all inline SVGs in `search.html` and dynamic templates in `search.js`.

### DEF-08: 320px Fluid Layout & 200% Zoom
- **Cause**: Rigid inline-flex and container widths caused potential horizontal scrolling under 320px viewports.
- **Fix**: Added `@media (max-width: 320px)` and `@media (max-width: 480px)` styles; ensured `flex-wrap: wrap` on all headers.

### DEF-09: Universal Motion Sensitivity
- **Cause**: Shimmer skeleton animations continued running under `prefers-reduced-motion: reduce`.
- **Fix**: Expanded `@media (prefers-reduced-motion: reduce)` to disable all animations, transitions, and skeleton pulse effects.

