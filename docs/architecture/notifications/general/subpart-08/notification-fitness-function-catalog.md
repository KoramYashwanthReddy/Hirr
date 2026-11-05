# Architecture Fitness Function Catalog

## 1. Overview & Execution Architecture

The Architecture Fitness Function Catalog maintains programmatic invariants that safeguard service decoupling, layering boundaries, security perimeters, and reliability constraints. The functions run as part of standard Maven test cycles and CI pull request verification.

---

## 2. Catalog Specifications

| Rule ID | Rule Name | Category | Severity | Automated Detection Method | Failure Action |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **ARCH-DEP-001** | Package Layering & Permitted Dependency Direction | `DEPENDENCY_BOUNDARY` | `CRITICAL` | AST & Source File Regex Walker | Build Break |
| **ARCH-DEP-002** | Prohibited Monolith Package Coupling | `DEPENDENCY_BOUNDARY` | `CRITICAL` | Import scanner against `com.careertrack.*` and `com.hyrrapp.modules.*` | Build Break |
| **ARCH-DEP-003** | Shared Contracts Zero-Persistence Invariant | `DEPENDENCY_BOUNDARY` | `CRITICAL` | Classpath reflection verifying zero `@Entity` / `@Repository` in `hyrrapp-common` | Build Break |
| **ARCH-DATA-001** | Service-Owned Persistence Boundary | `DATA_OWNERSHIP` | `HIGH` | Spring Context bean inspection of `@Repository` visibilities | Alert / Waiver |
| **ARCH-DATA-002** | Database Port & Non-Destructive Invariant | `DATA_OWNERSHIP` | `CRITICAL` | Environment and compose configuration inspection for PostgreSQL 5432 | Build Break |
| **ARCH-SEC-001** | Administrative Security Perimeter Enforcement | `SECURITY_ISOLATION` | `CRITICAL` | Spring Context `@RestController` scan verifying class-level `@PreAuthorize` on admin routes | Build Break |
| **ARCH-SEC-002** | Tenant Isolation & Context Propagation | `SECURITY_ISOLATION` | `HIGH` | Execution context filter verification on repository invocations | Build Break |
| **ARCH-REL-001** | Graceful Degradation & Provider Fallbacks | `RELIABILITY_OBSERVABILITY` | `HIGH` | Client bean timeout configuration check | Warning / Build Break |
| **ARCH-REL-002** | Metric Tag Cardinality Governance | `RELIABILITY_OBSERVABILITY` | `MEDIUM` | MeterRegistry customizer check for high-cardinality tag exclusions | Warning |
| **ARCH-REL-003** | Redis Non-Destructive Invariant | `RELIABILITY_OBSERVABILITY` | `CRITICAL` | Source code AST scan verifying zero `FLUSHALL` / `FLUSHDB` invocations | Build Break |

---

## 3. Evaluation & Reporting Schema

Fitness evaluations emit structured reports following `ArchitectureGovernanceReportDto`:
- `totalRulesEvaluated`: Count of evaluated rules.
- `rulesPassed` / `rulesFailed`: Test outcomes.
- `complianceScorePercent`: Quantitative architectural compliance score (0.0% – 100.0%).
- `governanceStatus`: `PASS`, `WAIVED_PASS`, or `FAIL`.
- `architectureClassification`: `HYBRID_TRANSITIONAL`.
- `violations`: Full array of detected violations with remediation instructions.
- `activeWaivers` / `expiredWaivers`: Registered waiver lifecycle status.

