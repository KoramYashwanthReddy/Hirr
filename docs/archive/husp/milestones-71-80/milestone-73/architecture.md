# HUSP Module 73 — Architectural Design & Integration Blueprint

## 1. Executive Summary

Module 73 delivers two enterprise capabilities to the Hirr Unified Search Platform (HUSP):
1. **Advanced Search Execution History**: An immutable, structured ledger of searches actually executed by authenticated users, preserving exact criteria, filters, timing, result counts, and status, with user-level isolation and a 90-day retention policy.
2. **Search Template Management**: A reusable blueprint system allowing talent acquisition teams and recruiters to codify standardized search configurations, manage tags/categories, version definitions, duplicate profiles, and seamlessly bridge to Module 72 Saved Searches for automated alerts.

---

## 2. Component Architecture

```
+----------------------------------------------------------------------------------------------------+
|                                    Frontend Search UI (Vanilla JS)                                 |
|  - Quick Filter Pills: Connections, Location, Company, Industry                                     |
|  - Search History Modal: Keywords search, domain filter, status filter, days range, re-run, clear  |
|  - Search Templates Modal: Category taxonomy, tags filter, duplicate, edit, execute, alert bridge   |
+-------------------------------------------------+--------------------------------------------------+
                                                  | REST API
                                                  v
+-------------------------------------------------+--------------------------------------------------+
|                                    Spring Boot Monolith Backend                                    |
|                                                                                                    |
|  +--------------------------------+                  +-------------------------------------------+  |
|  |     SearchHistoryController    |                  |          SearchTemplateController         |  |
|  |     (/api/v1/search/history)   |                  |          (/api/v1/search/templates)       |  |
|  +----------------+---------------+                  +---------------------+---------------------+  |
|                   |                                                        |                        |
|                   v                                                        v                        |
|  +----------------+---------------+                  +---------------------+---------------------+  |
|  |      SearchHistoryService      |                  |         SearchTemplateService             |  |
|  |  - recordExecution(...)        |                  |  - createTemplate(...)                    |  |
|  |  - getUserHistory(...)         |                  |  - updateTemplate(...) [version++]        |  |
|  |  - reExecuteHistory(...)       |                  |  - duplicateTemplate(...) [Copy]          |  |
|  |  - deleteHistoryItem(...)      |                  |  - executeTemplate(...) [stats++]         |  |
|  |  - clearUserHistory(...)       |                  |  - createSavedSearchFromTemplate(...)     |  |
|  |  - pruneOldHistory(...)        |                  +---------------------+---------------------+  |
|  +----------------+---------------+                                        |                        |
|                   |                                                        v                        |
|                   |                                  +---------------------+---------------------+  |
|                   |                                  |   Module 72: SavedSearchService Bridge    |  |
|                   |                                  |   - Alerts, Cron Schedulers, Ledgers      |  |
|                   |                                  +-------------------------------------------+  |
|                   v                                                        |                        |
|  +----------------+---------------+                                        |                        |
|  | CandidateSearchService         |<---------------------------------------+                        |
|  | - Executes search with current |                                                                 |
|  |   caller context & preferences |                                                                 |
|  +----------------+---------------+                                                                 |
|                   |                                                                                 |
+-------------------|---------------------------------------------------------------------------------+
                    v
+-------------------+---------------------------------------------------------------------------------+
|                                    PostgreSQL Database                                              |
|  - search_execution_histories (user_id, company_id, query, criteria_json, duration_ms, status)      |
|  - search_templates (user_id, company_id, name, category, default_domain, criteria_json, version)   |
+-----------------------------------------------------------------------------------------------------+
```

---

## 3. Strict Boundary with Module 72 (Saved Searches)

To prevent code duplication, storage divergence, or dual alert scheduling:
- **Search Templates** serve exclusively as search configurations/blueprints.
- **Saved Searches (Module 72)** manage cron scheduling, alert delivery ledgers, and deduplication records.
- When a user chooses "Create Alert" from a Template, `SearchTemplateService.createSavedSearchFromTemplate` delegates directly to `SavedSearchService.createSavedSearch`, creating an official Module 72 saved search with zero redundant infrastructure.

---

## 4. Re-Execution Security & Context Guarantee

Historical searches and templates must **never** bypass security, reuse expired credentials, or run as a previous identity. Re-execution guarantees:
1. Retrieval is performed using the current caller's `UserPrincipal`.
2. Multi-tenant company boundaries (`company_id`) are verified in real time.
3. Module 71 personalized search preferences are applied dynamically at execution time.

