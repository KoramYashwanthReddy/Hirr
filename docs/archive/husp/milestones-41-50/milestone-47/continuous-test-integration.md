# HUSP Module 47 — Continuous Quality Test Integration

## 1. Executive Summary

This deliverable details the integration of search-quality evaluation tests into existing Maven build profiles, CI pipelines, and local developer workflows.

---

## 2. Test Execution Commands & Workflows

### 2.1 Targeted Quality Evaluation Test Execution
Developers can execute the Module 47 relevance, retrieval, and quality test suites using standard Maven commands:

```bash
# Execute all Module 47 Quality Test Suites
./mvnw.cmd test -f services/pom.xml -pl hyrrapp-search-service "-Dtest=RetrievalCorrectnessAndFilteringQualityTest,SearchRankingQualityAndRegressionTest,AutocompleteAndSuggestionQualityTest,RoleAndTenantQualityVerificationTest"

# Execute pure mathematical IR metrics unit tests
./mvnw.cmd test -f services/pom.xml -pl hyrrapp-search-service "-Dtest=RankingMetricsTest"

# Execute comprehensive Search Service test suite (673 tests)
./mvnw.cmd test -f services/pom.xml -pl hyrrapp-search-service

# Execute frontend regression suite (752 tests)
npm test --prefix frontend -- --watchAll=false
```

---

## 3. Test Suite Categorization & Separation

To keep normal development builds fast and deterministic, tests are separated into two distinct execution tiers:

1. **Fast In-Memory Unit & Metric Tests (< 1 second total runtime)**:
   - `RankingMetricsTest`
   - `EvaluationDatasetTest`
   - `SearchRelevanceRankingEngineTest`
   - Pure POJO tests verifying mathematical correctness, division by zero guards, edge cases, and ranking signal calculations.
2. **Spring Boot Search API & Quality Integration Tests (~15–30 seconds runtime)**:
   - `RetrievalCorrectnessAndFilteringQualityTest`
   - `SearchRankingQualityAndRegressionTest`
   - `AutocompleteAndSuggestionQualityTest`
   - `RoleAndTenantQualityVerificationTest`
   - Runs under `@ActiveProfiles("test")` using MockMvc, JPA repository projections, and in-memory caches. External OpenSearch, Redis, or Kafka infrastructure is not required.

---

## 4. Failure Diagnostics and Error Reporting

When a relevance test fails, the assertion output clearly identifies:
* The failing query ID and query text.
* The expected vs. actual metric value (e.g. `NDCG@3 actual: 0.65, expected: >= 0.70`).
* The ordered result IDs returned vs. the ground-truth judgment.
* Zero sensitive user data or credentials are logged or exposed in test failure stack traces.

