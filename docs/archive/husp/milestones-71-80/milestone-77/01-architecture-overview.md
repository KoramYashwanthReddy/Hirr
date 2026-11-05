# HUSP Module 77 — Architecture Overview

## Advanced Search Result Highlighting and Snippet Optimization Subsystem

### 1. Executive Summary & Purpose

Module 77 of the Hirr Unified Search Platform (HUSP) provides a production-grade, deterministic, and security-hardened search result highlighting and contextual snippet generation engine. As recruiters and hiring managers evaluate dense candidate profiles and job requisitions returned from multi-attribute searches (Module 18, 22, 61), they require immediate cognitive clarity on:
1. **Why a candidate or job matched** the search criteria.
2. **Which exact terms, phrases, and skills** triggered the match.
3. **Where within authorized fields** matching terms occur.
4. **Relevant contextual excerpts** bounded to readable word boundaries without truncating words in half.

Critically, highlighting operates as an **explainability and presentation layer**: it does not alter candidate eligibility decisions, does not perturb OpenSearch vector/BM25 baseline rankings, and never exposes restricted or un-redacted recruiter notes or private candidate data.

---

### 2. Architectural Blueprint

```mermaid
flowchart TD
    subgraph ClientLayer ["Frontend / Client Layer (Vanilla JS, HTML5, CSS3)"]
        UI[Search Results Card: People & Jobs]
        SafeRender[Safe HTML & DOM Sanitization Engine]
        ApiCl[searchApi.generateBatchHighlights]
    end

    subgraph ServiceLayer ["Backend Service Layer (Spring Boot / Java 21)"]
        Ctrl[SearchHighlightController / SearchHighlightServiceController]
        AuthGuard[Field-Level Authorization & Privacy Guard]
        Extractor[DeterministicQueryTermExtractor]
        SnippetGen[ContextualSnippetGenerator]
        HighlighterService[SearchHighlightServiceImpl]
    end

    subgraph Dictionaries ["Deterministic Canonical Dictionaries (Module 76 / 61)"]
        Skills[CanonicalSkillDictionary]
        Titles[CanonicalJobTitleDictionary]
        Locations[CanonicalLocationDictionary]
    end

    UI -->|Render request| ApiCl
    ApiCl -->|POST /api/v1/search/highlighting/batch| Ctrl
    Ctrl --> HighlighterService
    HighlighterService -->|Enforce Allowlist & Strip Sensitive Fields| AuthGuard
    HighlighterService -->|Single-Pass Parse Once| Extractor
    Extractor --> Skills
    Extractor --> Titles
    Extractor --> Locations
    HighlighterService -->|Highest-Density Window Selection| SnippetGen
    SnippetGen -->|Escaped Structured Segments & Safe HTML| HighlighterService
    HighlighterService -->|HighlightEvidenceDto| Ctrl
    Ctrl -->|ApiResponse Envelope| ApiCl
    ApiCl --> SafeRender
    SafeRender --> UI
```

---

### 3. Core Principles & System Boundaries

1. **Deterministic Execution**: Highlighting extraction uses strict deterministic algorithms (regex boundary evaluation, Trie-based and prefix lookups, exact phrase extraction), ensuring identical input queries produce identical highlighting spans across monolith and microservice deployments.
2. **Zero Rank Perturbation**: Highlighting is an explainability and cognitive facilitation mechanism. It does not alter OpenSearch score coefficients or re-rank candidate cohorts.
3. **Strict Boolean Exclusions**: Highlighting strictly enforces Boolean query semantics from Module 61. Excluded terms (`NOT python`, `-java`) are detected and **never highlighted** as positive matches.
4. **Field-Aware Authorization**: Only permitted candidate fields (`headline`, `skills`, `summary`, `currentCompany`, `location`, `experienceYears`) and job fields (`title`, `company`, `location`, `skills`, `description`) are processed. Restricted fields (`internalRecruiterNotes`, `confidentialFeedback`) are purged.
5. **Defense-in-Depth Safe Rendering**: All source content is escaped via standard HTML entity encoding (`&amp;`, `&lt;`, `&gt;`, `&quot;`, `&#039;`) prior to inserting semantic `<mark>` tags, and structured `HighlightSegmentDto` lists are emitted for clients preferring direct DOM element assembly.

