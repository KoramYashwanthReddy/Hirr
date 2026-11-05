# API & Event Integration Inventory
## Public Ingress REST APIs, Internal Service Endpoints, Gateway Routing & Event Bus Architecture

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** MIGRATION-DELIVERABLE-05  
**Status:** Baseline Final  

---

## 1. Gateway Routing & Ingress Taxonomy

All inbound client traffic enters via `hyrrapp-gateway` on port `8080`. The gateway performs reverse proxying based on `services/hyrrapp-gateway/.../GatewayRouteRegistry.java`:

| Route ID | Path Pattern | Current Ingress Target | Target Microservice Owner | Auth Required | Roles Allowed | Rate Tier |
|---|---|---|---|---|---|---|
| `auth` | `/api/auth/**` | `core:8081` | `hyrrapp-identity-service:8081` | False | Open | `auth` |
| `users` | `/api/users/**` | `core:8081` | `hyrrapp-identity-service:8081` | True | All Authenticated | `api` |
| `profile` | `/api/profile/**` | `core:8081` | `hyrrapp-profile-service:8084` | False | Open | `api` |
| `profile-v1` | `/api/v1/profile/**` | `core:8081` | `hyrrapp-profile-service:8084` | False | Open | `api` |
| `company` | `/api/company/**` | `core:8081` | `hyrrapp-company-service:8088` | True | All Authenticated | `api` |
| `verification-v1`| `/api/v1/verification/**`| `core:8081`| `hyrrapp-company-service:8088`| True | `COMPANY_ADMIN`, `COMPANY_OWNER`| `verif_submit`|
| `jobs` | `/api/jobs/**` | `core:8081` | `hyrrapp-job-service:8085` | True | All Authenticated | `api` |
| `jobs-v1` | `/api/v1/jobs/**` | `core:8081` | `hyrrapp-job-service:8085` | True | All Authenticated | `api` |
| `applications` | `/api/applications/**`| `core:8081`| `hyrrapp-application-service:8086`| True | All Authenticated | `api` |
| `applications-v1`| `/api/v1/applications/**`| `core:8081`| `hyrrapp-application-service:8086`| True | All Authenticated | `api` |
| `interviews` | `/api/interviews/**` | `core:8081` | `hyrrapp-interview-service:8089` | True | All Authenticated | `api` |
| `recommendations-v1`| `/api/v1/recommendations/**`| `core:8081`| `hyrrapp-recommendation-service:8087`| True | All Authenticated | `premium_insights`|
| `billing` | `/api/billing/**` | `billing:8083` | `hyrrapp-billing-service:8083` | True | All Authenticated | `api` |
| `billing-v1` | `/api/v1/billing/**` | `billing:8083` | `hyrrapp-billing-service:8083` | True | All Authenticated | `api` |
| `subscription` | `/api/subscription/**` | `billing:8083` | `hyrrapp-billing-service:8083` | True | All Authenticated | `subscription_lifecycle`|
| `notifications`| `/api/notifications/**`| `notification:8082`| `hyrrapp-notification-service:8082`| True| All Authenticated | `api` |
| `notifications-v1`| `/api/v1/notifications/**`| `notification:8082`| `hyrrapp-notification-service:8082`| True| All Authenticated | `api` |
| `superadmin` | `/api/super-admin/**`| `core:8081` | `hyrrapp-governance-service:8091`| True | `ADMIN`, `SUPER_ADMIN` | `api` |
| `search-v1` | `/api/v1/search/**` | `core:8081` | `hyrrapp-search-service:8092` | False | Open | `api` |
| `internal` | `/internal/**` | `local:8080` | Cluster Internal Network | True | `INTERNAL_SERVICE` | `api` |

---

## 2. Distributed Event Backbone & Kafka Topics Catalog

To transition from monolithic in-process Spring events (`modules.eventbus`) to Tier-1 asynchronous event streaming, domain events are cataloged as follows:

| Kafka Topic | Event Type Class | Producer Service | Target Consumers | Guaranteed Delivery Semantics |
|---|---|---|---|---|
| `identity.member.v1` | `MemberRegisteredEvent` | `hyrrapp-identity-service` | `profile-service`, `notification-service`, `governance-service` | At-least-once via Transactional Outbox |
| `profile.updated.v1` | `ProfileUpdatedEvent` | `hyrrapp-profile-service` | `recommendation-service`, `search-service`, `social-service` | At-least-once via Transactional Outbox |
| `company.lifecycle.v1`| `CompanyVerifiedEvent` | `hyrrapp-company-service` | `billing-service`, `job-service`, `notification-service` | At-least-once via Transactional Outbox |
| `jobs.lifecycle.v1` | `JobPostingPublishedEvent`| `hyrrapp-job-service` | `search-service`, `recommendation-service`, `notification-service`| At-least-once via Transactional Outbox |
| `application.pipeline.v1`| `ApplicationSubmittedEvent`| `hyrrapp-application-service`| `notification-service`, `recommendation-service`, `governance-service` | At-least-once via Transactional Outbox |
| `interview.events.v1`| `InterviewScheduledEvent` | `hyrrapp-interview-service` | `notification-service`, `calendar-sync` | At-least-once via Transactional Outbox |
| `billing.events.v1` | `SubscriptionActivatedEvent`| `hyrrapp-billing-service` | `company-service`, `profile-service`, `notification-service` | At-least-once via Transactional Outbox |

---

## 3. Idempotency & Outbox/Inbox Mechanism

- **Transactional Outbox DDL:** Defined in `V63_1__transactional_outbox_and_inbox_hardening.sql`:
  - `outbox_events`: UUID primary key, `aggregate_type`, `aggregate_id`, `event_type`, `topic`, `payload` (JSONB), `headers` (JSONB), `status` (`PENDING`, `PUBLISHED`, `FAILED`), `retry_count`.
  - Worker queries with `SELECT ... FOR UPDATE SKIP LOCKED` on a 250ms polling loop to prevent lock contention.
- **Consumer Inbox DDL:**
  - `consumer_inbox`: `message_id` (VARCHAR 128 PRIMARY KEY), `consumer_group`, `topic`, `processed_at`.
  - Ensures deduplication and guarantees exact-once execution semantics even under network replay.
