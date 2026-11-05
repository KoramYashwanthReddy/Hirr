# Module 19 — Query Normalization Contract

## 1. Architectural Boundary
`SearchQueryNormalizer` (`com.hyrrapp.search.normalization.SearchQueryNormalizer`) defines a pure, deterministic, framework-independent interface for transforming user query text into an immutable `NormalizedSearchQuery`. It does not depend on HTTP controllers or web-layer classes and can be invoked from `UnifiedSearchRequestValidator`, `DefaultUnifiedSearchExecutionAdapter`, or any downstream retrieval service.

## 2. Input & Output Contract (`NormalizedSearchQuery`)

| Field | Type | Description |
| :--- | :--- | :--- |
| `canonicalDisplayQuery` | `String` | Unicode NFC-normalized, control/invisible-character stripped, whitespace-collapsed, punctuation-normalized query preserving original letter case |
| `normalizedMatchingQuery` | `String` | `Locale.ROOT` lowercased space-joined lexical tokens for case-insensitive matching |
| `asciiFoldedQuery` | `String` | Latin diacritic ASCII-folded representation of `normalizedMatchingQuery` aligned with OpenSearch `asciifolding` token filters while preserving non-Latin scripts intact |
| `tokens` | `List<String>` | Unmodifiable list of bounded, normalized lexical tokens (`1..32` tokens) preserving meaningful technical symbols (`c++`, `c#`, `.net`, `node.js`, `full-stack`, `ci/cd`, `o'reilly`) |
| `characterLength` | `int` | Length of `canonicalDisplayQuery` in NFC characters |
| `tokenCount` | `int` | Number of extracted searchable tokens |
| `outcome` | `QueryNormalizationOutcome` | One of `UNCHANGED`, `NORMALIZED`, `EMPTY_AFTER_NORMALIZATION`, or `REJECTED_LIMIT_EXCEEDED` |
| `diagnosticReason` | `String` | Safe, non-sensitive diagnostic message when empty or rejected (never echoes raw sensitive query text) |

## 3. Outcome Semantics (`QueryNormalizationOutcome`)
- `UNCHANGED`: Query was already in canonical NFC form with normalized whitespace/punctuation and produced >= 1 searchable token.
- `NORMALIZED`: Query underwent canonicalization (Unicode NFC, invisible character stripping, whitespace collapsing, or typographic punctuation unification) and produced >= 1 searchable token.
- `EMPTY_AFTER_NORMALIZATION`: Query was null, blank, invisible-only (`\u200B`, `\uFEFF`), or punctuation-only (`"... !!!"`) and produced 0 searchable tokens.
- `REJECTED_LIMIT_EXCEEDED`: Query exceeded `maxInputScanLength` (1000), `maxQueryLength` (200), or `maxTokenCount` (32).

