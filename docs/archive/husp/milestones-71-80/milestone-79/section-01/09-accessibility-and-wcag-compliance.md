# HUSP Module 79 — Document 09
## Accessibility and WCAG 2.1 AA Compliance

### 1. Compliance Architecture

The search interface satisfies WCAG 2.1 AA requirements across four core principles:
1. **Perceivable**: Text alternatives, high-contrast color ratios, dynamic ARIA status updates.
2. **Operable**: Full keyboard accessibility, visible focus states, no keyboard traps.
3. **Understandable**: Predictable mode transitions, clear error messages, input instructions.
4. **Robust**: Semantic HTML5 markup, standard WAI-ARIA roles compatible with screen readers.

---

### 2. ARIA Roles and Attributes Map

| Component / Element | ARIA Role | Attributes | Accessibility Purpose |
|---|---|---|---|
| Search Mode Selector | `tablist` | `aria-label="Search Mode Selection"` | Groups search mode options. |
| Search Mode Tab | `tab` | `role="tab"`, `aria-selected="true/false"` | Announces selected search mode. |
| Search Input Bar | `combobox` | `aria-autocomplete="list"`, `aria-expanded="true/false"`, `aria-controls="srch-autocomplete-dropdown"` | Informs assistive tech of autocomplete capabilities. |
| Suggestion Dropdown | `listbox` | `role="listbox"`, `aria-label="Search suggestions"` | Suggestion container. |
| Suggestion Option | `option` | `role="option"`, `aria-selected="true/false"` | Selectable suggestion item. |
| Active Filter Summary | `group` | `aria-label="Active Search Criteria and Filters"` | Summarizes applied filters. |
| Active Filter Chip | `group` | `aria-label="[Category] filter: [Value]"` | Identifies individual removable filter. |
| Filter Drawer Toggle | `button` | `aria-expanded="true/false"`, `aria-controls="srch-col-left"` | Announces drawer state. |
| Screen Reader Status | `status` | `role="status"`, `aria-live="polite"`, `aria-atomic="true"` | Non-intrusive live announcements. |

---

### 3. Keyboard Navigation Specification

- **Search Input**:
  - `Enter`: Submits committed query.
  - `ArrowDown` / `ArrowUp`: Traverses suggestions list.
  - `Escape`: Closes autocomplete dropdown.
  - `Cmd+K` / `Ctrl+K`: Global shortcut to focus and select search input from anywhere on the page.
- **Filter Checkboxes and Mode Pills**:
  - `Tab`: Focuses next filter control.
  - `Space` / `Enter`: Toggles checkbox state or activates filter pill.
  - `ArrowLeft` / `ArrowRight`: Traverses segmented work mode pills.
- **Active Filter Chips**:
  - `Tab`: Traverses chip dismiss buttons.
  - `Enter` / `Space`: Dismisses individual filter and refocuses next element.
- **Drawers and Modals**:
  - `Escape`: Immediately dismisses drawer/modal and restores focus to opening trigger button.

