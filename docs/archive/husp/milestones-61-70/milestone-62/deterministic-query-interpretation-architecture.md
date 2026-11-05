# HUSP Module 62 — Deterministic Query Interpretation Architecture

## 1. Architectural Overview

The deterministic natural-language query parser functions as an intelligent front-end pre-processor that integrates cleanly into the existing HUSP search pipeline. It acts as an adapter between human natural-language prose and the formal AST-based query engine implemented in Module 61.

```
                      +------------------------------------------+
                      | User Input: "Find Java developers with   |
                      | 3 years of experience in Hyderabad"      |
                      +------------------------------------------+
                                           |
                                           v
                      +------------------------------------------+
                      | UnifiedSearchRequestValidator / Gateway  |
                      +------------------------------------------+
                                           |
                                           v
                      +------------------------------------------+
                      | DeterministicNaturalLanguageSearchService|
                      +------------------------------------------+
                                           |
                   +-----------------------+-----------------------+
                   |                                               |
                   v                                               v
+--------------------------------------+       +--------------------------------------+
| NaturalLanguageEntityDictionary     |       | DeterministicNaturalLanguageParser   |
| - Skills (Java, Spring Boot, etc.)   |       | 1. Natural Language Detection        |
| - Titles (Developer, Backend, etc.)  |       | 2. Intent Identification             |
| - Locations (Hyderabad, Remote, etc.)|       | 3. Exclusion Partitioning            |
| - Work Modes, Seniority, Education   |       | 4. Entity Extraction & Ordering      |
+--------------------------------------+       | 5. Experience Numerical Parsing      |
                                               | 6. Boolean AST Synthesis             |
                                               +--------------------------------------+
                                                                   |
                                                                   v
                                               +--------------------------------------+
                                               | BooleanSearchService (Module 61)     |
                                               | - Lexer & Tokenizer                  |
                                               | - Recursive Descent Parser (AST)     |
                                               | - Complexity & Depth Governance      |
                                               +--------------------------------------+
                                                                   |
                                                                   v
                                               +--------------------------------------+
                                               | MultiFieldQueryBuilder / OpenSearch  |
                                               | - Multi-Tenant Isolation Filter      |
                                               | - Shard Routing                      |
                                               | - Execution & Highlight Engine       |
                                               +--------------------------------------+
```

---

## 2. Component Structure

### 2.1 Package: `com.hyrrapp.search.naturallanguage`

1. **`SearchIntentType`**:
   - Enumeration defining the semantic target domain:
     - `CANDIDATE_DISCOVERY`: Searching for people, profiles, candidates, applicants, developers.
     - `JOB_DISCOVERY`: Searching for open positions, openings, postings, vacancies, jobs.
     - `COMPANY_DISCOVERY`: Searching for organizations, companies, startups, employers.
     - `DOCUMENT_DISCOVERY`: Searching for policies, handbooks, PDFs, agreements, documents.
     - `UNIVERSAL_DISCOVERY`: Broad or cross-domain searches when intent is ambiguous or multi-domain.

2. **`ExperienceOperator`**:
   - Enumeration defining numerical comparison semantics:
     - `EXACT` (`=`)
     - `GREATER_THAN_OR_EQUAL` (`>=`)
     - `GREATER_THAN` (`>`)
     - `LESS_THAN` (`<`)
     - `BETWEEN` (`min..max`)

3. **`ExperienceConditionDto`**:
   - Structured data transfer object recording operator, `minYears`, `maxYears`, and raw user expression.

4. **`InterpretationConfidenceState`**:
   - Enumeration modeling the deterministic confidence tier:
     - `EXACT_MATCH`: 100% matched known patterns and entities with zero leftover tokens.
     - `RULE_MATCH`: High-confidence match against established linguistic templates.
     - `PARTIAL_INTERPRETATION`: Core entities identified; secondary terms retained as residual keywords.
     - `CLARIFICATION_REQUIRED`: Ambiguous syntax or contradictory terms detected.
     - `UNINTERPRETED`: Query treated strictly as raw keyword text.

5. **`DeterministicQueryInterpretationDto`**:
   - Comprehensive model containing:
     - `rawQuery`: Original user input string.
     - `intent`: Inferred `SearchIntentType`.
     - `confidenceState`: Categorized `InterpretationConfidenceState`.
     - `extractedTitles`, `extractedSkills`, `extractedLocations`, `extractedWorkModes`, `extractedSeniority`, `extractedEducation`: Extracted entity lists.
     - `experienceCondition`: Parsed experience constraints.
     - `compiledBooleanQuery`: Generated Module 61 Boolean expression.
     - `userFacingSummary`: Human-readable summary (e.g. `"Showing candidates with skill Java and title Java Developer in Hyderabad"`).
     - `matchedRules`: List of diagnostic internal rules fired during parsing.

6. **`NaturalLanguageEntityDictionary`**:
   - Centralized catalog of canonical entity mappings and their synonyms/aliases, avoiding hardcoded string constants throughout the engine.

7. **`DeterministicNaturalLanguageParser`**:
   - Core engine implementing pattern recognition, regular expression extractors, token partitioning, and query compilation.

8. **`DeterministicNaturalLanguageSearchService`**:
   - High-level orchestration service providing caching, telemetry metrics, and validation.

---

## 3. Execution Pipeline Step-by-Step

1. **Detection Phase**:
   - Inspect raw query string. If already containing explicit uppercase Module 61 operators (`AND`, `OR`, `NOT`, `field:value`), raw Boolean processing takes precedence unless conversational markers (`find`, `candidates who`, `developers with`) are present.
2. **Intent Classification Phase**:
   - Match verb/noun prefixes (`find candidates`, `looking for`, `companies hiring`, `jobs in`).
3. **Partitioning Phase**:
   - Split input into positive requirement segment and negative/exclusion segment based on exclusion markers (`without`, `excluding`, `except`, `but not`).
4. **Entity Extraction Phase**:
   - Scan tokens against `NaturalLanguageEntityDictionary` with appearance-order preservation.
5. **Numerical Parsing Phase**:
   - Extract experience years and comparative operators using bounded regex patterns.
6. **AST Compilation Phase**:
   - Synthesize canonical Boolean expression:
     - Group positive skills with `OR` or `AND` as indicated.
     - Append exclusion skills with `AND NOT <skill>`.
     - Compile using `BooleanSearchService.parseToAst(compiledQuery)`.
7. **Downstream Execution**:
   - Injected into `ValidatedSearchCriteria`, executed by `SearchServiceImpl` through OpenSearch with enforced tenant isolation.

