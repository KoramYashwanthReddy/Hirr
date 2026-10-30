# HirrApp Module 44: Build Architecture & Application Inventory

## 1. Executive Summary & True Architecture Discovery

An empirical audit of the HirrApp repository confirms a dual build topology:

1. **Primary Production Deployment Unit (Modular Monolith):**
   - **Root Build File:** `pom.xml` (version `0.0.1-SNAPSHOT`).
   - **Artifact:** `target/hyrrapp.jar` (Executable Spring Boot Fat JAR, ~95.8 MB).
   - **Application Entry Point:** `com.hyrrapp.HyrrAppApplication`.
   - **Architecture:** Modular monolith housing the primary recruitment domain, ATS pipeline, dynamic job forms, applicant evaluations, transactional outbox, and static web frontend (`src/main/resources/static/`).
   - **Status:** **Independently Buildable & Production Deployable.**

2. **Extracted Microservices Tree (Aggregator Reactor):**
   - **Aggregator Build File:** `services/pom.xml` (parent reactor managing 15 submodules).
   - **Shared Common Library:** `services/hyrrapp-common/pom.xml` (`com.hyrrapp.services:hyrrapp-common:0.0.1-SNAPSHOT`).
   - **Extracted Candidate Services:** 14 service modules (including `hyrrapp-applications-service` on port 8094, `hyrrapp-jobs-service` on port 8093, `hyrrapp-interview-service` on port 8089, `hyrrapp-gateway` on port 8080, `hyrrapp-billing-service` on port 8083, `hyrrapp-notification-service` on port 8082).
   - **Status:** **Independently Buildable into Standalone Fat JARs; Deployment Requires Coordination Due to Shared Database Ownership.**

---

## 2. Complete Build & Application Inventory

