# HUSP Module 32 — Matching and Ordering Policy

## 1. Match Quality Classification
The engine inspects primary labels (e.g. Job Title, Company Name, Candidate Full Name, Document Title) and secondary labels (e.g. Company Name, Industry, Headline, Category) against the normalized query using deterministic classification rules:

1. **`EXACT_PREFIX` (Highest Priority)**:
   - Evaluated when `label.toLowerCase().startsWith(normalizedQuery)`.
   - Score formula: $\text{baseScore} + 30.0 + \frac{10.0}{\max(1, \text{label.length})}$.
   - Ensures exact start-of-title matches rank highest, with shorter titles given a precision bonus.

2. **`TOKEN_PREFIX` (Medium Priority)**:
   - Evaluated when any individual token (delimited by spaces, dashes, hyphens, or slashes) in the primary label starts with `normalizedQuery`.
   - Score formula: $\text{baseScore} + 20.0 + \frac{5.0}{\max(1, \text{label.length})}$.
   - Example: Typing `"Arch"` matches `"Lead Software Architect"` on token `"Architect"`.

3. **`PARTIAL_MATCH` (Base Priority)**:
   - Evaluated when the query appears as an interior substring of the primary label or matches the secondary subtitle.
   - Base bonus: $+10.0$.
   - Secondary label prefix bonus: $+5.0$ if `secondaryLabel.toLowerCase().startsWith(normalizedQuery)`.

## 2. Multi-Tier Deterministic Ordering (Tie-Breaking)
Suggestions from all authorized domains are pooled and sorted deterministically using a multi-key comparator:

```java
Comparator.comparingDouble((AutocompleteSuggestionDto s) -> s.getScore() != null ? s.getScore() : 0.0d).reversed()
    .thenComparingInt(s -> domainPriority(s.getDomain()))
    .thenComparing(s -> s.getLabel() != null ? s.getLabel().toLowerCase(Locale.ROOT) : "")
    .thenComparing(s -> s.getCanonicalId() != null ? s.getCanonicalId() : "");
```

### Domain Priority Order:
1. `JOB` (Priority 1) — Direct employment opportunities
2. `COMPANY` (Priority 2) — Verified hiring organizations
3. `CANDIDATE` (Priority 3) — Authorized talent and candidate profiles
4. `DOCUMENT` (Priority 4) — Tenant-scoped recruitment policies and notes
5. `RECRUITMENT_CONTENT` (Priority 5) — Generic hiring content and templates

Tie-breaking ensures identical query inputs produce identical, reproducible suggestion sequences with zero nondeterministic jitter.

