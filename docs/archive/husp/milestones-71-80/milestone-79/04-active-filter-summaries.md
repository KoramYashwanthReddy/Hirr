# HUSP Module 79 — Document 04
## Active Filter Summaries and Criteria Management

### 1. Unified Active Filter Summary Bar

Recruiters operating advanced search platforms frequently apply multiple criteria (keywords, locations, minimum years of experience, current companies, and specific technology skills). Without a unified summary bar, recruiters must constantly scroll through long sidebar panels to verify which constraints are currently constraining the result set.

Module 79 provides a dedicated **Active Criteria Summary Bar** (`#srch-active-filters-bar`) located prominently above the search results feed in the center column:
- Displays an aggregate count of active conditions: `Active Filters (N)`.
- Renders individual dismissible badges with category prefixes (`Location: Bengaluru`, `Skills: Java`, `Company: Google`).
- Provides an accessible dismiss button `(x)` on each badge with explicit ARIA labels.
- Includes a global **Reset All** action button (`#srch-btn-clear-all-filters`) to restore a broad search view in a single click.

---

### 2. Chip Representation Model

`SearchStateManager.getActiveFilterChips()` produces a normalized array of chip descriptors:
```json
[
  {
    "id": "chip-query",
    "category": "keyword",
    "group": "Keywords",
    "label": "Keywords",
    "value": "Backend Architect"
  },
  {
    "id": "chip-location",
    "category": "location",
    "group": "Location",
    "label": "Location",
    "value": "Bengaluru, India"
  },
  {
    "id": "chip-skills-0",
    "category": "skill",
    "group": "Skills",
    "label": "Skills",
    "value": "Spring Boot"
  }
]
```

---

### 3. Lifecycle & User Interaction Flow

1. **User Interaction**: Recruiter clicks `✕` on a `Location: Bengaluru` chip.
2. **State Transition**: `searchState.removeFilter('location', 'Bengaluru', true)` is invoked.
3. **Control Synchronization**:
   - `#flt-loc-input` is cleared.
   - Any matching location checkboxes are unchecked.
   - The chip is removed from `#srch-active-filters-chips`.
   - The aggregate count is decremented. If 0 chips remain, `#srch-active-filters-bar` automatically hides.
4. **URL Synchronization**: `location` parameter is removed from `window.location.search` via `history.pushState()`.
5. **Execution**: `executeSearch()` dispatches an updated search request.
6. **Screen Reader Announcement**: `announceStatus("Filter location removed.")` triggers an assistive technology announcement.

