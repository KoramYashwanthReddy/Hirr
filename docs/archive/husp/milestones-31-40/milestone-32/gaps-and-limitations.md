# HUSP Module 32 — Gaps, Scope Boundaries, and Deferred Capabilities

## 1. Explicit Scope Boundaries (Strict Adherence)
Module 32 is strictly limited to the core Search Autocomplete and Typeahead Engine. The following capabilities are explicitly assigned to future modules and were intentionally **not** implemented in Module 32:

1. **User Recent Searches & Search History:**
   - Tracking recent user queries, storing per-user search logs, and displaying personalized "Recent Searches" chips are assigned to **Module 33** (`Recent Searches, Popular Searches, and Query Suggestions`).
   
2. **Platform-Wide Popular Trending Queries:**
   - Aggregating top-searched keywords and serving global trending search suggestions are assigned to **Module 33**.

3. **Did-You-Mean & Fuzzy Typo Spell Correction:**
   - Generating fuzzy edit-distance suggestions or Levenshtein spell checks is assigned to **Module 34** (`Search Query Spell Correction and "Did You Mean" Engine`).

4. **Faceted Filtering & Drill-Down Navigation:**
   - Dynamic facet counts and aggregation filters are assigned to **Module 35** (`Faceted Navigation and Filtering Engine`).

5. **AI / LLM-Generated Completions:**
   - Generative query expansions and conversational search assistants are assigned to Phase 9 / 10 advanced modules.

## 2. Verified Technical Limitations & Operational Notes
- **Local Fallback vs. OpenSearch:** In offline/test environments where OpenSearch cluster is unreachable, local repository scanning performs in-memory containment checks. In production environments with active OpenSearch clusters, prefix and match-phrase-prefix queries leverage inverted index speed.
- **Cache Invalidation:** The in-memory cache relies on a time-to-live (TTL) expiry mechanism. Real-time cache eviction triggered by entity update events will be enhanced alongside event streaming in later phases.

