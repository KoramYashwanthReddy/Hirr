# Module 21 — Security, Privacy, and Tenant Safeguards

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 21 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Tenant Isolation & Visibility Invariance

- In `OpenSearchMultiFieldQueryBuilder`, all synonym (`Clause D`) and typo-recovery (`Clause E`) clauses are nested inside the `lexicalMatchQuery` (`rootBool.must`), whereas `entityType`, `visibility`, `attributes.status`, and `companyId` (tenant isolation) are enforced in `rootBool.filter` and `rootBool.mustNot`.
- Consequently, **no synonym alternative or typo-recovery candidate can ever match a document outside the caller's authorized tenant (`companyId`), role boundary, or visibility scope**.

---

## 2. DSL Injection & Dictionary Poisoning Prevention

- User queries are normalized by Module 19 and bound solely via typed OpenSearch Java client builders (`MultiMatchQuery`, `TermQuery`, `TermsQuery`).
- `GovernedSynonymDictionary` rejects any rule containing OpenSearch DSL markers (`{`, `}`, `_index`, `_script`, `_source`, `_routing`, `match_all`, `query_string`, `function_score`).

---

## 3. Log & Error Privacy

- `DefaultSearchQueryInterpreter` logs only non-sensitive metadata (`outcome`, `synonymCount`, `typoCandidateCount`) at `DEBUG` level and never logs raw or expanded candidate/document query text at `INFO`/`WARN`/`ERROR`.
- Error responses from `UnifiedSearchExceptionHandler` remain sanitized and never leak internal dictionary state or stack traces.

