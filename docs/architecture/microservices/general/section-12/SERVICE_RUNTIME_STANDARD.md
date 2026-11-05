# HirrApp Service Runtime Standard

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 08 of 50 — Service Runtime Template & Health Contracts  
**Standard Status:** MANDATORY FOR ALL SERVICES  

---

## 1. Scope and Objective

This standard defines the mandatory runtime architecture, configuration properties, entry-point structure, and operational behaviors for all services in the HirrApp microservices ecosystem. Any existing or newly extracted service must conform to these specifications before being approved for staging or production deployment.

---

## 2. Standard Service Architecture

Every independently deployable HirrApp service must adhere to the following architectural conventions:

```mermaid
graph TD
    A[Client Request] --> B[Edge API Gateway :8080]
    B -->|Sanitized Public Traffic| C[Downstream Microservice]
    
    subgraph Microservice Runtime [Spring Boot 4.x / 3.x on Java 21]
        D[CorrelationAndTraceFilter] --> E[InternalServiceSecurityFilter]
        E --> F[Spring MVC Controllers]
        F --> G[Domain Services & Business Logic]
        G --> H[Authoritative JPA / JDBC Persistence]
        
        I[Spring Boot Actuator] --> J[/actuator/health/liveness]
        I --> K[/actuator/health/readiness]
        I --> L[/actuator/metrics]
        I --> M[/actuator/info]
    end
    
    C --> D
```

---

## 3. Mandatory Runtime Conventions

### 3.1 Java & Framework Versions
* **Java Runtime:** Eclipse Temurin / OpenJDK `21` (LTS)
* **Spring Boot:** Version managed via parent POM `hyrrapp-services-aggregator`
* **Build System:** Apache Maven Wrapper (`./mvnw`) with Java 21 compiler release flags

### 3.2 Service Identification & Packaging
* **Artifact Naming:** `hyrrapp-<domain>-service` (e.g., `hyrrapp-billing-service`)
* **Base Package:** `com.hyrrapp.<domain>`
* **Service Name Property:** `spring.application.name=hyrrapp-<domain>-service`
* **Local Service Identifier:** `hyrrapp.services.local-service-name=hyrrapp-<domain>-service`

### 3.3 Port Allocation Standards
| Service Name | Default Port | Environment Variable Override |
| :--- | :---: | :--- |
| `hyrrapp-gateway` | `8080` | `${GATEWAY_PORT:8080}` |
| `hyrrapp-monolith` | `8080` / `8081` | `${SERVER_PORT:8080}` |
| `hyrrapp-notification-service` | `8082` | `${NOTIFICATION_SERVICE_PORT:8082}` |
| `hyrrapp-billing-service` | `8083` | `${BILLING_SERVICE_PORT:8083}` |
| Future Target Services | `8084`–`8099` | `${<SERVICE>_SERVICE_PORT:<PORT>}` |

---

## 4. Standard Base Configuration Manifest (`application.yaml`)

Every service must include a base `application.yaml` with the following foundation:

```yaml
server:
  port: ${SERVICE_PORT:8080}
  shutdown: graceful

spring:
  application:
    name: hyrrapp-<domain>-service
  lifecycle:
    timeout-per-shutdown-phase: 30s
  datasource:
    url: ${SPRING_DATASOURCE_URL:jdbc:h2:mem:<domain>_db;DB_CLOSE_DELAY=-1;MODE=PostgreSQL}
    username: ${SPRING_DATASOURCE_USERNAME:sa}
    password: ${SPRING_DATASOURCE_PASSWORD:}
    driver-class-name: ${SPRING_DATASOURCE_DRIVER:org.h2.Driver}
  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false
    open-in-view: false

management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
  endpoint:
    health:
      show-details: always
      probes:
        enabled: true
      group:
        liveness:
          include: livenessState
        readiness:
          include: readinessState,db

hyrrapp:
  services:
    local-service-name: hirrapp-<domain>-service
    internal-service-key: ${INTERNAL_SERVICE_KEY:internal-service-secret-key-min-32-chars-long}
    default-connect-timeout-ms: 3000
    default-read-timeout-ms: 5000
```

---

## 5. Standard Production Manifest (`application-prod.yaml`)

Production manifests enforce strict environment variable injection, database validation, and security sanitization:

```yaml
spring:
  config:
    activate:
      on-profile: prod
  datasource:
    url: ${SPRING_DATASOURCE_URL}
    username: ${SPRING_DATASOURCE_USERNAME}
    password: ${SPRING_DATASOURCE_PASSWORD}
    driver-class-name: org.postgresql.Driver
  jpa:
    hibernate:
      ddl-auto: validate
    show-sql: false
  sql:
    init:
      mode: never

management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics
  endpoint:
    health:
      show-details: when_authorized
      roles: "ADMIN,SUPER_ADMIN"
      group:
        liveness:
          include: livenessState
        readiness:
          include: readinessState,db
      probes:
        enabled: true

hyrrapp:
  services:
    internal-service-key: ${INTERNAL_SERVICE_KEY}
```

---

## 6. Standard Entry Point Class

All services must use a standard Spring Boot application runner pattern:

```java
package com.hyrrapp.<domain>;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@ConfigurationPropertiesScan
@ComponentScan(basePackages = {"com.hyrrapp.<domain>", "com.hyrrapp.common"})
public class DomainServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DomainServiceApplication.class, args);
    }
}
```

---

## 7. Container Signal & Process Lifecycle Standard

1. **Signal Handling:** Containers run Spring Boot as PID 1 (or via dumb-init) to ensure `SIGTERM` signals reach the JVM.
2. **Phase 1 — Ingress Stop:** Load balancers mark the pod unready via `/actuator/health/readiness`. No new external traffic is dispatched to the instance.
3. **Phase 2 — Active Request Completion:** `server.shutdown: graceful` gives existing in-flight HTTP requests up to 30 seconds to finish.
4. **Phase 3 — Database Connection Pool Drain:** HikariCP closes idle connections and flushes remaining transactions.
5. **Phase 4 — JVM Termination:** Process exits with code `0`.
