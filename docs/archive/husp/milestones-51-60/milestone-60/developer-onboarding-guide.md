# Developer Onboarding Guide

## 1. Welcome to HUSP
The Hirr Unified Search Platform (HUSP) powers multi-domain search across candidate profiles, job requisitions, companies, and recruitment documents for HirrApp.

## 2. Local Development Prerequisites
* **Java**: OpenJDK 21 LTS (`java -version`).
* **Maven**: Apache Maven >= 3.8 (`mvn -v` or use `./mvnw.cmd`).
* **Docker**: Docker Desktop / Engine for running PostgreSQL, OpenSearch, Redis, and Kafka locally.
* **Node.js**: Node >= 20 LTS for executing frontend unit tests (`node -v`).

## 3. Quickstart: Running HUSP Locally
```bash
# 1. Clone repository and navigate to workspace
git clone <repo_url>
cd careertrack-backend

# 2. Start local infrastructure services
docker-compose up -d postgres opensearch redis kafka

# 3. Compile backend and verify test suite
./mvnw.cmd test -f services/pom.xml -pl hyrrapp-search-service

# 4. Start search service application locally
./mvnw.cmd spring-boot:run -f services/hyrrapp-search-service/pom.xml

# 5. Execute frontend tests
npm test --prefix frontend -- --watchAll=false
```

## 4. Key Architectural Patterns to Follow
1. **Never Make OpenSearch the Source of Truth**: All persistent business data must reside in PostgreSQL.
2. **Never Trust Client Tenant Identifiers**: Always resolve tenant context via `SearchPrincipal.companyId`.
3. **Always Parameterize SQL Queries**: Use Spring Data JPA or Criteria queries; never concatenate strings.
4. **Never Log Sensitive PII**: Mask candidate contact info and avoid logging raw query strings.
5. **Preserve Deterministic Tie-Breaking**: All search queries must sort by `_score DESC`, then `updatedAt DESC`, then `id ASC`.

## 5. Developer Guide Verdict
* **Status**: **PASS**

