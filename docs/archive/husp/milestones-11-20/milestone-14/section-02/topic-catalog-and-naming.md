# Module 14 — Topic Catalog, Naming Conventions, and Domain Ownership

## 1. Governance and Naming Standard
To prevent topic sprawl, uncontrolled schema drift, and accidental data collisions, HUSP establishes a strict topic naming standard:

```
husp.events.<domain_entity>.v<version>[.dlt]
```

* **`husp`**: Global namespace for Hirr Unified Search Platform.
* **`events`**: Channel classification distinguishing streaming change data events from command or query topics.
* **`<domain_entity>`**: Target business aggregate family (`jobs`, `candidates`, `companies`, `content`).
* **`v<version>`**: Explicit major contract version (`v1`, `v2`).
* **`.dlt`**: Optional suffix designating Dead-Letter Topics for unparseable or poison events.

---

## 2. Governed Topic Catalog

The canonical registry is codified in [`HuspKafkaTopicCatalog.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/search/kafka/HuspKafkaTopicCatalog.java):

| Topic Name | DLT Topic Name | Target Index Family | Producer Microservice | Default Partitions | Replication (Prod / Dev) | Data Classification |
| :--- | :--- | :--- | :--- | :---: | :---: | :--- |
| **`husp.events.jobs.v1`** | `husp.events.jobs.v1.dlt` | `hyrrapp_jobs_*` | `hyrrapp-jobs-service` | 3 (dev: 1) | 3 / 1 | Internal Job & Requisition Data |
| **`husp.events.candidates.v1`** | `husp.events.candidates.v1.dlt` | `hyrrapp_candidates_*` | `hyrrapp-identity` / `profile` | 3 (dev: 1) | 3 / 1 | Confidential Candidate Metadata |
| **`husp.events.companies.v1`** | `husp.events.companies.v1.dlt` | `hyrrapp_companies_*` | `hyrrapp-company-service` | 2 (dev: 1) | 3 / 1 | Public & Internal Org Structure |
| **`husp.events.content.v1`** | `husp.events.content.v1.dlt` | `hyrrapp_content_*` | `hyrrapp-governance` / `interview` | 2 (dev: 1) | 3 / 1 | Recruitment Templates & Docs |

---

## 3. Topic Ownership and Responsibilities

### 3.1 Jobs Topic (`husp.events.jobs.v1`)
* **Producer**: `hyrrapp-jobs-service` (`JobSearchOutboxPublisher`).
* **Intended Consumer**: `hyrrapp-search-service` (Search Ingestion Workers, Module 15).
* **Payload Content**: Serialized `JobSearchOutboxEvent` reference payloads (Job ID, Company ID, Title, Department, Employment Type, Status, Version).
* **Ordering Guarantee**: Strict per-job ordering on partition key `tenantId:aggregateId`.
* **Retention**: 7 days (604,800,000 ms) with `cleanup.policy=delete`.

### 3.2 Dead-Letter Topic (`husp.events.jobs.v1.dlt`)
* **Purpose**: Isolates poisoned events, schema-mismatched messages, or records that exceeded the maximum publish retry threshold (5 retries).
* **Retention**: 14 days (1,209,600,000 ms) allowing operations ample window for root-cause analysis and manual replay.
* **Headers Attached**: `X-DLT-Reason`, `X-Original-Topic`, `X-Event-ID`, `X-Tenant-ID`.

---

## 4. Consumer Group Naming Convention (For Module 15)
Downstream consumers must use deterministic consumer group names reflecting the consuming microservice and purpose:
```
husp-search-ingestion-<domain>-v<version>
```
* Example for Jobs Ingestion: `husp-search-ingestion-jobs-v1`

