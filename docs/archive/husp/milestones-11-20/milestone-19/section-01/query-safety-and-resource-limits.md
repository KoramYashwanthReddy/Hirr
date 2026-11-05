# Module 19 — Query Safety and Resource Limits

## 1. Bounded Computational Complexity
`DefaultSearchQueryNormalizer` guarantees linear $O(N)$ time and space complexity with zero backtracking regular expressions and zero recursion:
- **`maxInputScanLength = 1000`**: Checked immediately before any character iteration or Unicode normalization. Any raw string exceeding 1000 UTF-16 code units is rejected in $O(1)$ time with `QueryNormalizationOutcome.REJECTED_LIMIT_EXCEEDED`.
- **`maxQueryLength = 200`**: Enforced on the NFC-normalized `canonicalDisplayQuery` (`10..500` configurable via `SearchQueryNormalizationProperties`).
- **`maxTokenCount = 32`**: Enforced on extracted lexical tokens (`1..64` configurable via `SearchQueryNormalizationProperties`).
- **No Input Amplification**: Normalization only composes combining characters (`NFC`), collapses repeated whitespace/punctuation, or folds Latin ligatures (`ß` -> `ss`, `æ` -> `ae`, `œ` -> `oe`) on bounded tokens.

## 2. DSL Injection & Security Boundary
- `UnifiedSearchRequestValidator` verifies raw query text against OpenSearch DSL syntax (`{`, `}`, `_index`, `_script`, `_source`, `_routing`, `match_all`, `query_string`, `function_score`) **both before and after** `SearchQueryNormalizer.normalize(...)`, ensuring Unicode normalization or invisible character stripping (`_scr\u200Bipt` -> `_script`) cannot bypass DSL token detection!
- **Privacy & Redaction (`AC-14`)**: `NormalizedSearchQuery.diagnosticReason` and `SearchRequestValidationException` never echo raw or sensitive user query text into error messages or logs.

