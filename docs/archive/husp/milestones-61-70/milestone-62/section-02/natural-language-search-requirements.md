# HUSP Module 62 — Natural-Language Search Requirements

## 1. Executive Summary & Objective

The primary objective of **HUSP Module 62** is to enable ordinary users—recruiters, hiring managers, interviewers, and candidate members—to express search intentions using conversational sentences in HirrApp without requiring manual translation into rigid Boolean syntax or complex faceted filters.

Crucially, this capability is architected under an unwavering architectural constraint:
**ZERO reliance on Artificial Intelligence (AI), Machine Learning (ML), Large Language Models (LLMs), external AI cloud endpoints, or non-deterministic probabilistic natural language processing.**

All natural language interpretations within HirrApp Unified Search Platform (HUSP) are computed via deterministic finite-state query parsing, governed semantic entity dictionaries, explicit pattern templates, and bounded regex grammar rules. Every query produces predictable, auditable, and testable structured criteria compiled directly into the Module 61 Boolean AST.

---

## 2. Business & User Requirements

### 2.1 Target Personas & Core Workflows

1. **Recruiters & Talent Acquisition Specialists**:
   - Naturally search for talent: `"Find Java developers with 3 years of experience in Hyderabad."`
   - Evaluate skills with exclusions: `"Candidates with Java or Kotlin skills but without Android experience."`
   - Screen for seniority: `"Find senior backend developers with more than 5 years of experience."`
2. **Candidates & Job Seekers**:
   - Search for active requisitions: `"Find active Java developer jobs in Hyderabad."`
   - Filter by work mode: `"Remote Python developer jobs with competitive salary."`
3. **Enterprise Sourcing & Business Development**:
   - Identify employers and hiring partners: `"Companies hiring backend developers."`
4. **Compliance & Knowledge Officers**:
   - Retrieve operational documentation: `"Find policy documents and recruitment guidelines."`

### 2.2 Functional Requirements

- **FR-01 (Intent Classification)**: Deterministically identify user intent (`CANDIDATE_DISCOVERY`, `JOB_DISCOVERY`, `COMPANY_DISCOVERY`, `DOCUMENT_DISCOVERY`, `UNIVERSAL_DISCOVERY`) based on trigger phrases, nouns, and verbs.
- **FR-02 (Canonical Entity Extraction)**: Extract skills, job titles, locations, work modes, seniority levels, and degrees against a centralized, governed entity dictionary (`NaturalLanguageEntityDictionary`).
- **FR-03 (Numerical Experience Modeling)**: Parse exact, comparative, and range experience requirements (`EXACT`, `GREATER_THAN_OR_EQUAL`, `GREATER_THAN`, `LESS_THAN`, `BETWEEN`) and bind them to structured integer bounds.
- **FR-04 (Disjunction & Exclusion Partitioning)**: Correctly interpret logical connectives (`and`, `or`, `with`, `for`, `without`, `excluding`, `except`, `but not`) and compile them into strict Boolean operators (`AND`, `OR`, `NOT`).
- **FR-05 (Deterministic Boolean Compilation)**: Compile extracted criteria into a valid Module 61 Boolean query expression (e.g., `(Java OR Kotlin) AND NOT Android`).
- **FR-06 (Structured API DTO Response)**: Expose `DeterministicQueryInterpretationDto` across all search endpoints, returning confidence state, user summary, extracted criteria, and rule audit logs.
- **FR-07 (Transparency & User Agency)**: Render an interactive interpretation banner in the UI showing exactly how the sentence was parsed, with one-click dismissal to raw keyword search.

### 2.3 Non-Functional Requirements & Governance Invariants

- **NFR-01 (Deterministic Execution)**: Given identical input text, dictionary state, and configuration, the parser must produce the byte-for-byte identical AST and structured criteria 100% of the time across all JVM instances.
- **NFR-02 (Zero Third-Party Model Dependencies)**: Zero calls to external OpenAI, Anthropic, Google Vertex, HuggingFace, or local PyTorch/ONNX models.
- **NFR-03 (Sub-Millisecond Latency Overhead)**: Parsing and AST compilation overhead must be under 2.0 ms per query under standard enterprise load.
- **NFR-04 (Strict Tenant Isolation)**: Compiled queries must preserve tenant scoping (`tenant_id = X` filter) in OpenSearch without exception.
- **NFR-05 (Backward Compatibility)**: Existing keyword queries, exact phrase searches (`"Spring Boot"`), and Module 61 Boolean queries (`Java AND Spring Boot`) must continue to function without degradation or regression.