| Component Name | Source Location | Build Configuration | Tested Build Command | Generated Artifact | Runtime Entry Point | Database Dependencies | Independent Deployment Status |
|---|---|---|---|---|---|---|---|
| **HirrApp Monolith Kernel** | `.` (Root) | `pom.xml` | `mvn package -DskipTests` | `target/hyrrapp.jar` (95.8 MB) | `com.hyrrapp.HyrrAppApplication` | PostgreSQL 16 (shared `HyrrApp` db, 109 schema migrations) | **PASS (Autonomous)** |
| **HirrApp Common Library** | `services/hyrrapp-common` | `services/hyrrapp-common/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common package` | `target/hyrrapp-common-0.0.1-SNAPSHOT.jar` (1.4 MB) | N/A (Shared Library) | None | **N/A (Library)** |
| **Applications Service** | `services/hyrrapp-applications-service` | `services/hyrrapp-applications-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-applications-service -am package` | `target/hyrrapp-applications-service-0.0.1-SNAPSHOT.jar` (48 MB) | `com.hyrrapp.applications.ApplicationsServiceApplication` | PostgreSQL (`job_applications`, `job_postings`, `users`) | **PARTIAL (Coordinated)** |
| **Jobs Service** | `services/hyrrapp-jobs-service` | `services/hyrrapp-jobs-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-jobs-service -am package` | `target/hyrrapp-jobs-service-0.0.1-SNAPSHOT.jar` (49 MB) | `com.hyrrapp.jobs.JobsServiceApplication` | PostgreSQL (`job_postings`, `companies`) | **PARTIAL (Coordinated)** |
| **Interview Service** | `services/hyrrapp-interview-service` | `services/hyrrapp-interview-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-interview-service -am package` | `target/hyrrapp-interview-service-0.0.1-SNAPSHOT.jar` | `com.hyrrapp.interview.InterviewServiceApplication` | PostgreSQL (`interviews`, `evaluations`) | **PARTIAL (Coordinated)** |
| **Notification Service** | `services/hyrrapp-notification-service` | `services/hyrrapp-notification-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-notification-service -am package` | `target/hyrrapp-notification-service-0.0.1-SNAPSHOT.jar` | `com.hyrrapp.notification.NotificationServiceApplication` | PostgreSQL (`notifications`, `inbox`) | **PASS (Decoupled)** |
| **Billing Service** | `services/hyrrapp-billing-service` | `services/hyrrapp-billing-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-billing-service -am package` | `target/hyrrapp-billing-service-0.0.1-SNAPSHOT.jar` | `com.hyrrapp.billing.BillingServiceApplication` | PostgreSQL (`billing_invoices`, `subscriptions`) | **PASS (Decoupled)** |
| **API Gateway** | `services/hyrrapp-gateway` | `services/hyrrapp-gateway/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-gateway -am package` | `target/hyrrapp-gateway-0.0.1-SNAPSHOT.jar` | `com.hyrrapp.gateway.GatewayServiceApplication` | None (Stateless Reverse Proxy) | **PASS (Autonomous)** |
| **Identity Service** | `services/hyrrapp-identity-service` | `services/hyrrapp-identity-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-identity-service -am package` | `target/hyrrapp-identity-service-0.0.1-SNAPSHOT.jar` | `com.hyrrapp.identity.IdentityServiceApplication` | PostgreSQL (`users`, `roles`, `tokens`) | **PARTIAL (Coordinated)** |
| **Profile Service** | `services/hyrrapp-profile-service` | `services/hyrrapp-profile-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-profile-service -am package` | `target/hyrrapp-profile-service-0.0.1-SNAPSHOT.jar` | `com.hyrrapp.profile.ProfileServiceApplication` | PostgreSQL (`candidate_profiles`) | **PARTIAL (Coordinated)** |
| **Company Service** | `services/hyrrapp-company-service` | `services/hyrrapp-company-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-company-service -am package` | `target/hyrrapp-company-service-0.0.1-SNAPSHOT.jar` | `com.hyrrapp.company.CompanyServiceApplication` | PostgreSQL (`companies`, `members`) | **PARTIAL (Coordinated)** |
| **Search Service** | `services/hyrrapp-search-service` | `services/hyrrapp-search-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-search-service -am package` | `target/hyrrapp-search-service-0.0.1-SNAPSHOT.jar` | `com.hyrrapp.search.SearchServiceApplication` | Elasticsearch / OpenSearch | **PARTIAL (Coordinated)** |
| **Governance Service** | `services/hyrrapp-governance-service` | `services/hyrrapp-governance-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-governance-service -am package` | `target/hyrrapp-governance-service-0.0.1-SNAPSHOT.jar` | `com.hyrrapp.governance.GovernanceServiceApplication` | PostgreSQL (`audit_logs`) | **PARTIAL (Coordinated)** |
| **Messaging Service** | `services/hyrrapp-messaging-service` | `services/hyrrapp-messaging-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-messaging-service -am package` | `target/hyrrapp-messaging-service-0.0.1-SNAPSHOT.jar` | `com.hyrrapp.messaging.MessagingServiceApplication` | PostgreSQL / WebSocket broker | **PARTIAL (Coordinated)** |
| **Recommendation Service** | `services/hyrrapp-recommendation-service` | `services/hyrrapp-recommendation-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-recommendation-service -am package` | `target/hyrrapp-recommendation-service-0.0.1-SNAPSHOT.jar` | `com.hyrrapp.recommendation.RecommendationServiceApplication` | PostgreSQL (`match_scores`) | **PARTIAL (Coordinated)** |
| **Social Service** | `services/hyrrapp-social-service` | `services/hyrrapp-social-service/pom.xml` | `mvn -f services/pom.xml -pl hyrrapp-common,hyrrapp-social-service -am package` | `target/hyrrapp-social-service-0.0.1-SNAPSHOT.jar` | `com.hyrrapp.social.SocialServiceApplication` | PostgreSQL (`connections`, `posts`) | **PARTIAL (Coordinated)** |

---

## 3. Build & Packaging Key Findings

1. **Root Build Reproducibility:** Root `mvn package -DskipTests` produces the complete, fully functional enterprise application `target/hyrrapp.jar` including all HTML/CSS/JS assets, database migrations, and recruitment domain features.
2. **Reactor Validation:** The microservices aggregator (`services/pom.xml`) compiles cleanly and allows building individual services using Maven's `-pl` (project list) and `-am` (also make dependencies) flags without building the entire reactor.
3. **Artifact Traceability:** The CycloneDX Maven plugin (`cyclonedx-maven-plugin:2.9.1`) automatically produces a Software Bill of Materials (SBOM) v1.6 in JSON format (`META-INF/sbom/application.cdx.json`) for every build.

