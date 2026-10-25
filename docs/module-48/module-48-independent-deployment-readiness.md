# Module 48 — Independent-Deployment Readiness Assessment

**Project:** HirrApp Enterprise Job Management & Recruitment Platform  
**Module:** 48 — Service Data Isolation, Event Consistency & Migration Recovery  

---

## 1. Readiness Assessment Framework

To evaluate whether services are truly independently deployable rather than merely partitioned into code packages, each service was assessed across five strict dimensions:
1. **Build Independence**: Can the service be built and packaged through a dedicated Maven command without requiring the monolith kernel JAR at runtime?
2. **Runtime Independence**: Does the service possess a dedicated entry point (`@SpringBootApplication`), externalized port, and health check endpoints?
3. **Configuration Independence**: Are database URLs, credentials, and connection pools externalized without silent fallback to monolith defaults?
4. **Data Independence**: Does the service possess exclusive single-writer ownership over its tables, with zero cross-service SQL joins or direct repository calls?
5. **Communication Boundary**: Does inter-service communication flow strictly through documented REST APIs, Kafka event contracts, or transactional outbox relays?

---

## 2. Service Evaluation Matrix & Readiness Classification

| Service Name | Primary Port | Build Independence | Runtime Independence | Configuration Isolation | Data Independence | Classification | Evidence & Remarks |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`hyrrapp-gateway`** | `8080` | **VERIFIED** | **VERIFIED** | **VERIFIED** | **VERIFIED** (Stateless) | **VERIFIED INDEPENDENT** | Dedicated Spring Cloud Gateway proxy; zero JPA entities/repositories; independent build in `services/hyrrapp-gateway`. |
| **`hyrrapp-notification-service`** | `8082` | **VERIFIED** | **VERIFIED** | **VERIFIED** | **VERIFIED** | **VERIFIED INDEPENDENT** | Dedicated Maven module, application entry point, externalized `HIRR_NOTIFICATION_DB_*` keys, owns `notification_events` & `webhook_deliveries`. |
| **`hyrrapp-billing-service`** | `8083` | **VERIFIED** | **VERIFIED** | **VERIFIED** | **VERIFIED** | **VERIFIED INDEPENDENT** | Dedicated Maven module, port 8083, externalized `HIRR_BILLING_DB_*` keys, single-writer owner of `billing_plans`, `company_subscriptions`, `billing_invoices`, `payment_records`. |
| **`hyrrapp-jobs-service`** | Transitional | **PARTIAL** | **PARTIAL** | **PARTIAL** | **PARTIAL** | **PARTIALLY VERIFIED** | Owns `job_postings`, `job_form_definitions`, `job_form_versions` in `DatabaseOwnershipRegistry`. Submodule defined in `services/hyrrapp-jobs-service`; extraction ongoing. |
| **`hyrrapp-applications-service`**| Transitional | **PARTIAL** | **PARTIAL** | **PARTIAL** | **PARTIAL** | **PARTIALLY VERIFIED** | Owns `job_applications`, `application_status_history`. Submodule defined in `services/hyrrapp-applications-service`; extraction ongoing. |
| **`hyrrapp-profile-service`** | Transitional | **PARTIAL** | **PARTIAL** | **PARTIAL** | **PARTIAL** | **PARTIALLY VERIFIED** | Owns `user_profiles`, `user_documents`. Submodule defined in `services/hyrrapp-profile-service`; extraction ongoing. |
| **`hyrrapp-company-service`** | Transitional | **PARTIAL** | **PARTIAL** | **PARTIAL** | **PARTIAL** | **PARTIALLY VERIFIED** | Owns `companies`, `company_members`, `company_documents`, `verification_documents`. Submodule defined in `services/hyrrapp-company-service`. |
| **`hyrrapp-core-backend` (Kernel)** | `8081` | **VERIFIED** | **VERIFIED** | **VERIFIED** | **TRANSITIONAL** | **PARTIALLY VERIFIED** | Runs monolithic kernel housing shared database domains awaiting phased extraction. Enforces logical single-writer boundaries via `DatabaseOwnershipRegistry`. |

---

## 3. Classification Definitions & Gap Remediation

- **VERIFIED INDEPENDENT**: The service has independent build files (`pom.xml`), dedicated runtime entry points, dedicated datasources, single-writer data ownership, and contract-based communication.
- **PARTIALLY VERIFIED**: The service has established data ownership boundaries in `DatabaseOwnershipRegistry`, standalone DDL models, and a scaffolding module in `services/`, but full operational separation from the monolith runtime is phased.
- **NOT INDEPENDENT**: Concrete architectural coupling (e.g. cross-domain SQL joins or shared entity models) prevents independent operation.
- **BLOCKED**: Verification cannot safely proceed due to environmental or dependency blockers.

### Transitional Coupling Remediation Plan
1. **Logical to Physical Schema Isolation**: `SchemaIsolationStrategy.generateSchemaCreationDdl()` generates `CREATE SCHEMA IF NOT EXISTS` for all 10 canonical domains, preparing PostgreSQL for multi-schema and multi-database isolation.
2. **Scalar Reference Evolution**: All cross-domain references have been transitioned to scalar IDs, enabling painless network-boundary cuts when submodules are deployed independently.
3. **Transactional Outbox Pre-wiring**: State mutations across Jobs, Applications, and Billing publish domain events to the outbox, enabling asynchronous choreography across decoupled microservices.
