# Module 65 — Frontend Filter Experience

## 1. UI Design & Interaction Model
In compliance with the HirrApp LinkedIn-style UI guidelines, the Dynamic Filter experience consists of:
1. **Pill Trigger**: `Dynamic Filters` pill dropdown button in the search toolbar header (`#srch-btn-open-dynamic-filters`).
2. **Modal Dialog**: Accessible modal card (`#srch-dynamic-filters-modal`) featuring:
   - Group logic selector (Match ALL / Match ANY).
   - Rule composer (field, operator, primary value, secondary value, NOT toggle, Add Rule button).
   - Dynamic rules list with single-click rule deletion.
   - Live dual preview box showing plain English interpretation and compiled Boolean syntax.
3. **Active Filter Bar**:
   - Appears above search results in `#srch-active-filters-bar`.
   - Renders individual dismissible tags (`#srch-active-filters-chips`).
   - "Clear All" action restores unfiltered results.

## 2. Accessibility & Keyboard Navigation
- All inputs, selects, and buttons have explicit `aria-label` or `<label>` bindings.
- Modals declare `role="dialog"`, `aria-modal="true"`, and trap focus during user interaction.
- Color contrast meets WCAG 2.1 AA standards.

