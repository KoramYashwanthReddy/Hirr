# HUSP Module 77 — Performance and Reliability

## Latency Budgets, Batch Optimization, and Resilient Highlighting

### 1. Performance Target & Latency Budget

Search highlighting operates on the critical rendering path of every search interaction. If highlighting introduces latency spikes, total search perceived latency will degrade.
- **Latency Target**: Sub-5ms per search result page (up to 20 candidate/job cards).
- **Memory Footprint**: $O(K + N)$ where $K$ is the number of query tokens and $N$ is snippet length (~140 chars).
- **Throughput**: Zero external network or database roundtrips required during snippet generation.

---

### 2. High-Performance Architectural Optimizations

#### A. Single-Pass Query Parsing across Batches
In `POST /api/v1/search/highlighting/batch`, the search query string is parsed and tokens are extracted **exactly once**:
```java
ExtractedQueryTerms queryTerms = termExtractor.extract(query);
```
These extracted positive keywords, exact phrases, canonical skills, job titles, and excluded terms are reused across all candidate/job items in the page batch. This avoids redundant regex compilation and dictionary lookups per card.

#### B. Early Exits for Empty Content
Items lacking matching terms or containing blank fields bypass window scoring completely:
```java
if (text == null || text.trim().isEmpty()) {
    return Collections.emptyList();
}
```

#### C. Word Boundary Snapping with Bounded Lookaheads
Lookaheads for whitespace and sentence punctuation are capped at 15–25 characters from target window boundaries. This ensures $O(1)$ constant-time boundary snapping without scanning full document bodies.

---

### 3. Fault Tolerance & Graceful Degradation

| Failure Mode | Resilience Behavior |
| :--- | :--- |
| **Malformed Query String** (e.g. unclosed quotes) | `DeterministicQueryTermExtractor` falls back to tokenizing residual words without throwing syntax exceptions. |
| **Non-Matching Profile** | Returns empty snippet list; frontend displays standard candidate headline/summary without `<mark>` tags. |
| **Backend Service Timeout or Network Disruption** | Frontend `search.js` includes the client-side fallback `buildSafeHighlightedText(text, query)` to render safe local highlights immediately without UI failure. |
| **Extreme Text Length (>100,000 chars)** | Text inputs are capped at canonical bounds before snippet scanning; snippet generator only scans until `maxSnippets` (default 2) are satisfied. |

