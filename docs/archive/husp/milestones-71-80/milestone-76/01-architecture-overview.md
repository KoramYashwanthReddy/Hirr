# HUSP Module 76 — Architecture Overview
## Intelligent Search Suggestions and Query Assistance

### 1. Executive Summary

Module 76 implements the **Intelligent Search Suggestions and Query Assistance Engine** of the Hirr Unified Search Platform (HUSP). As recruiters type into the search bar, the engine assists in composing accurate, high-intent recruitment queries in real time.

The engine operates under strict deterministic engineering principles:
- **No Speculative Execution**: Suggestions assist query construction; they never silently trigger background searches or mutate candidate eligibility.
- **Sub-15ms Latency**: In-memory prefix lookup trees, hash-indexed canonical taxonomies, and bounded Levenshtein typo detection guarantee sub-15ms response times.
- **Multi-Category Assistance**: Blends canonical skills, standardized job titles, normalized geographic locations, dynamic filter expressions, Boolean AST assistance, deterministic natural language previews, and privacy-isolated recent queries into a unified ranked payload.

---

### 2. High-Level Architecture Diagram

```mermaid
flowchart TD
    User([Recruiter Input in Search Box]) -->|Debounced keystrokes 200ms| Controller[SearchSuggestionController /api/v1/search/suggestions]
    Controller --> Engine[SearchSuggestionService]
    
    subgraph Dictionaries [In-Memory Canonical Taxonomies]
        SkillDict[CanonicalSkillDictionary ~150 Skills & Synonyms]
        TitleDict[CanonicalJobTitleDictionary Standard Roles & Seniority]
        LocDict[CanonicalLocationDictionary Cities, States & Remote]
        FilterDict[Dynamic Filter Registry Module 65]
    end

    subgraph DeterministicEngines [Deterministic Intelligence Engines]
        SpellEngine[DeterministicQueryCorrectionEngine Typos & Range Order]
        BoolEngine[DeterministicBooleanAssistanceEngine AST Grammar & Tokens]
        NlpEngine[DeterministicNlpAssistanceEngine Deterministic NL Extraction]
    end

    subgraph PersistenceContext [Context & Privacy Isolation]
        Prefs[SearchPreferencesService Module 71 Personalization]
        Hist[SearchHistoryService Module 73 Isolated History]
    end

    Engine --> Dictionaries
    Engine --> DeterministicEngines
    Engine --> PersistenceContext
    
    Engine -->|Ranked Deduplicated Response| Controller
    Controller -->|JSON Payload < 15ms| UI[Dropdown: Corrections, NLP Preview, Boolean Bar, Categorized Items]
```

---

### 3. Core Engine Components

1. **Multi-Category Suggestion Engine (`SearchSuggestionServiceImpl`)**:
   - Collects candidates across Skills, Titles, Locations, Dynamic Filters, Boolean Operators, and Recent Searches.
   - Normalizes tokens, applies deterministic scoring, deduplicates by canonical text, and truncates to user-specified limits.
2. **Deterministic Query Correction Engine (`DeterministicQueryCorrectionEngine`)**:
   - Identifies technology typos (e.g. `sprng` -> `Spring Boot`, `jva` -> `Java`, `kubernets` -> `Kubernetes`).
   - Validates inverted numeric ranges (e.g. `experience:5-3` -> flags warning and suggests `experience:3-5`).
   - Audits syntactic closures for unclosed quotes and unmatched parentheses.
3. **Boolean Syntax Assistance Engine (`DeterministicBooleanAssistanceEngine`)**:
   - Live AST grammar validator detecting dangling binary operators (`Java AND`), leading operators, and unbalanced parentheses.
   - Dynamically recommends legal next expected tokens (`["TERM", "PHRASE", ")", "NOT"]`).
4. **Deterministic NLP Query Engine (`DeterministicNlpAssistanceEngine`)**:
   - Identifies natural language recruitment sentences (e.g. *"Senior Java developer with 3 years experience in Hyderabad"*).
   - Extracts structured components: Job Title, Canonical Skills, Experience bounds, Location, and Employment Type.
   - Provides a one-click structured query generation token.

