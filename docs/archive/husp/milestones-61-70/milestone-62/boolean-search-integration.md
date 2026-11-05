# HUSP Module 62 — Boolean Search Integration

## 1. Integration Strategy

A core requirement of Module 62 is that the natural language parser must not replace the existing search engine or construct ad-hoc OpenSearch JSON queries directly. Instead, it compiles natural language into a clean, canonical Module 61 Boolean expression string, which is then parsed into an Abstract Syntax Tree (AST) by `BooleanSearchService`.

This achieves three vital architectural goals:
1. **Single Source of Truth**: All query validation, nesting depth limits, operator precedence, and AST translation remain strictly centralized in Module 61.
2. **Reversibility & Transparency**: The user can see the compiled Boolean query, edit it, or switch freely between conversational search and formal Boolean search.
3. **Guaranteed Security & Governance**: Module 61 guardrails (AST max depth, max clauses, allowed fields) automatically protect the cluster from pathological natural language expansions.

---

## 2. Compilation Rules & Transformation Mapping

### 2.1 Rule 1: Simple Conjunction

- Natural Language: `"Candidates who know Java and Spring Boot"`
- Extracted Skills: `[Java, Spring Boot]`
- Compiled Boolean Expression:
  `Java AND Spring Boot`
- Module 61 AST Representation:
  ```
          AND
         /   \
     "Java"  "Spring Boot"
  ```

### 2.2 Rule 2: Disjunction (Alternatives)

- Natural Language: `"Candidates with Java or Kotlin skills"`
- Extracted Skills: `[Java, Kotlin]`
- Compiled Boolean Expression:
  `Java OR Kotlin`
- Module 61 AST Representation:
  ```
          OR
         /   \
     "Java"  "Kotlin"
  ```

### 2.3 Rule 3: Disjunction with Exclusion (Partitioned)

- Natural Language: `"Candidates with Java or Kotlin skills but without Android experience"`
- Positive Skills: `[Java, Kotlin]`
- Excluded Skills: `[Android]`
- Compiled Boolean Expression:
  `(Java OR Kotlin) AND NOT Android`
- Module 61 AST Representation:
  ```
            AND
           /   \
         OR     NOT
        /  \     |
   "Java" "Kotlin" "Android"
  ```

### 2.4 Rule 4: Title and Location Combination

- Natural Language: `"Find Java developers in Hyderabad"`
- Extracted: Title `Java Developer`, Skill `Java`, Location `Hyderabad`
- Compiled Boolean Expression:
  `"Java Developer" AND Java`
- Structured Facet Applied:
  `criteria.setLocation("Hyderabad")`
- Combined OpenSearch execution applies the compiled Boolean AST to content/headline fields and adds an exact/match filter for `Hyderabad`.

---

## 3. Safe Fallback & AST Validation

In `UnifiedSearchRequestValidator.java`:
```java
if (interpretation != null && interpretation.getCompiledBooleanQuery() != null) {
    try {
        BooleanQueryNode ast = booleanSearchService.parseToAst(interpretation.getCompiledBooleanQuery());
        criteria.setBooleanAst(ast);
    } catch (Exception ex) {
        log.warn("Failed to compile natural language Boolean query: {} - error: {}",
                interpretation.getCompiledBooleanQuery(), ex.getMessage());
        // Graceful fallback: criteria retains raw query text
    }
}
```
If compilation ever encounters an edge case, it logs a diagnostic warning and falls back safely to raw keyword search without failing the request.

