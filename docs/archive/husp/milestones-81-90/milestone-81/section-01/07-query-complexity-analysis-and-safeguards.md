# HUSP Module 81: Query Complexity Analysis and Safeguards

## 1. Complexity Scoring Formula

To protect backend search infrastructure from denial-of-service queries and pathological execution plans, Module 81 calculates a deterministic `ComplexityScore` for incoming search queries:

$$\text{ComplexityScore} = N_{\text{terms}} + (D_{\text{AST}} \times 5) + (N_{\text{wildcards}} \times 10) + (N_{\text{disjunctions}} \times 3)$$

Where:
* $N_{\text{terms}}$: Number of whitespace-separated terms.
* $D_{\text{AST}}$: Maximum nesting depth of Boolean parentheses (`()`, `[]`, `{}`).
* $N_{\text{wildcards}}$: Number of wildcard characters (`*`, `%`, `?`).
* $N_{\text{disjunctions}}$: Number of disjunctive operators (`OR`, `||`).

## 2. Pathological Query Thresholds

A search query is classified as **Pathological** if any of the following boundaries are breached:
1. **AST Depth**: $D_{\text{AST}} > 5$ (default `maxAstDepth`). Excessively nested queries risk stack overflow during Lucene BooleanQuery construction or combinatorial explosion in SQL WHERE clauses.
2. **Term Count**: $N_{\text{terms}} > 30$ (default `maxTerms`). Exceeding term limits triggers unmanageable Boolean disjunctions.
3. **Wildcard Density**: $N_{\text{wildcards}} > 5$ or leading wildcards (e.g. `*developer`, `%engineer`). Leading wildcards prevent B-tree or inverted index prefix scanning, forcing full index traversals.

## 3. Graceful Remediation & Recommendations

When a pathological query is detected:
* The system does not silently fail or crash.
* It returns a structured `QueryComplexityAnalysisDto` containing:
  * `isPathological = true`
  * Actionable warning message (e.g. *"Boolean nesting depth (7) exceeds safe limit (5)."*)
  * `recommendedQuery`: A sanitized, flattened alternative stripped of excessive wildcards and constrained to safe limits.

