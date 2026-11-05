# Hirr Unified Search Platform (HUSP) — Module 36: Gaps and Limitations

## 1. Scope Boundary Adherence
In strict accordance with enterprise governance, Module 36 addresses only the accessibility, responsive design, and interaction quality of the search frontend established in Modules 32–35.

Future phases and downstream modules remain deliberately untouched:
- **Module 37** (Central Search Authorization and Permission Enforcement) has **NOT** been started.
- **Modules 38 through 60** remain strictly in their scheduled roadmap phases.

---

## 2. Identified Technical Nuances and Future Considerations

### 2.1 Multi-Select Facet Tree Traversal
- **Current Capability**: Facet pills and checkbox lists in the left sidebar support single-level keyboard navigation (tabbing and standard selection).
- **Future Enhancement**: In Phase 7 (Advanced Filtering and Faceted Navigation), hierarchical taxonomy trees (e.g., nested sub-departments or multi-tier industry classifications) will benefit from WAI-ARIA Treeview (`role="tree"`, `role="treeitem"`) with left/right expandable nodes.

### 2.2 Screen Reader Multilingual Translation Announcements
- **Current Capability**: Live announcements are localized to English (`"Search completed. Showing X results..."`).
- **Future Enhancement**: When HirrApp's internationalization (i18n) framework is expanded across the platform, announcement strings should integrate with dynamic message bundles to support multi-language screen readers natively.

### 2.3 Coarse Pointer Virtual Keyboard Layout Shifts
- **Current Capability**: Mobile viewports adapt fluidly via CSS breakpoints.
- **Future Enhancement**: On mobile devices with virtual soft keyboards (iOS Safari / Android Chrome), testing under experimental `interactive-widget=resizes-content` viewport configurations can further optimize virtual keyboard height adjustments.

