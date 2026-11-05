# Module 19 — Tokenization and Analyzer Compatibility

## 1. Lexical Tokenization Behavior
`DefaultSearchQueryNormalizer.extractLexicalTokens(...)` splits `canonicalDisplayQuery` on normalized ASCII spaces, trims outer decorative punctuation via `cleanTokenBoundaries(...)` while preserving leading `.` (`.net`) and trailing `+`/`#` (`c++`, `c#`), filters out tokens lacking any letter or digit, and lowercases each token with `Locale.ROOT`.

## 2. OpenSearch Analyzer Compatibility Assessment (`OpenSearchAnalyzerCompatibilityAssessor`)
`OpenSearchAnalyzerCompatibilityAssessor` inspects all four canonical index mapping files (`jobs-index-v1.json`, `candidates-index-v1.json`, `companies-index-v1.json`, `documents-index-v1.json`):

| Index Family | Physical Index | Text Analyzers | Keyword Normalizer | Lowercase Aligned | ASCII-Folding Aligned |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `JOB` | `hirrapp_jobs_v1` | `job_text_analyzer`, `job_title_analyzer` | `job_keyword_normalizer` | Yes | Yes |
| `CANDIDATE` | `hirrapp_candidates_v1` | `candidate_text_analyzer`, `candidate_name_analyzer` | `candidate_keyword_normalizer` | Yes | Yes |
| `COMPANY` | `hirrapp_companies_v1` | `company_text_analyzer`, `company_name_analyzer` | `company_keyword_normalizer` | Yes | Yes |
| `DOCUMENT` | `hirrapp_documents_v1` | `document_text_analyzer`, `document_name_analyzer` | `document_keyword_normalizer` | Yes | Yes |

## 3. Documented Analyzer Trade-offs (For Module 20 Multi-Field Query Engine)
No existing index mappings or live indexes were modified or recreated in Module 19 (`AC-11`). Two architectural nuances between `SearchQueryNormalizer` and the existing v1 mappings are documented and verified by `OpenSearchAnalyzerCompatibilityAssessor`:
1. **`STANDARD_TOKENIZER_SYMBOL_STRIPPING`**:
   - OpenSearch's `standard` tokenizer on `text` fields (`title`, `content`, `skillsText`) splits on UAX #29 boundaries and drops `+`, `#`, and leading `.` (turning `C++` and `C#` into `c`), **whereas** `keyword` fields and `.raw` subfields using `*_keyword_normalizer` (`attributes.skills`, `title.raw`) preserve `"c++"`, `"c#"`, and `".net"` intact.
   - Retaining `c++`, `c#`, and `.net` in `NormalizedSearchQuery` ensures exact matching against `attributes.skills` (`keyword`) in OpenSearch and `LocalProjectionSearchEngine`. In Module 20, multi-field OpenSearch queries should target both `attributes.skills` / `.raw` keyword fields and analyzed `text` fields.
2. **`STOP_TOKEN_FILTER_ASYMMETRY`**:
   - `*_text_analyzer` includes the `stop` token filter (which drops English stopwords like `"it"`, `"in"`, `"a"`), whereas `*_title_analyzer` / `*_name_analyzer` and `SearchQueryNormalizer` preserve all tokens so queries like `"IT Director"` or `"CompTIA A+"` retain `"it"` and `"a+"` when matching title and skill fields.

