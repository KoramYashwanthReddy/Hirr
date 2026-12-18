# Services Reactor (`services/`)

`services/pom.xml` defines an optional 15-module Maven aggregator alongside the core monolith. Database schema ownership is governed by `services/DATABASE_MIGRATION_GOVERNANCE.md`.

| Module | Artifact | Role |
| --- | --- | --- |
| `hyrrapp-common` | Library JAR | Shared canonical API contracts, correlation context, MFA, and security primitives |
| `hyrrapp-gateway` | Spring Boot Service | API gateway routing and edge header sanitization |
| `hyrrapp-identity-service` | Spring Boot Service | Authentication, identity, and MFA factor management |
| `hyrrapp-profile-service` | Spring Boot Service | Candidate & user profile domain |
| `hyrrapp-company-service` | Spring Boot Service | Company profiles, memberships, and workspaces |
| `hyrrapp-jobs-service` | Spring Boot Service | Job postings and lifecycle |
| `hyrrapp-applications-service` | Spring Boot Service | Job applications and submission workflows |
| `hyrrapp-interview-service` | Spring Boot Service | Interview scheduling and evaluation |
| `hyrrapp-search-service` | Spring Boot Service | Job/candidate search indexing & queries (OpenSearch) |
| `hyrrapp-recommendation-service` | Spring Boot Service | Candidate/job matching and recommendations |
| `hyrrapp-messaging-service` | Spring Boot Service | Direct messaging and threads |
| `hyrrapp-notification-service` | Spring Boot Service | Email/push/in-app notification delivery (includes `deploy/k8s/services/notification/` & Flyway `db/migration/`) |
| `hyrrapp-billing-service` | Spring Boot Service | Subscriptions, entitlements, and invoicing |
| `hyrrapp-social-service` | Spring Boot Service | Follows, referrals, and social graph |
| `hyrrapp-governance-service` | Spring Boot Service | Moderation, fraud governance, and compliance |
