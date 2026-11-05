# PostgreSQL Security Verification

## 1. Relational Database Authority Role
In HUSP, PostgreSQL serves as the **authoritative single source of truth** for all business data:
* User accounts and credentials.
* Company tenant records.
* Job postings and application submissions.
* Candidate profiles, histories, and consent records.
* Search governance configurations and audit logs.

OpenSearch indices are entirely derived from PostgreSQL. Consequently, PostgreSQL security, integrity, and access restrictions are paramount.

## 2. SQL Injection Prevention & Query Construction
* **Parameterized Query Enforcement**:
  * Spring Data JPA and Hibernate ORM handle all repository operations using parameterized prepared statements (`?` / named parameters).
  * Zero raw SQL string concatenation exists in any search repository or database adapter.
  * Inputs containing classic SQL injection payloads (`'; DROP TABLE users; --`, `1=1`, `' OR '1'='1`) are safely escaped and treated strictly as literal string parameters.
* **Database Connection Pooling**:
  * Managed via HikariCP with bounded maximum connection pool size (10 connections per node), preventing connection starvation or runaway query denial-of-service.
* **Credential Isolation**:
  * Database credentials (`SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`) are injected via environment secrets, never hardcoded in source code or properties.

## 3. Verification Evidence
* `SearchSecurityAuditAndComplianceTest.testSqlInjectionSafety` (`TC-58-08`): Passed.
* Verified that all repository queries use JPA criteria or Spring Data `@Query` with parameter bindings.

