# Module 21 — Typographical Recovery Design

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 21 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Conservative Edit-Distance Algorithm

`TypoRecoveryEngine` implements Optimal String Alignment (Damerau-Levenshtein distance supporting character insertion, deletion, substitution, and adjacent transposition) against a curated recruitment and engineering vocabulary (`CANONICAL_DOMAIN_VOCABULARY`):
- **Minimum Token Length:** Tokens shorter than `minTypoTokenLength` (default `5`, hard floor `4`) are never eligible for typo rewriting.
- **First-Character Anchor:** The candidate vocabulary word must share the same first character (`token.charAt(0) == target.charAt(0)`).
- **Length-Scaled Edit Distance:**
  - Token length `5..7`: Maximum edit distance `1`.
  - Token length `>= 8`: Maximum edit distance `2` (bounded by `maxEditDistance`).
- **Known-Word Bypass:** If a query token already exists in `CANONICAL_DOMAIN_VOCABULARY` (e.g., `"kubernetes"`, `"developer"`), zero typo candidates are generated for that token.

---

## 2. Strictly Protected Short & Technical Tokens

The following tokens are explicitly protected in `TypoRecoveryEngine.PROTECTED_EXACT_TOKENS` and via non-letter character checks:
- **Short Programming & Domain Terms:** `c`, `go`, `r`, `js`, `ts`, `ai`, `ml`, `ui`, `ux`, `qa`, `hr`, `it`, `db`, `os`, `ci`, `cd`, `vp`, `pm`, `ba`, `bi`, `aws`, `gcp`, `sql`, `api`, `sdk`, `jwt`, `sre`, `ios`, `css`, `xml`, `php`, `lua`, `git`, `vue`, `java`, `rust`, `ruby`, `perl`, `bash`, `html`, `json`, `yaml`.
- **Punctuation & Alphanumeric Technical Tokens:** `c++`, `c#`, `f#`, `.net`, `node.js`, `ci/cd`, `k8s`.

---

## 3. Bounded Candidate Generation

- At most `hyrrapp.search.interpretation.max-typo-candidates` (default `3`) typo recovery candidates are produced per query.
- Typo recovery is never applied recursively to synonym alternatives.

