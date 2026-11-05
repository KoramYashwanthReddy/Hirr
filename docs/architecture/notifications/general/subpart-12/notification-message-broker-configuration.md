# HirrApp Notification & Email Microservices — Message Broker Configuration

**Document Reference:** `docs/architecture/notification-message-broker-configuration.md`  
**Module:** Module 09 — Event-Driven Architecture, Message Broker Integration & Event Contract Governance  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Platform Architects, Kafka Administrators, DevOps Engineers  

---

## 1. Broker Topology & Partitioning

HirrApp configures a dedicated topic topology with strict partition keying to guarantee ordered processing per aggregate (e.g. per candidate or per job).

---

## 2. Topic Registry & Partitioning Strategy

| Canonical Topic Name | Primary Event Types | Partition Key | Partition Count | Replication Factor | Retention Window |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp.domain.user-events` | `user.registered`, `user.password_reset` | `userId` | 6 | 3 | 7 days |
| `hyrrapp.domain.job-events` | `job.published`, `job.closed` | `jobId` | 6 | 3 | 7 days |
| `hyrrapp.domain.application-events` | `application.submitted`, `application.status_changed` | `applicationId` | 12 | 3 | 14 days |
| `hyrrapp.domain.interview-events` | `interview.scheduled`, `interview.rescheduled`, `interview.cancelled` | `interviewId` | 6 | 3 | 14 days |
| `hyrrapp.domain.billing-events` | `billing.payment_completed`, `billing.subscription_cancelled` | `companyId` | 6 | 3 | 30 days |
| `hyrrapp.domain.notification-events` | `notification.dispatched`, `email.delivered`, `email.bounced` | `notificationId` | 12 | 3 | 7 days |

---

## 3. Producer & Consumer Configuration Parameters

### 3.1 Producer Settings (`KafkaPlatformProperties`)
- **`acks: all` (`-1`):** Guarantees that publication is confirmed only after all in-sync replicas acknowledge write.
- **`retries: 3`:** Transient network failures are automatically retried before raising a publication exception.
- **`enable.idempotence: true`:** Prevents broker duplicate writes due to producer network timeouts.
- **`compression.type: snappy`:** Lowers bandwidth and broker disk footprint with minimal CPU overhead.
- **`max.block.ms: 5000`:** Bounded to 5 seconds to prevent thread starvation during broker connectivity issues.

### 3.2 Consumer Settings
- **`group.id: hyrrapp-notification-service.domain-event-consumer`:** Dedicated consumer group ensuring load-balanced event processing across notification service pod replicas.
- **`auto.offset.reset: earliest`:** Guarantees no events are lost when a new consumer group is provisioned.
- **`enable.auto.commit: false`:** Offsets are committed only after the notification record is persisted in PostgreSQL.
- **`max.poll.records: 100`:** Bounded batch size preventing long GC pauses or transaction timeouts.

---

## 4. Environment-Specific Broker Settings

- **Local / Test (`test` profile):** In-memory event dispatcher (`EnterpriseEventBus`) and mocked Kafka producers ensure unit and integration tests run deterministically without requiring a live external Kafka broker.
- **Staging & Production (`prod` profile):** Connects to managed Kafka cluster (AWS MSK or Strimzi on Kubernetes) over TLS 1.3 with SASL/SCRAM-SHA-512 authentication. Zero credentials appear in committed YAMLs.

