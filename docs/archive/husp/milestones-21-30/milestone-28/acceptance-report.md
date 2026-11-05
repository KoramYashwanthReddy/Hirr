# HUSP Module 28 — Acceptance Report

## Acceptance Matrix (AC-01 through AC-23)

| ID | Criterion | Verification Evidence | Result |
|---|---|---|---|
| **AC-01** | Prerequisite Audit Complete | Modules 01–27 verified; `docs/husp/module-28/prerequisite-audit.md` generated. | PASS |
| **AC-02** | Company Strategy Identity | `CompanyRelevanceRankingStrategy` registers for `SearchEntityType.COMPANY` with `COMPANY_QUERY_RELEVANCE_V1`. | PASS |
| **AC-03** | Document Strategy Identity | `DocumentRelevanceRankingStrategy` registers for `SearchEntityType.DOCUMENT` with `DOCUMENT_QUERY_RELEVANCE_V1`. | PASS |
| **AC-04** | Company Name Match Evaluation | Exact phrase awards $+2.50d$; token matches award $+1.00d$ up to $+2.50d$; synonyms award $+0.75d$. | PASS |
| **AC-05** | Company Industry Alignment | Industry sector token matches award $+1.50d$; synonyms award $+0.75d$; bounded at $+2.25d$. | PASS |
| **AC-06** | Company Location Alignment | Normalized location match awards $+0.50d$. | PASS |
| **AC-07** | Company Description Lexical Match | Public description text match awards $+0.50d$. | PASS |
| **AC-08** | Commercial Neutrality Enforced | `activeJobsCount`, `verified`, and company tier have zero positive score impact. Verified in unit tests. | PASS |
| **AC-09** | Company Lifecycle Status Guard | Non-`ACTIVE` companies receive `null` composite score and `MISSING_OR_UNUSABLE_SCORE` tier. | PASS |
| **AC-10** | Document Title Match Evaluation | Exact phrase awards $+2.50d$; token matches award $+1.00d$ up to $+2.50d$; synonyms award $+0.75d$. | PASS |
| **AC-11** | Document Category Alignment | Category matches award $+1.50d$. Verified for RESUME, OFFER_LETTER, POLICY, etc. | PASS |
| **AC-12** | Document Filename Alignment | Filename token matches award $+1.00d$. | PASS |
| **AC-13** | Strict Tenant Isolation | Documents with tenant mismatch receive `null` composite score and `MISSING_OR_UNUSABLE_SCORE`. | PASS |
| **AC-14** | Candidate Privacy Guard | Candidate IDs, PII, and storage metadata have zero score impact. Verified in unit tests. | PASS |
| **AC-15** | Document Lifecycle Status Guard | Inactive documents (`isActive == false`) receive `null` score and `MISSING_OR_UNUSABLE_SCORE`. | PASS |
| **AC-16** | Safe Score Sanitization | Negative, NaN, infinite, or missing base scores never fabricate numeric composite scores. | PASS |
| **AC-17** | Deterministic Tie-Breaking | Equal composite scores tie-break deterministically using canonical `id ASC`. | PASS |
| **AC-18** | Explicit Sort Preservation | Non-relevance sorts (`active_jobs_desc`, `file_size_desc`, `title_asc`, etc.) bypass re-ranking with `explicitSortPreserved = true`. | PASS |
| **AC-19** | Spring Integration | Strategies wired into `DefaultUnifiedSearchExecutionAdapter` and `SearchRelevanceRankingEngine`. | PASS |
| **AC-20** | Automated Unit Tests | `CompanyRelevanceRankingStrategyTest` (10 tests) and `DocumentRelevanceRankingStrategyTest` (9 tests) pass. | PASS |
| **AC-21** | End-to-End API Integration Tests | `CompanyAndDocumentRankingApiIntegrationTest` (2 tests) pass via MockMvc `POST /api/v1/search`. | PASS |
| **AC-22** | Complete Regression Suite Passing | All 360 search service tests pass with 0 failures and 0 errors. | PASS |
| **AC-23** | Complete Documentation Delivered | All 10 documentation deliverables present under `docs/husp/module-28/`. | PASS |

