# HUSP Module 62 — Prerequisite Repository Audit

## 1. Audit Scope & Objective

This prerequisite audit evaluates the actual HirrApp repository codebase, architectural components, and existing search mechanisms prior to implementing **Module 62: Deterministic Natural-Language Search Query Parsing**.

The objective is to establish an evidence-based roadmap that directly reuses and extends existing query processing, tokenization, Boolean AST structures (Module 61), domain execution planning, facet filtering, and security authorization without creating duplicate search subsystems or introducing non-deterministic AI/LLM dependencies.

---

## 2. Existing Search Architecture & Component Inventory

| Module & Component | Package / Path | Current State & Capabilities | Reusability in Module 62 |
| :--- | :--- | :--- | :--- |
| **Module 18 / 20: Full-Text Retrieval & Multi-Field Query** | `com.hyrrapp.search.query.OpenSearchMultiFieldQueryBuilder` | Builds OpenSearch DSL queries with weighted fields, multi-match, phrase matching, tenant isolation in `filter`, and lifecycle deletion checks in `mustNot`. | **High**: Target query builder for translated search criteria. |
| **Module 19: Search Query Normalization** | `com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer` | Normalizes whitespace, Unicode accents, case, and strips unsafe control characters. Produces `NormalizedSearchQuery`. | **High**: Pre-processing step for natural-language sentence normalization. |
| **Module 21: Query Interpretation & Synonyms** | `com.hyrrapp.search.interpretation.GovernedSynonymDictionary`, `DefaultSearchQueryInterpreter` | Governed single-pass synonym expansion and conservative typo recovery. | **Medium**: Can enrich extracted skills and titles without recursive expansion. |
| **Module 22: Pagination, Sorting & Facets** | `com.hyrrapp.search.navigation.SearchFilterFieldRegistry`, `SearchSortRegistry` | Enforces server-side facet validation (location, work mode, experience level, company, department). | **High**: Extracted attributes (e.g. location, experience, work mode) map to these canonical filters. |
| **Module 23: Universal Search Orchestration** | `com.hyrrapp.search.orchestration.UniversalSearchHitDto`, `UnifiedSearchExecutionPort` | Blends cross-domain hits across `CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`. | **High**: Executes queries when intent indicates multi-domain search. |
| **Module 61: Advanced Boolean Search** | `com.hyrrapp.search.booleanquery.*` | Lexer, LL(1) recursive descent parser, AST (`TermNode`, `PhraseNode`, `AndNode`, `OrNode`, `NotNode`, `GroupNode`), validation guardrails, and `OpenSearchBooleanQueryTranslator`. | **Critical**: Target representation for converted natural language expressions (e.g. `(Java OR Kotlin) AND NOT Android`). |
| **Security & Principal Context** | `com.hyrrapp.search.security.SearchPrincipal`, `DefaultSearchAuthorizationService` | Enforces tenant boundaries (`tenant_id.keyword`), RBAC permissions, and domain access checks (candidates/documents restricted to recruiters/admins). | **Critical**: Natural language queries must not bypass domain authorization. |
| **Frontend Search Interface** | `frontend/app/user/search/search.html`, `search.js`, `search.api.js` | Vanilla JS search client with query input, category tabs, filter sidebar, autocomplete, recent/popular searches, and error states. | **High**: Add Natural Language interpretation summary banner and editable criteria chips. |

---

## 3. Analysis of Natural-Language Search Requirements

### 3.1 Input Characteristics
Natural language search differs fundamentally from keyword and Boolean queries:
1. **Filler & Conversational Words**: Words like "Find", "Show me", "Candidates who know", "Looking for", "with", "having", "in", "of".
2. **Intent & Domain Clues**:
   - "candidates", "developers", "profiles", "engineers", "who know" $\rightarrow$ `CANDIDATE`
   - "jobs", "openings", "positions", "vacancies", "roles" $\rightarrow$ `JOB`
   - "companies", "employers", "organizations hiring" $\rightarrow$ `COMPANY`
   - "documents", "resumes", "templates", "guides" $\rightarrow$ `DOCUMENT`
3. **Structured Attribute Expressions**:
   - Experience: "3 years of experience", "at least 5 years", "more than 4 years", "between 2 and 5 years".
   - Location: "in Hyderabad", "based in Bengaluru", "remote".
   - Work Mode: "remote", "hybrid", "on-site".
   - Connectors: "Java and Spring Boot", "Java or Kotlin", "without Android", "excluding React".

### 3.2 Key Architectural Gaps to Bridge in Module 62
1. **No Natural Language Intent & Entity Classifier**: Currently, if a user enters `Find Java developers with 3 years of experience in Hyderabad`, the words `Find`, `with`, `years`, `of`, `experience`, `in` are either passed as raw keyword tokens or cause validation confusion.
2. **No Natural Language to Boolean AST Compiler**: Need a deterministic component that maps natural language connectors (`and`, `or`, `without`, `excluding`) and extracted entities into the Module 61 Boolean AST.
3. **No Interpretation Transparency DTO**: API and frontend need a typed DTO communicating what was extracted (skills, title, experience, location, domain) and whether clarification is needed.

---

## 4. Required Modifications & New Classes

### New Classes to Create (`com.hyrrapp.search.naturallanguage`):
1. `NaturalLanguageInterpretationProperties`: Configuration parameters (enabled, length, limits).
2. `SearchIntentType`: Enum for search intents (`CANDIDATE_DISCOVERY`, `JOB_DISCOVERY`, `COMPANY_DISCOVERY`, `DOCUMENT_DISCOVERY`, `UNIVERSAL_DISCOVERY`).
3. `InterpretationConfidenceState`: Enum for confidence (`EXACT_MATCH`, `RULE_MATCH`, `PARTIAL_INTERPRETATION`, `MULTIPLE_POSSIBLE_INTERPRETATIONS`, `UNSUPPORTED_EXPRESSION`, `CLARIFICATION_REQUIRED`).
4. `ExperienceOperator`: Enum (`EXACT`, `GREATER_THAN_OR_EQUAL`, `GREATER_THAN`, `LESS_THAN`, `BETWEEN`).
5. `ExperienceConditionDto`: Structured experience model.
6. `DeterministicQueryInterpretationDto`: Structured representation of the interpretation.
7. `NaturalLanguageEntityDictionary`: Canonical dictionaries for skills, titles, locations, work modes, seniority, education.
8. `DeterministicNaturalLanguageParser`: Core rule-based tokenizer and extractor.
9. `DeterministicNaturalLanguageSearchService`: High-level facade orchestrating parsing, Boolean expression generation, and validation.

### Modifications to Existing Classes:
1. `ValidatedSearchCriteria`: Add optional `DeterministicQueryInterpretationDto naturalLanguageInterpretation`.
2. `UnifiedSearchRequestValidator`: Inject `DeterministicNaturalLanguageSearchService`, run natural language parsing when query matches NL criteria, synthesize Boolean expression AST and filters.
3. `GlobalSearchResponse` / `UnifiedSearchResponse`: Include `DeterministicQueryInterpretationDto interpretation`.
4. `GlobalSearchController`: Pass interpretation in response envelopes.
5. `frontend/app/user/search/search.html` & `search.js`: Render interpretation summary banner when natural language queries are executed.

