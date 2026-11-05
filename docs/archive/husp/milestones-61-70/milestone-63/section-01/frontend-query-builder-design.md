# HirrApp Unified Search Platform (HUSP) — Module 63
## Frontend Query Builder User Experience and Interface Design

### 1. Architectural Philosophy
The frontend implementation of Module 63 adheres strictly to HirrApp's architectural principles:
- **Zero Heavy External Frameworks**: 100% vanilla ECMAScript 2022, HTML5 semantic elements, and modern CSS3.
- **Enterprise LinkedIn Aesthetic**: Clean typography (Inter font family), 1px solid slate borders (`#E2E8F0`), subtle drop-shadows, and LinkedIn blue `#0A66C2` interactive highlights.
- **WAI-ARIA Accessibility**: WCAG 2.1 AA compliant with proper modal dialog roles (`role="dialog"`), modal focus trapping, polite screen-reader status regions (`aria-live="polite"`), and clear keyboard accessibility.
- **Responsive Layout**: Fluid modal layout with scrolling condition bodies designed for desktop and mobile displays.

### 2. Interface Components

#### 2.1. Action Trigger Buttons
Located in the global search action bar (`search.html`):
- `+ Query Builder` button (`#srch-btn-open-builder`): Launches the visual composition workspace.
- `Saved Searches` button (`#srch-btn-open-saved`): Opens the saved queries management drawer.

#### 2.2. Query Builder Modal (`#srch-query-builder-modal`)
```
+----------------------------------------------------------------------------------------------------+
| [Icon] Advanced Search Query Builder        Domain: [ Jobs v ]                                  [X] |
+----------------------------------------------------------------------------------------------------+
| Match conditions using:  [ AND (All) ] [ OR (Any) ]         [ ] Exclude matching results (NOT)     |
+----------------------------------------------------------------------------------------------------+
| Conditions:                                                                                        |
|  [ Field: Skills v ]      [ Operator: contains v ]     [ Value: Java        ]             [Trash]  |
|  [ Field: Experience v ]  [ Operator: >= v       ]     [ Value: 3           ]             [Trash]  |
|                                                                                                    |
|  + Add Condition    + Add Nested Group                                           Reset Conditions  |
+----------------------------------------------------------------------------------------------------+
| Query Expression Preview                                                               [ Ready ]   |
| (Skills contains "Java" AND Experience >= 3)                                                       |
| Compiled Boolean: (skills:"Java" AND experience:>=3)                                               |
+----------------------------------------------------------------------------------------------------+
| [ Validate Expression ]   [ Save as Reusable Query ]                       [ Execute Search ]      |
+----------------------------------------------------------------------------------------------------+
```

#### 2.3. Save Query Dialog (`#srch-save-dialog-modal`)
Modal containing input fields for:
- Query Name (`#sq-name-input`) — required.
- Description (`#sq-desc-input`) — optional context.
- Visibility (`#sq-vis-select`) — `PRIVATE` or `SHARED_ORGANIZATION`.
- Labels / Tags (`#sq-labels-input`) — comma-separated tags for categorization.

#### 2.4. Saved Searches Drawer (`#srch-saved-queries-modal`)
Renders all accessible queries as cards showing:
- Query Title, Domain badge, and Visibility status badge.
- Human-readable expression summary.
- Usage telemetry (`Executed X times · Last used Y`).
- Action buttons: `Execute Search`, `Duplicate`, `Delete`.

### 3. State Management & Live Synchronization (`search.js`)
- `qbState` holds the active builder model:
  ```javascript
  const qbState = {
      domain: 'JOB',
      combinator: 'AND',
      negated: false,
      conditions: [],
      fields: []
  };
  ```
- Whenever a user modifies a field, operator, or value, `updatePreview()` sends a debounced request to `/api/v1/search/query-builder/preview`, immediately refreshing the human-readable text and Boolean preview pill.
- When `Execute Search` is clicked, the builder compiles the current state, closes the modal, sets the hero search input, and calls `executeSearch()` to display ranked results.

