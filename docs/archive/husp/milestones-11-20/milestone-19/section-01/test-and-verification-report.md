# Module 19 — Test and Verification Report

## 1. Automated Test Execution Summary

| Module | Test Command | Tests Run | Passed | Failed | Errors | Skipped |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp-search-service` | `.\mvnw.cmd test -f services\hyrrapp-search-service\pom.xml` | 263 | 263 | 0 | 0 | 0 |
| `hyrrapp-common` | `.\mvnw.cmd test -f services\hyrrapp-common\pom.xml` | 91 | 91 | 0 | 0 | 0 |
| `hyrrapp-jobs-service` | `.\mvnw.cmd test -f services\hyrrapp-jobs-service\pom.xml` | 43 | 43 | 0 | 0 | 0 |
| **Total Verified** | | **397** | **397** | **0** | **0** | **0** |

## 2. Module 19 Test Suites Added

### 2.1 `SearchQueryNormalizerTest` (24 Unit & Parameterized Tests)
- Normal query deterministic output (`UNCHANGED`, `Locale.ROOT` tokens).
- Leading, trailing, and repeated whitespace normalization across ASCII space, `\t`, `\n`, `\r`, NBSP (`\u00A0`), and ideographic space (`\u3000`).
- Blank, whitespace-only, control-only (`\u0000`–`\u001F`), and zero-width format-only (`\u200B`, `\u200C`, `\u200D`, `\uFEFF`) inputs -> `EMPTY_AFTER_NORMALIZATION`.
- Null input safety (`EMPTY_AFTER_NORMALIZATION` without NPE).
- Exact 200-character query accepted; 201-character query and >1000-character scan limit rejected (`REJECTED_LIMIT_EXCEEDED`).
- Maximum token count (`32` tokens accepted; `33` tokens rejected with `REJECTED_LIMIT_EXCEEDED`).
- Locale-independent lowercasing verified under `tr-TR` locale (`"SENIOR IT ARCHITECT"` -> `"senior it architect"`, preserving `"SENIOR IT ARCHITECT"` in `canonicalDisplayQuery`).
- Unicode `NFC` vs `NFD` equivalence (`"Café München Résumé"` composed vs combining sequences produce identical `canonicalDisplayQuery`, `normalizedMatchingQuery`, and `asciiFoldedQuery = "cafe munchen resume"`).
- Non-Latin script preservation (`"Software बेंगलुरु 東京 Москва القاهرة"`).
- Technical symbol preservation (`C++`, `C#`, `.NET`, `Node.js`, `CI/CD`).
- Hyphenated terms, curly apostrophes (`O’Reilly` -> `O'Reilly`), and multi-dash/multi-dot word separation (`Java---Spring...Boot` -> `Java Spring Boot`, never concatenating words).
- Punctuation-only inputs (`"..."`, `"!!!"`, `"???"`, `"---"`, `"!@#$%^&*()"`) -> `EMPTY_AFTER_NORMALIZATION`.
- Idempotence and repeated invocation stability (`normalize(firstPass.getCanonicalDisplayQuery())` returns `UNCHANGED` with identical tokens).
- `OpenSearchAnalyzerCompatibilityAssessor` verification across `JOB`, `CANDIDATE`, `COMPANY`, and `DOCUMENT` index mappings.

### 2.2 `SearchQueryNormalizationApiIntegrationTest` (3 `@SpringBootTest` MockMvc Integration Tests)
- End-to-end `POST /api/v1/search` with Unicode NFD, zero-width space `\u200B`, repeated punctuation, and technical terms (`"  C++++   \u200B  .NET  "`) normalizes query to `"C++ .NET"` and retrieves matching job projections.
- End-to-end `POST /api/v1/search` with punctuation-only query (`"... !!! ??? ---"`) returns HTTP `400 Bad Request` (`VALIDATION_ERROR`) and never triggers retrieval.
- End-to-end `POST /api/v1/search` with >32 tokens returns HTTP `400 Bad Request` (`VALIDATION_ERROR`) without leaking sensitive raw query text in error responses.

