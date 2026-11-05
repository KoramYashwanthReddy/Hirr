# Module 23 — Test and Verification Report

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 23 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Automated Test Suites Added in Module 23

### 1.1 `UniversalSearchOrchestrationTest` (`7` tests)
- `testNormalizeAllFourDomainsAndSanitizeUntrustedMarkup`: Verifies normalization of `JOB`, `COMPANY`, `CANDIDATE`, and `DOCUMENT` into `UniversalSearchHitDto` with canonical composite IDs (`job:501`, `company:10`, `candidate:77`, `document:42`), safe navigation paths, and complete stripping of `<script>` and HTML tags from untrusted text.
- `testDeterministicBlendingIsIndependentOfDomainExecutionOrder`: Verifies that rank-priority blending (`domainRank ASC`, `domainPriority ASC`, `canonicalId ASC`) produces identical ordering regardless of whether domains execute in `[JOB, COMPANY, CANDIDATE]` or `[CANDIDATE, COMPANY, JOB]` order.
- `testStrictIdentityBasedDeduplication`: Verifies that duplicate `canonicalId` entries (`job:10`) are collapsed to the higher-ranked item while distinct entities with identical titles (`job:10` and `job:11` both titled `"Software Engineer"`) or cross-domain entities sharing a numeric ID (`job:10` and `company:10`) are both preserved.
- `testCrossDomainSharedFieldSorting`: Verifies deterministic cross-domain sorting on `title_asc` and `date_desc`.
- `testPartialFailureIsolationReturnsPartialSuccess`: Verifies that when `JOB` succeeds and `COMPANY` times out in OpenSearch, `DefaultUnifiedSearchExecutionAdapter` returns `executionStatus = PARTIAL_SUCCESS`, `partialResults = true`, `countExact = false`, and accurate `domainOutcomes`.
- `testAllDomainsFailingThrowsUnavailableException`: Verifies that when all requested domains fail, `SearchExecutionUnavailableException` (`HTTP 503`) is thrown.
- `testSecurityAndValidationExceptionsAreNeverSwallowed`: Verifies that `AccessDeniedException` (`HTTP 403`) is never swallowed as a partial result.

### 1.2 `UniversalSearchOrchestrationApiIntegrationTest` (`3` `@SpringBootTest` MockMvc tests)
- `testUniversalMultiDomainSearchBlendsDeterministically`: Verifies `POST /api/v1/search` with `entityTypes: ["company", "job"]` returns `HTTP 200 OK`, `executionStatus = SUCCESS`, `partialResults = false`, and `blendedResults` ordered with `job:701` before `company:801`.
- `testMultiDomainSearchWithUnsupportedLocalDomainReturnsPartialSuccess`: Verifies `POST /api/v1/search` with `entityTypes: ["job", "document"]` under local-projection mode returns `HTTP 200 OK`, `executionStatus = PARTIAL_SUCCESS`, `partialResults = true`, `countExact = false`, `domainOutcomes.job.state = SUCCESS`, and `domainOutcomes.document.state = SKIPPED_UNSUPPORTED`.
- `testDefaultUniversalSearchForRecruiterBlendsThreeDomains`: Verifies default universal search for an authenticated recruiter searches `job`, `company`, and `candidate` and interleaves rank 0 hits in canonical priority order (`job:701`, `company:801`, `candidate:901`).

---

## 2. Full Test Suite Execution Summary

- **`hyrrapp-search-service`:** `299` tests run, `299` passed, `0` failures, `0` errors.
- **`hyrrapp-common`:** `91` tests run, `91` passed, `0` failures.
- **`hyrrapp-jobs-service`:** `43` tests run, `43` passed, `0` failures.
- **Total Workspace Automated Tests:** `433` passing (`0` failures).

