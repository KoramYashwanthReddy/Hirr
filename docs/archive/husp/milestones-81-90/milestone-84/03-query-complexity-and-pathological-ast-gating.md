# HUSP Module 84: Search Abuse Detection and Intelligent Query Protection

## Document 03 — Query Complexity & Pathological AST Gating

---

### 1. The Threat of Pathological Search Queries

Recruiters frequently construct sophisticated queries with multiple skills, titles, boolean operators, and location filters. However, malicious actors or poorly designed client integrations can construct queries specifically designed to inflict maximum computational burden on OpenSearch and database clusters.

Pathological queries cause:
* **Lucene Finite State Automata (FSA) State Explosions**: Caused by unbounded leading wildcards (`*developer`) or nested regular expressions across millions of indexed documents.
* **OpenSearch Max Clause Exceptions**: Massive disjunctions (`OR` chains with hundreds of clauses) causing `BooleanQuery$TooManyClauses` errors and JVM heap thrashing.
* **Deep AST Stack Exhaustion**: Arbitrarily deep nesting (`((((((a OR b) AND c) OR d) AND e)...))`) leading to stack overflow errors or astronomical AST parsing overhead.

---

### 2. AST Complexity Inspection Thresholds

`SearchAbuseDetectionEngine` inspects every incoming query string and canonical AST before downstream execution:

```mermaid
flowchart LR
    QueryStr[Incoming Raw Query String] --> PreParse[Lexical & Regex Pre-Flight Scanner]
    PreParse --> ASTParser[Canonical AST Synthesizer]
    ASTParser --> ASTInspector[AST Complexity & Depth Inspector]
    
    subgraph ThresholdRules [Gating Thresholds]
        D[Max AST Depth <= 10]
        T[Max Query Terms <= 50]
        O[Max Boolean OR Clauses <= 15]
        W[Leading Wildcards / Prohibited Regex = 0]
        C[Max Query String Length <= 2,048 chars]
    end
    
    ASTInspector --> ThresholdRules
    ThresholdRules -->|All Rules Satisfied| Accepted[NORMAL / LOW_RISK -> Permit Execution]
    ThresholdRules -->|Threshold Violated| Rejected[SUSPICIOUS / HIGH_RISK -> Gated / 400 Bad Request]
```

### Complexity Limits Table

| Metric | Safe Production Limit | Suspicious Threshold | Pathological / Gated | Enforcement Action |
| :--- | :--- | :--- | :--- | :--- |
| **Max Query Length** | <= 500 chars | 501 - 2,048 chars | > 2,048 chars | Reject with 400 Bad Request |
| **Total Query Terms** | <= 20 terms | 21 - 50 terms | > 50 terms | Reject or Truncate with Warning |
| **Boolean Disjunctions (OR)** | <= 6 clauses | 7 - 15 clauses | > 15 clauses | Reject with Complexity Explanation |
| **Boolean Conjunctions (AND)** | <= 10 clauses | 11 - 25 clauses | > 25 clauses | Flag for Review, Throttle Execution |
| **AST Tree Depth** | <= 5 levels | 6 - 10 levels | > 10 levels | Immediate Rejection |
| **Leading Wildcards (`*abc`, `?xyz`)** | 0 allowed | 1 allowed (low confidence) | >= 2 unanchored wildcards | Blocked / Strip Leading Wildcard |
| **Unbounded Regex Clauses** | 0 allowed | Restricted to Whitelist | Complex back-references | Rejected (ReDoS Prevention) |

---

### 3. Implementation in `SearchAbuseDetectionEngine`

The detection engine parses the query into a deterministic score and flags specific violations:

```java
public QuerySecurityValidationResultDto validateQuery(QuerySecurityValidationRequestDto request) {
    List<String> violations = new ArrayList<>();
    int complexityScore = 0;
    
    // 1. Length Check
    if (queryText.length() > config.getMaxQueryLengthChars()) {
        violations.add("Query length (" + queryText.length() + ") exceeds threshold (" + config.getMaxQueryLengthChars() + ")");
        complexityScore += 40;
    }
    
    // 2. Term & Clause Counting
    int termCount = countTerms(queryText);
    if (termCount > config.getMaxQueryTerms()) {
        violations.add("Query term count (" + termCount + ") exceeds threshold (" + config.getMaxQueryTerms() + ")");
        complexityScore += 30;
    }
    
    // 3. Leading Wildcard Detection
    int leadingWildcards = countLeadingWildcards(queryText);
    if (leadingWildcards > config.getMaxLeadingWildcards()) {
        violations.add("Leading wildcard queries are restricted due to Lucene FSA explosion risks");
        complexityScore += 50;
    }
    
    // 4. AST Depth Calculation
    int astDepth = computeAstDepth(queryText);
    if (astDepth > config.getMaxAstDepth()) {
        violations.add("AST nesting depth (" + astDepth + ") exceeds safety threshold (" + config.getMaxAstDepth() + ")");
        complexityScore += 35;
    }
    
    // Deterministic Risk Level Assignment
    SearchAbuseRiskLevel riskLevel = determineRiskLevel(complexityScore, violations.size());
    SearchEnforcementAction recommendedAction = determineAction(riskLevel);
    
    return QuerySecurityValidationResultDto.builder()
        .safe(violations.isEmpty())
        .riskLevel(riskLevel)
        .recommendedAction(recommendedAction)
        .astDepth(astDepth)
        .termCount(termCount)
        .leadingWildcardCount(leadingWildcards)
        .complexityScore(complexityScore)
        .violations(violations)
        .build();
}
```

---

### 4. Safe Query Rewriting & Constructive Guidance

When a legitimate recruiter inadvertently creates an overly complex query (e.g. pasting 40 keywords from a client job spec), HUSP provides **transparent explanation and actionable remediation**:
1. Returns an explicit warning: `Query exceeds maximum clause complexity (found 42 OR terms, limit is 15)`.
2. Provides guidance on grouping skills into canonical taxonomy clusters (implemented via Module 76 Intelligent Query Suggestions and Module 78 Zero-Result Recovery).
3. Offers automatic query normalization: safely removing redundant leading wildcards while preserving term semantics.

