# Notification & Email Microservices — Timeout & Operation Deadline Matrix

## 1. Overview
In a distributed microservice topology, unbounded connection and read timeouts are the leading cause of thread starvation, cascading pool exhaustion, and catastrophic cluster failure.

This document formalizes the authoritative **Timeout and Operation Deadline Matrix** for the `hyrrapp-notification-service` and all integrating components.

---

## 2. Timeout Matrix by Interaction Path

| Interaction Path | Target Dependency | Protocol / Driver | Connect Timeout | Read / Socket Timeout | Overall Deadline Budget | Fallback / Failure Behavior |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Gateway -> Notification** | `hyrrapp-notification-service` | HTTP/1.1 REST | 1,000 ms | 3,000 ms | 4,500 ms | Fast-fail 504 Gateway Timeout or Circuit Breaker fallback |
| **Notification -> Database** | PostgreSQL (`notification_db`) | JDBC (HikariCP) | 2,000 ms (`connectionTimeout`) | 3,000 ms (`statement_timeout`) | 5,000 ms | Release connection, rollback tx, log sanitized SQL error |
| **Notification -> Redis** | Redis (Cluster/Standalone) | RESP / Jedis / Lettuce | 500 ms | 1,500 ms | 2,000 ms | Bypass cache on read (degraded read), fail-closed on rate limit |
| **Notification -> SMTP Relay** | External SMTP (Amazon SES / SendGrid) | SMTP / TLS (Port 587) | 3,000 ms (`mail.smtp.connectiontimeout`) | 5,000 ms (`mail.smtp.timeout`) | 10,000 ms | Mark delivery `FAILED_RETRYABLE`, schedule exponential retry |
| **Notification -> Webhook Target** | Third-party HTTPS endpoints | HTTPS REST | 2,000 ms | 4,000 ms | 6,000 ms | Record failed delivery event, record status code in audit log |
| **Internal REST Client** | Core Monolith / Microservices | HTTP via `ResilientInternalExecutor` | 2,000 ms (`defaultConnectTimeoutMs`) | 4,000 ms (`defaultReadTimeoutMs`) | 6,000 ms (`maxOperationDuration`) | `InternalServiceException` or registered fallback supplier |
| **Event Consumer** | Kafka / RabbitMQ / SQS Listener | AMQP / Kafka Protocol | N/A (Persistent TCP) | 15,000 ms (Message processing) | 30,000 ms (Ack deadline) | Dead-letter queue routing (`dlq`) after max retries |

---

## 3. Configuration & Enforcement Details

### 3.1 Spring Boot HikariCP Pool Configuration
```properties
spring.datasource.hikari.connection-timeout=2000
spring.datasource.hikari.maximum-pool-size=20
spring.datasource.hikari.minimum-idle=5
spring.datasource.hikari.idle-timeout=300000
spring.datasource.hikari.max-lifetime=1800000
spring.datasource.hikari.data-source-properties.statement_timeout=3000
```

### 3.2 JavaMail Sender Bounded Configuration
In `com.hyrrapp.notification.config.NotificationEmailProperties`:
```properties
spring.mail.properties.mail.smtp.connectiontimeout=3000
spring.mail.properties.mail.smtp.timeout=5000
spring.mail.properties.mail.smtp.writetimeout=5000
```

### 3.3 HTTP Client Timeout Validation
Enforced via `InternalServiceProperties.validateConfiguration()`:
```java
if (defaultConnectTimeoutMs <= 0) {
    throw new IllegalStateException("defaultConnectTimeoutMs must be positive: " + defaultConnectTimeoutMs);
}
if (defaultReadTimeoutMs <= 0) {
    throw new IllegalStateException("defaultReadTimeoutMs must be positive: " + defaultReadTimeoutMs);
}
```

### 3.4 Deadline Budgeting in `RetryPolicy`
Before attempting retry attempt $N$, the remaining budget is checked against the computed backoff:
$$\text{remainingBudget} = \text{maxOperationDuration} - (\text{currentTime} - \text{startTime})$$
If $\text{backoffDuration} > \text{remainingBudget}$, the retry loop is aborted immediately with `WARN: Operation deadline exceeded. Halting retries.`, preventing pointless downstream socket connection attempts when the caller will have already aborted.

