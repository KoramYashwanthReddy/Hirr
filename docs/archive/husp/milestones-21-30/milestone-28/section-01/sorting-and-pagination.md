# HUSP Module 28 — Sorting and Pagination Report

## 1. Sorting Registry Integration

Module 28 integrates directly with `SearchSortRegistry` (established in Module 22).

### Supported Sort Options for Company Search

| Sort Key | Direction | Field | Behavior |
|---|---|---|---|
| `relevance` / `_score` | DESC | `_score` + composite | Default: Relevance-ranked composite score with `id ASC` tie-breaker |
| `title_asc` | ASC | `title.raw` | Alphabetical company name ascending |
| `title_desc` | DESC | `title.raw` | Alphabetical company name descending |
| `active_jobs_desc` | DESC | `attributes.activeJobsCount` | Companies with most active jobs first |

### Supported Sort Options for Document Search

| Sort Key | Direction | Field | Behavior |
|---|---|---|---|
| `relevance` / `_score` | DESC | `_score` + composite | Default: Relevance-ranked composite score with `id ASC` tie-breaker |
| `title_asc` | ASC | `title.raw` | Document title ascending |
| `title_desc` | DESC | `title.raw` | Document title descending |
| `date_desc` | DESC | `sourceUpdatedAt` | Most recently updated documents first |
| `date_asc` | ASC | `sourceUpdatedAt` | Oldest documents first |
| `file_size_desc` | DESC | `attributes.fileSize` | Largest documents first |
| `file_size_asc` | ASC | `attributes.fileSize` | Smallest documents first |

---

## 2. Explicit Sort Preservation Protocol

When a user selects an explicit sort other than `relevance`:
1. `SearchRelevanceRankingEngine` detects `!sortOption.isRelevanceSort()`.
2. Relevance score modification is bypassed.
3. The original retrieval order or explicit comparator ordering is strictly maintained.
4. `RankingExecutionDiagnosticsDto.isExplicitSortPreserved()` is set to `true`.

---

## 3. Deterministic Pagination & Tie-Breaking

To prevent pagination drift across pages:
* Equal relevance scores are tie-broken deterministically using `id ASC` (`SearchDocumentId.compareTo()`).
* Zero-based `page` and bounded `size` (1–100) are enforced by `ValidatedSearchCriteria`.

