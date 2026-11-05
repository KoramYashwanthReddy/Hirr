# HUSP Module 75: Workspace Overview and Metrics

## Consolidated Metrics & Quick Access Engine

### 1. Overview Objective

The Workspace Overview serves as the primary dashboard for authenticated searchers. Rather than visiting disparate sections to inspect saved searches, check alert schedules, review templates, or download generated reports, the Overview consolidates all vital statistics and quick actions into a unified cockpit.

---

### 2. Metric Counters

| Metric | Source Repository | Description |
| :--- | :--- | :--- |
| `totalSavedSearches` | `SavedSearchRepository` | Total active saved search queries owned by user |
| `activeAlerts` | `SavedSearchRepository` | Saved searches with `alertEnabled = true` |
| `totalTemplates` | `SearchTemplateRepository` | Reusable search templates configured by user |
| `totalReports` | `SearchReportRepository` | Active generated report exports available for download |
| `totalCollections` | `SearchWorkspaceCollectionRepository` | Total user-defined folder collections |
| `totalPinned` | `SearchWorkspaceResourcePreferenceRepository` | Resources pinned for immediate 1-click access |
| `totalFavorites` | `SearchWorkspaceResourcePreferenceRepository` | Resources starred as personal favorites |

---

### 3. Pinned & Favorite Quick Access Sections

- **Pinned Items**: High-priority searches, templates, or reports designated by the user to appear prominently at the top of the workspace.
- **Favorite Searches**: Starred items intended for frequent reuse.
- **Recent Collections**: The latest updated collections, allowing users to dive straight into curated project pipelines.
- **Immediate Execution Bridge**: Clicking on any pinned or favorite card triggers execution through the authoritative service (`SavedSearchService`, `SearchTemplateService`, or report download) and updates access telemetry.

