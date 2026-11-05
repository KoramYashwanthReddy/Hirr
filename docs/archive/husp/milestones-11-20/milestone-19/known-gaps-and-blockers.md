# Module 19 — Known Gaps and Blockers

## 1. Documented Analyzer Nuances & Roadmap Deferrals
1. **OpenSearch `standard` Tokenizer vs Technical Symbols (Target: Module 20)**:
   - As verified by `OpenSearchAnalyzerCompatibilityAssessor`, the v1 index mappings (`jobs-index-v1.json`, `candidates-index-v1.json`, `companies-index-v1.json`, `documents-index-v1.json`) use the `standard` tokenizer on `text` fields (`title`, `content`, `skillsText`), which strips `+`, `#`, and leading `.` (`C++` -> `c`), while `keyword` fields using `*_keyword_normalizer` (`attributes.skills`, `title.raw`) preserve `"c++"`, `"c#"`, and `".net"`.
   - `SearchQueryNormalizer` preserves `c++`, `c#`, and `.net` in `NormalizedSearchQuery` so Module 20's multi-field query builder can match both `keyword` (`attributes.skills`, `.raw`) and `text` fields without requiring an index rebuild in Module 19 (`AC-11`).
2. **Stopword Asymmetry in Full-Text Analyzers (Target: Module 20)**:
   - `*_text_analyzer` includes the English `stop` filter while `*_title_analyzer` / `*_name_analyzer` and `SearchQueryNormalizer` retain all tokens.
3. **Morphological / Dictionary-Based Multilingual Segmentation**:
   - Module 19 preserves all non-Latin Unicode scripts (`NFC`) and space-delimited tokens safely, but does not claim dictionary-based CJK/Indic morphological segmentation, synonym expansion (Module 21), or typo recovery (Module 21).
4. **Live OpenSearch Cluster Verification**:
   - All unit, analyzer-mapping inspection, and `@SpringBootTest` MockMvc integration tests executed and passed in-process; live external OpenSearch cluster query execution belongs to Module 20.

## 2. Active Blockers
- **None**. All Module 19 requirements and acceptance criteria (`AC-01`–`AC-21`) are satisfied.

