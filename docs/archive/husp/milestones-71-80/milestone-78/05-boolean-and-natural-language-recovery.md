# HUSP Module 78 — Boolean and Natural Language Recovery

## AST Expression Simplification and Deterministic NLP Deconstruction

### 1. Boolean Expression Simplification (Module 61 Integration)

In Module 61, Boolean queries are parsed into an Abstract Syntax Tree (AST) supporting `AND`, `OR`, `NOT`, and parenthetical grouping:
- When a search query contains dense `AND` operators (e.g. `Java AND Spring Boot AND PostgreSQL AND Docker`), candidate availability drops precipitously because every attribute is mandatory.
- The recovery engine transforms dense `AND` chains by grouping peripheral skills into disjunctive `OR` clusters:
  $$Q_{\text{orig}} = S_1 \land S_2 \land S_3 \land S_4 \implies Q_{\text{prop}} = S_1 \land (S_2 \lor S_3 \lor S_4)$$
- **Preservation of Negative Constraints**: Any `NOT` exclusion (e.g. `NOT Python`) is strictly preserved across AST transformations. Excluded terms are never changed into positive options.

---

### 2. Natural Language Query Deconstruction (Module 62 Integration)

Recruiters frequently enter long conversational requests:
> *"Java backend developers with at least 5 years experience in Hyderabad who know Spring Boot, Docker and AWS"*

Naively passing this whole sentence into full-text OpenSearch matches conversational words (*"looking"*, *"for"*, *"who"*, *"know"*) that dilute BM25 scoring or fail phrase matches.

#### Deterministic Parsing Pipeline
1. `DeterministicNlpAssistanceEngine` extracts recognized semantic entities:
   - Intent: `FIND_CANDIDATES`
   - Target Job Title: `Java Developer`
   - Core Skills: `["Java", "Spring Boot", "Docker", "AWS"]`
   - Numeric Experience: `5+ years`
   - Location: `Hyderabad`
2. **Structured Query Recommendation (`rec_nlp_structured`)**:
   Generates an exact indexed query:
   ```
   skill:"Java" skill:"Spring Boot" location:"Hyderabad" experience>=5
   ```
3. The recruiter reviews the recognized components in the recovery card and can preview or execute the structured query with one click.

