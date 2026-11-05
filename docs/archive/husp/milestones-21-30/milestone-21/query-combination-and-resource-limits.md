# Module 21 — Query Combination and Resource Limits

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 21 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Original-First Weighted Combination (`OpenSearchMultiFieldQueryBuilder`)

In `OpenSearchMultiFieldQueryBuilder.buildMultiFieldLexicalQuery(...)`, the lexical `BoolQuery` (`minimum_should_match: "1"`) combines five structured clause groups:
1. **Clause A — Original Normalized Query (`1.0x` boost):** `multi_match` (`best_fields`) across all approved analyzed text fields for the target entity type.
2. **Clause B — ASCII-Folded Query (`1.0x` boost):** `multi_match` when Latin diacritics were folded by Module 19.
3. **Clause C — Normalized Keyword & `.raw` Subfields (`field.boost`):** Exact token/phrase matching on normalized `keyword` and `.raw` fields.
4. **Clause D — Governed Synonym Alternatives (`0.75x` boost):** `multi_match` across analyzed text fields (`boost = 0.75f`) and `term` queries on normalized keyword fields (`boost = field.boost * 0.75f`).
5. **Clause E — Typographical Recovery Candidates (`0.60x` boost):** `multi_match` across analyzed text fields (`boost = 0.60f`) and `term` queries on normalized keyword fields (`boost = field.boost * 0.60f`).

Because the original normalized query carries full weight (`1.0x`) while synonym alternatives (`0.75x`) and typo recovery candidates (`0.60x`) carry strictly lower weights, exact matches on the caller's original terms always outrank synonym or typo-recovered matches.

---

## 2. Bounded Resource & Clause Limits

| Parameter | Configuration Property | Default | Enforcement |
| :--- | :--- | :--- | :--- |
| Max Synonym Alternatives per Query | `hyrrapp.search.interpretation.max-synonym-alternatives` | `4` | Enforced in `GovernedSynonymDictionary.expand(...)` |
| Max Alternatives per Synonym Rule | Hard cap in `GovernedSynonymDictionary` | `8` | Enforced during `loadRules(...)` |
| Max Typo Candidates per Query | `hyrrapp.search.interpretation.max-typo-candidates` | `3` | Enforced in `TypoRecoveryEngine.recoverTypos(...)` |
| Min Token Length for Typo Recovery | `hyrrapp.search.interpretation.min-typo-token-length` | `5` (floor `4`) | Enforced in `TypoRecoveryEngine.isEligibleForTypoRecovery(...)` |
| Max Edit Distance | `hyrrapp.search.interpretation.max-edit-distance` | `2` (`1` for len `5..7`) | Enforced in `TypoRecoveryEngine.recoverTypos(...)` |
| Single OpenSearch Request per Entity Type | `OpenSearchMultiFieldQueryBuilder` | `1` request | Synonyms and typos are combined into the single `BoolQuery` (zero extra network round-trips) |

