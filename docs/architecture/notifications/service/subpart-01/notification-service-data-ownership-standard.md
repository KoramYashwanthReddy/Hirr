# HirrApp Microservices Data Ownership & Persistence Standard

## 1. Domain-Driven Data Ownership

In the HirrApp microservices architecture, every database-backed service has **exclusive ownership** over its domain data storage.

### Core Architectural Invariants:
1. **No Shared Databases**: Services never read or write directly into another service's database tables. Cross-service database joins are strictly prohibited.
2. **PostgreSQL on Port 5432**: Production PostgreSQL runs on port `5432` with dedicated databases/schemas per microservice (e.g. `hyrrapp_notification_db`, `hyrrapp_billing_db`).
3. **Database-Free by Default**: Services without persistent domain entities (e.g. `hyrrapp-gateway`, routing proxies, pure stream transformers) must NOT include `spring-boot-starter-data-jpa` or database drivers.
4. **Schema Migrations via Versioned SQL / Flyway**: Hibernate `ddl-auto: update` or `create` is strictly prohibited in production. Schema changes must be applied via explicit, forward-compatible SQL migrations (`V<version>__<description>.sql`).

---

## 2. Persistence Configuration & Connection Pooling

Database-enabled services configure HikariCP connection pooling with bounded sizing:

```yaml
spring:
  datasource:
    url: ${SPRING_DATASOURCE_URL:jdbc:postgresql://localhost:5432/hyrrapp_domain_db}
    username: ${SPRING_DATASOURCE_USERNAME:hyrrapp_user}
    password: ${SPRING_DATASOURCE_PASSWORD:hyrrapp_dev_password}
    driver-class-name: org.postgresql.Driver
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
      idle-timeout: 300000
      connection-timeout: 20000
      max-lifetime: 1200000
  jpa:
    database-platform: org.hibernate.dialect.PostgreSQLDialect
    hibernate:
      ddl-auto: validate
    open-in-view: false
    properties:
      hibernate:
        default_schema: public
        jdbc:
          batch_size: 50
```

Notice: `open-in-view: false` is mandatory to prevent lazy loading queries from executing during Jackson JSON view serialization outside transactional boundaries.

---

## 3. Cross-Domain Data Retrieval

When a service needs information owned by another domain:
- **Synchronous**: Query the owning service's canonical REST API (e.g. `GET /api/v1/...`) via `InternalRestClientFactory` with HMAC signing and circuit breaking.
- **Asynchronous**: Consume domain events emitted by the owning service (e.g. `subscription.tier.changed`) and maintain a local read-model projection.

