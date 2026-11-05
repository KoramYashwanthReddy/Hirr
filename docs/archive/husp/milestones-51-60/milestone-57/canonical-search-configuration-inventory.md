# Module 57 — Canonical Search Configuration Inventory

## 1. Overview
This inventory catalogs the authoritative configuration parameters governing search execution, relevance scoring, capacity limits, and operational feature flags in HUSP.

---

## 2. Parameter Catalog

| Configuration Key | Functional Domain | Data Type | Default Value | Validation Rule | Security Scope |
|---|---|---|---|---|---|
| `search.query.default-page-size` | `QUERY_EXECUTION` | `Integer` | `20` | $1 \le x \le 50$ and $x \le \text{maxPageSize}$ | `PUBLIC` |
| `search.query.max-page-size` | `QUERY_EXECUTION` | `Integer` | `50` | $10 \le x \le 100$ | `PUBLIC` |
| `search.query.max-query-length` | `QUERY_EXECUTION` | `Integer` | `200` | $20 \le x \le 500\text{ characters}$ | `PUBLIC` |
| `search.query.max-result-window` | `QUERY_EXECUTION` | `Integer` | `10000` | Fixed OpenSearch cluster maximum | `PUBLIC` |
| `search.capacity.max-concurrent-searches` | `RELIABILITY_CAPACITY` | `Integer` | `100` | $5 \le x \le 500\text{ permits}$ | `ADMIN_ONLY` |
| `search.reliability.timeout-ms` | `RELIABILITY_CAPACITY` | `Long` | `2000` | $100 \le x \le 30000\text{ ms}$ | `ADMIN_ONLY` |
| `search.reliability.max-retry-attempts` | `RELIABILITY_CAPACITY` | `Integer` | `3` | $0 \le x \le 5\text{ attempts}$ | `ADMIN_ONLY` |
| `search.feature.candidate-ranking-enabled` | `FEATURE_FLAGS` | `Boolean` | `true` | Boolean `true/false` | `ADMIN_ONLY` |
| `search.feature.job-ranking-enabled` | `FEATURE_FLAGS` | `Boolean` | `true` | Boolean `true/false` | `ADMIN_ONLY` |
| `search.feature.cross-domain-diversification`| `FEATURE_FLAGS` | `Boolean` | `true` | Boolean `true/false` | `ADMIN_ONLY` |
| `search.relevance.candidate-weight` | `RELEVANCE_RANKING` | `Double` | `0.40` | Finite, $0.0 \le x \le 10.0$ | `ADMIN_ONLY` |
| `search.relevance.job-weight` | `RELEVANCE_RANKING` | `Double` | `0.50` | Finite, $0.0 \le x \le 10.0$ | `ADMIN_ONLY` |
| `search.relevance.company-weight` | `RELEVANCE_RANKING` | `Double` | `0.35` | Finite, $0.0 \le x \le 10.0$ | `ADMIN_ONLY` |

---

## 3. Secret Protection Guarantee
In compliance with Module 57 Section 3 Rule 12:
- Database credentials (`spring.datasource.password`), OpenSearch connection passwords, and JWT signing keys are managed exclusively via environment variables and secret managers.
- **Zero secrets are present in the search configuration catalog, database configuration records, or administrative API responses.**

