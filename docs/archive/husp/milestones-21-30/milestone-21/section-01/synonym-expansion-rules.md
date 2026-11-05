# Module 21 — Synonym Expansion Rules

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 21 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Whole-Term & Phrase Boundary Matching

`GovernedSynonymDictionary` matches canonical and alternative terms strictly on whole-token boundaries (`idx == 0 || charAt(idx - 1) == ' '` and `endIdx == length || charAt(endIdx) == ' '`):
- Searching `"senior software developer"` matches `"software developer"` (`SYN-JOB-001`) and expands to `"senior software engineer"`.
- Substring collisions inside longer words are never expanded.

---

## 2. Directional vs. Bidirectional Semantics

- **`BIDIRECTIONAL`:**
  - If the query contains the `canonicalTerm`, it expands to each configured alternative.
  - If the query contains one of the `alternatives`, it expands to the `canonicalTerm` and any sibling alternatives.
  - Example: `"java resume"` -> `["java cv", "java curriculum vitae"]`; `"java cv"` -> `["java resume", "java curriculum vitae"]`.
- **`DIRECTIONAL`:**
  - Expands only when the query contains `canonicalTerm`.
  - Example (`SYN-TECH-007`): `"k8s architect"` expands to `["kubernetes architect"]`, whereas `"kubernetes architect"` does not expand to `"k8s architect"`.

---

## 3. Non-Recursive Single-Pass Guarantee

- Every rule in `GovernedSynonymDictionary.expand(...)` is evaluated strictly against `normalizedQuery.getNormalizedMatchingQuery()` (the caller's original normalized query).
- Generated alternatives are **never** fed back into the synonym matcher for a second pass, eliminating transitive synonym chains (`A -> B -> C`) and infinite loops (`A <-> B`).
- Total generated alternatives are capped at `hyrrapp.search.interpretation.max-synonym-alternatives` (default `4`).

