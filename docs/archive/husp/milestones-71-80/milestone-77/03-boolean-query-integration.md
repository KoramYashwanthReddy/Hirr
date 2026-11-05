# HUSP Module 77 — Boolean Query Integration

## Boolean AST Integration and Strict NOT Exclusion Filtering

### 1. The Critical Boolean Invariant

In standard full-text search systems, naive highlighters often highlight all tokens present in the user query string, regardless of Boolean semantics. In recruitment workflows, this creates disastrous user confusion:
- If a recruiter searches `Java NOT Python`, highlighting occurrences of "Python" in a candidate's profile would mislead the recruiter into believing the candidate matched *because* of Python, or that the exclusion failed.
- In HUSP, **Module 61 (Deterministic Boolean Query Parser)** and **Module 77** establish an unbreakable invariant:
  > **MANDATORY INVARIANT**: Terms participating in negative constraints (`NOT term`, `AND NOT term`, `-term`) must **NEVER** be highlighted as positive evidence or positive matches.

---

### 2. Implementation Mechanics

`DeterministicQueryTermExtractor` identifies negative constraints using the regex pattern:
```regex
(?i)(?:\bNOT\b|\s-\s*)\s*"?([a-zA-Z0-9_#+.-]+)"?
```
1. **Extraction of Excluded Terms**:
   Every operand following `NOT` or `-` is placed into an `excludedTerms` set (normalized to lowercase).
2. **Purging from Query Residue**:
   The entire negative clause is removed from the query text before positive tokenization begins.
3. **Double Verification Against Dictionary / Keyword Matches**:
   Even if an excluded term is a valid dictionary entry (e.g. `Python` in `CanonicalSkillDictionary`), the extractor actively filters it out of positive match candidates:
   ```java
   if (!excludedTerms.contains(termLower) && !STOP_WORDS.contains(termLower)) {
       positiveKeywords.add(term);
   }
   ```
4. **Segment Marking Invariant**:
   In `SearchResultSnippetDto.segments`, any word matching an excluded term is output with `matched: false`, `matchType: null`. In the rendered HTML, no `<mark>` tag wraps any excluded term.

---

### 3. Boolean Operator Handling

Boolean logical operators (`AND`, `OR`, `NOT`) are structural tokens of the query syntax, not content terms:
- `AND` and `OR` are stripped and never highlighted as keywords in candidate summaries or descriptions.
- Grouping parentheses `(` and `)` are disregarded during term extraction.
- Positive terms conjoined by `AND` (e.g., `Java AND Kubernetes`) are extracted as independent positive terms; if a candidate possesses both, both are highlighted with equal semantic weight.

