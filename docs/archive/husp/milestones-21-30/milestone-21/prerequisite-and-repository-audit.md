# Module 21 — Prerequisite and Repository Audit

## 1. Executive Summary
This audit inspects the HirrApp repository and verified deliverables from Modules 01–20 prior to implementing **Module 21 — Query Interpretation, Synonyms, and Typographical Recovery**.

## 2. Relevant Implementation Files Inspected
- **Module 18 (Unified Search API & Validation)**:
  - `GlobalSearchController.java`, `UnifiedSearchRequest.java`, `UnifiedSearchRequestValidator.java`, `ValidatedSearchCriteria.java`, `DefaultUnifiedSearchExecutionAdapter.java`, `UnifiedSearchResponse.java`.
- **Module 19 (Query Normalization & Text Analysis)**:
  - `SearchQueryNormalizer.java`, `DefaultSearchQueryNormalizer.java`, `NormalizedSearchQuery.java`, `QueryNormalizationOutcome.java`, `SearchQueryNormalizationProperties.java`, `OpenSearchAnalyzerCompatibilityAssessor.java`.
- **Module 20 (Full-Text Retrieval & Multi-Field Query Engine)**:
  - `SearchableFieldCatalog.java`, `SearchFieldDefinition.java`, `SearchIndexAliasResolver.java`, `OpenSearchMultiFieldQueryBuilder.java`, `OpenSearchHitResultMapper.java`, `OpenSearchMultiFieldRetrievalEngine.java`.
- **Local Projection Engine**:
  - `SearchServiceImpl.java`, `LocalProjectionSearchEngine.java`.

## 3. Existing Query-Processing Architecture & Capabilities
1. `UnifiedSearchRequestValidator` validates request structure, DSL safety, RBAC, and tenant boundaries, and calls `SearchQueryNormalizer.normalize(...)` to produce `NormalizedSearchQuery` (`canonicalDisplayQuery`, `normalizedMatchingQuery`, `asciiFoldedQuery`, `tokens`).
2. `OpenSearchMultiFieldQueryBuilder` builds a single `BoolQuery` per entity type using `NormalizedSearchQuery`.
3. Currently, neither `OpenSearchMultiFieldQueryBuilder` nor `LocalProjectionSearchEngine` performs synonym expansion or controlled typographical recovery.

## 4. Proposed Query-Interpretation Design (`com.hyrrapp.search.interpretation`)
1. **Governed Synonym Rule & Dictionary (`SynonymRule`, `SynonymDirection`, `GovernedSynonymDictionary`)**:
   - Each `SynonymRule` has a validated `ruleId`, `canonicalTerm`, `alternatives` (`List<String>`), `direction` (`BIDIRECTIONAL` or `DIRECTIONAL`), `applicableEntityTypes` (`Set<SearchEntityType>`, empty = global across all searchable domains), `locale` (default `"en"`), `enabled` flag, and `version`.
   - All terms in `SynonymRule` are normalized at load/validation time using `SearchQueryNormalizer` so dictionary terms obey the exact same NFC, case, and token rules as user queries.
   - Startup/configuration validation rejects blank IDs, duplicate rule IDs, empty alternatives, self-referential alternatives, or DSL tokens.
   - Single-pass (non-recursive) expansion: an alternative produced by Rule A never triggers Rule B (`AC-06`).
2. **Controlled Typographical Recovery (`TypoRecoveryEngine`, `TypoRecoveryCandidate`)**:
   - Uses a deterministic, bounded Damerau-Levenshtein (optimal string alignment, max edit distance `1` for token length `5..7`, max edit distance `2` for token length `>= 8`) vocabulary check against a curated, domain-verified recruitment and technology vocabulary (`java`, `python`, `kubernetes`, `opensearch`, `postgresql`, `springboot`, `microservices`, `typescript`, `javascript`, `developer`, `engineer`, `architect`, `recruiter`, `candidate`, `bengaluru`, etc.) AND supports bounded OpenSearch fuzziness (`fuzziness: "AUTO:5,8"`, `prefix_length: 2`, `max_expansions: 10`) on eligible long tokens (`length >= 5`).
   - **Conservative Short & Technical Token Protection (`AC-08`)**:
     - Tokens with `length < 5` (`c`, `go`, `java`, `sql`, `hr`, `ui`, `qa`, `aws`, `sre`, `api`) and tokens containing technical punctuation (`c++`, `c#`, `.net`, `node.js`, `ci/cd`) are **never** typo-rewritten or fuzzied.
     - Tokens already present in the known domain vocabulary (`java`, `engineer`, `opensearch`) are **never** rewritten.
3. **Interpreted Query Contract (`InterpretedSearchQuery`, `SearchQueryInterpreter`, `DefaultSearchQueryInterpreter`)**:
   - Preserves `NormalizedSearchQuery originalNormalizedQuery` intact (`AC-03`).
   - Holds bounded `List<String> synonymAlternatives` (max `4` alternatives, lower-weighted boost `0.75f` in OpenSearch), bounded `List<TypoRecoveryCandidate> typoRecoveryCandidates` (max `2` candidates, lower-weighted boost `0.60f`), `Set<String> expandedMatchingTerms`, and `QueryInterpretationOutcome`.
4. **Integration with Module 20 Retrieval (`OpenSearchMultiFieldQueryBuilder` & `DefaultUnifiedSearchExecutionAdapter`)**:
   - `ValidatedSearchCriteria` carries `InterpretedSearchQuery interpretedQuery`.
   - `OpenSearchMultiFieldQueryBuilder` incorporates `InterpretedSearchQuery`'s approved synonym alternatives (`boost * 0.75f`) and typo recovery alternatives (`boost * 0.60f`) into the single `BoolQuery` (`should` clauses) while keeping the original normalized query at full weight (`1.0x`) and enforcing identical tenant, visibility, and eligibility `filter`/`must_not` constraints (`AC-11`, `AC-12`) — zero extra OpenSearch network requests!

