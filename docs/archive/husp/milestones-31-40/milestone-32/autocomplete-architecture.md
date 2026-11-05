# HUSP Module 32 — Autocomplete and Typeahead Engine Architecture

## 1. Overview and Purpose
The Search Autocomplete and Typeahead Engine (`SearchAutocompleteEngine`) provides near real-time, low-latency, and deterministic prefix suggestions as users type in the HirrApp search input. It supports multi-domain suggestions across jobs, companies, candidate profiles, and recruitment documents while strictly respecting role-based visibility, tenant boundaries, and PII protection rules.

## 2. Architectural Design & Component Interaction

```
[ User Keystroke ]
       │
       ▼
[ SearchAutocompleteController ] (GET /api/v1/search/autocomplete)
       │
       ▼
[ SearchAutocompleteEngine ]
       ├── 1. Length & Boundary Validation (min: 2, max: 100, limit: 1-25)
       ├── 2. Safe Query Normalization (SearchQueryNormalizer, Module 19)
       ├── 3. Short/Empty Query Fast-Exit (< minQueryLength -> return empty [])
       ├── 4. Caller Security & Tenant Context Inspection (SearchPrincipal)
       ├── 5. In-Memory Cache Lookup (if enabled, tenant & role partitioned)
       ├── 6. Dual-Mode Domain Retrieval:
       │      ├── OpenSearch Client (prefix + match_phrase_prefix queries)
       │      └── Local JPA Projection Repositories (hermetic fallback)
       ├── 7. Match Classification (EXACT_PREFIX, TOKEN_PREFIX, PARTIAL_MATCH)
       ├── 8. Deterministic Scoring & Multi-Tier Tie Breaking
       └── 9. Response Envelope Truncation & DTO Sanitization
```

## 3. Core Engine Components
- **`SearchAutocompleteController`**: Exposes REST endpoint `GET /api/v1/search/autocomplete` with query params `q`/`query`, `domain`, and `limit`.
- **`SearchAutocompleteEngine`**: Core orchestration engine handling validation, normalization, retrieval, scoring, tenant filtering, and optional caching.
- **`SearchAutocompleteProperties`**: Spring `@ConfigurationProperties("hyrrapp.search.autocomplete")` enabling environment-level tuning of query length bounds, default/max limits, and in-memory caching.
- **`SuggestionMatchType`**: Categorization enum representing match quality (`EXACT_PREFIX`, `TOKEN_PREFIX`, `PARTIAL_MATCH`).
- **`AutocompleteSuggestionDto`**: Minimal, safe DTO ensuring zero leakage of candidate PII, phone numbers, email addresses, or unapproved metadata.
- **`AutocompleteResponse`**: Standard envelope exposing original query, normalized query, total count, suggestions list, queried domain codes, and server execution duration.

