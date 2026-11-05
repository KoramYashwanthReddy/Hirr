# LinkedIn-Grade Microservices Architecture Master Plan
## The Definitive Enterprise Blueprint: From Modular Monolith to Tier-1 Distributed Platform

**System Name:** HirrApp Enterprise Talent & Career Platform  
**Target Architecture Standard:** Tier-1 MNC Standard (LinkedIn / Netflix / Amazon Core Engineering Principles)  
**Target Maturity Score:** 10.0 / 10.0 (Autonomous, Event-Driven, Distributed, Fault-Tolerant)  
**Execution Methodology:** Incremental Strangler Fig Migration Pattern  
**Status:** Unified Single Master Execution Blueprint & Directory Specification  

---

## 1. Executive Summary & MNC Architectural North Star

Multinational corporations (MNCs like LinkedIn, Netflix, and Amazon) design distributed systems around strict **non-negotiable architectural invariants**. This master plan is the single authoritative blueprint for converting the HirrApp codebase from its current 30-package modular monolith structure into a production-grade, MNC-level microservices ecosystem.

### The 7 Non-Negotiable Invariants of MNC Microservices

1. **Strict Single-Writer Data Ownership (Database-Per-Service):**  
   Every business entity is exclusively owned by exactly one microservice. No service may read or write directly to another service's database. Cross-database queries and physical foreign keys (`REFERENCES other_db.table`) are strictly eliminated.
2. **Scalar Entity Identifiers (Zero Cross-Domain Foreign Key Coupling):**  
   Relationships across domain boundaries use primitive scalar identifiers (e.g., `Long candidateId`, `Long companyId`, `Long jobId`) instead of JPA `@ManyToOne` / `@OneToMany` object relationships.
3. **Asynchronous by Default via Transactional Outbox (Apache Kafka):**  
   All side-effects (notifications, search indexing, recommendation recalculations, audit logging) are dispatched asynchronously through Kafka using the **Transactional Outbox Pattern** to prevent distributed dual-write failures and data loss.
4. **Smart Edge Gateway / Stateless Token Translation:**  
   The API Gateway terminates public TLS, enforces edge rate limiting, validates JWT signatures, strips unauthorized client headers, and attaches cryptographically signed downstream context headers (`X-Auth-User-Id`, `X-Auth-User-Role`, `X-Auth-Tenant-Id`, `X-Auth-Signature`).
5. **Zero-Trust Inter-Service Mesh & Cryptographic Segregation:**  
   Public traffic entering `/api/v1/**` is strictly decoupled from private cluster communications under `/internal/v1/**`. Inter-service calls require timestamped HMAC-SHA256 signatures or mutual TLS (mTLS) to prevent lateral privilege escalation.
6. **Fault Isolation via Circuit Breakers & Graceful Degradation:**  
   Every synchronous cross-service communication is protected by Resilience4j Circuit Breakers, Bulkheads, and Fallback Handlers. A failure in email dispatch or recommendations cannot degrade job application submissions.
7. **End-to-End Observability (W3C Distributed Tracing & Four Golden Signals):**  
   Every request carries a distributed trace context (`traceparent`, `X-Correlation-Id`). Metrics for Latency, Traffic, Errors, and Saturation are exported via OpenTelemetry to Prometheus and Grafana.

---

## 2. Target High-Level System Topology

```
                                  [ Web & Mobile Clients ]
                                             │
                                       HTTPS (Port 443)
                                             ▼
                     ┌──────────────────────────────────────────────┐
                     │          Cloudflare / AWS CloudFront         │
                     │          WAF, DDoS Protection, CDN           │
                     └──────────────────────┬───────────────────────┘
                                            │
                                            ▼
                     ┌──────────────────────────────────────────────┐
                     │          hyrrapp-gateway (Port 8080)         │
                     │  - Ingress Reverse Proxy (Spring Cloud)     │
                     │  - JWT Signature Verification & Invalidation │
                     │  - Rate Limiting (Token Bucket via Redis)    │
                     │  - Header Injection & HMAC Cryptographic Sign│
                     │  - Cross-Origin Resource Sharing (CORS)      │
                     └──────────────────────┬───────────────────────┘
                                            │
                ┌───────────────────────────┼───────────────────────────┐
                │ Internal Private Network  │ (Cluster DNS / VPC)       │
                ▼                           ▼                           ▼
┌───────────────────────────┐ ┌───────────────────────────┐ ┌───────────────────────────┐
│ hyrrapp-identity-service  │ │ hyrrapp-profile-service   │ │ hyrrapp-company-service   │
│ Port: 8081                │ │ Port: 8084                │ │ Port: 8088                │
│ Schema: hyrrapp_iam_db    │ │ Schema: hyrrapp_profile_db│ │ Schema: hyrrapp_company_db│
└─────────────┬─────────────┘ └─────────────┬─────────────┘ └─────────────┬─────────────┘
              │                             │                             │
              └─────────────────────────────┼─────────────────────────────┘
                                            │ Outbox Domain Events
                                            ▼
                     ┌──────────────────────────────────────────────┐
                     │             Apache Kafka Cluster             │
                     │  - identity.events.v1   - profile.events.v1  │
                     │  - company.events.v1    - jobs.events.v1     │
                     │  - application.events.v1- billing.events.v1  │
                     └──────────────────────┬───────────────────────┘
                                            │
                ┌───────────────────────────┼───────────────────────────┐
                ▼                           ▼                           ▼
┌───────────────────────────┐ ┌───────────────────────────┐ ┌───────────────────────────┐
│ hyrrapp-job-service       │ │ hyrrapp-app-service       │ │ hyrrapp-interview-service │
│ Port: 8085                │ │ Port: 8086                │ │ Port: 8089                │
│ Schema: hyrrapp_jobs_db   │ │ Schema: hyrrapp_app_db    │ │ Schema: hyrrapp_interview │
└───────────────────────────┘ └───────────────────────────┘ └───────────────────────────┘
                │                           │                           │
                ▼                           ▼                           ▼
┌───────────────────────────┐ ┌───────────────────────────┐ ┌───────────────────────────┐
│ hyrrapp-social-service    │ │ hyrrapp-recommendation-svc│ │ hyrrapp-billing-service   │
│ Port: 8090                │ │ Port: 8087                │ │ Port: 8083                │
│ Schema: hyrrapp_social_db │ │ Schema: hyrrapp_rec_db    │ │ Schema: hyrrapp_billing_db│
└───────────────────────────┘ └───────────────────────────┘ └───────────────────────────┘
                │                           │                           │
                ▼                           ▼                           ▼
┌───────────────────────────┐ ┌───────────────────────────┐ ┌───────────────────────────┐
│ hyrrapp-notification-svc  │ │ hyrrapp-search-service    │ │ hyrrapp-governance-service│
│ Port: 8082                │ │ Port: 8092                │ │ Port: 8091                │
│ Schema: hyrrapp_notif_db  │ │ Store: Elasticsearch 8    │ │ Schema: hyrrapp_gov_db    │
└───────────────────────────┘ └───────────────────────────┘ └───────────────────────────┘
```

---

## 3. Complete Application & Repository Folder Structure

The application is structured as a Maven Multi-Module Monorepo with completely autonomous microservices under `services/`, infrastructure configurations under `k8s/` and root docker compositions:

```
careertrack-backend/
├── .github/                                     # CI/CD Workflows
│   └── workflows/
│       ├── microservices-ci.yml                 # Matrix builds & runs tests across all services
│       ├── microservices-release.yml            # Semantic versioning & container registry push
│       └── k8s-deploy.yml                       # GitOps CD pipeline via ArgoCD / Helm
├── docker-compose.enterprise.yml                # MNC Local & Staging Environment Topology
├── pom.xml                                      # Root Workspace Aggregator POM
├── docs/                                        # Architecture & Migration Documentation
│   └── architecture/
│       └── LINKEDIN_SCALE_MICROSERVICES_ARCHITECTURE_PLAN.md   # THIS SINGLE MASTER PLAN
├── k8s/                                         # Production Kubernetes Manifests & Helm Charts
│   ├── helm/
│   │   ├── Chart.yaml
│   │   ├── values.yaml
│   │   └── templates/
│   │       ├── gateway-ingress.yaml
│   │       ├── configmaps.yaml
│   │       ├── secrets.yaml
│   │       ├── deployment-template.yaml
│   │       ├── service-template.yaml
│   │       └── hpa-template.yaml
│   └── istio/                                   # Service Mesh mTLS & VirtualServices
│       ├── peer-authentication.yaml
│       └── gateway-virtual-service.yaml
└── services/                                    # Target Autonomous Microservices
    ├── pom.xml                                  # Services Aggregator & Dependency Management
    │
    ├── hyrrapp-common/                          # Shared Zero-Persistence Core Library
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/common/
    │       │   ├── api/                         # ApiResponse<T>, PageResponse<T>, ErrorResponse
    │       │   ├── communication/               # OutboundClientHeaders, InternalHmacSigner
    │       │   ├── event/                       # EventEnvelope<T>, DomainEvent, OutboxEventRecord
    │       │   ├── exception/                   # ResourceNotFoundException, UnauthorizedException, ConflictException
    │       │   ├── observability/               # TraceContextFilter, CorrelationIdInterceptor
    │       │   ├── security/                    # SignedHeaderExtractor, AuthContext, UserRole
    │       │   └── tenant/                      # TenantContext, TenantHolder
    │       └── test/java/com/hyrrapp/common/
    │
    ├── hyrrapp-gateway/                         # Edge API Gateway (Port 8080)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/gateway/
    │       │   ├── GatewayServiceApplication.java
    │       │   ├── config/                      # GatewaySecurityConfig, NettyRouteConfig, CorsConfig
    │       │   ├── controller/                  # GatewayDispatcherController, GatewayRouteAdminController
    │       │   ├── filter/                      # HeaderSanitizationFilter, TokenAuthFilter, RateLimitFilter
    │       │   ├── model/                       # RouteDefinition, AuthContext, GatewayErrorResponse
    │       │   ├── registry/                    # GatewayRouteRegistry
    │       │   └── service/                     # ForwardingService, TokenVerificationService
    │       └── main/resources/
    │           ├── application.yaml
    │           ├── application-prod.yaml
    │           └── logback-spring.xml
    │
    ├── hyrrapp-identity-service/                # IAM & Authentication Service (Port 8081)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/iam/
    │       │   ├── IdentityServiceApplication.java
    │       │   ├── config/                      # SecurityConfig, JwtConfig, KafkaProducerConfig
    │       │   ├── controller/                  # AuthController, TwoFactorController, TokenController
    │       │   ├── dto/                         # LoginRequest, RegisterRequest, AuthResponse, TokenRefreshDto
    │       │   ├── entity/                      # User, Role, RefreshToken, TwoFactorSecret, ExternalIdentity
    │       │   ├── event/                       # MemberRegisteredEvent, PasswordResetEvent, RoleChangedEvent
    │       │   ├── outbox/                      # OutboxEvent, OutboxEventPublisher
    │       │   ├── repository/                  # UserRepository, RoleRepository, RefreshTokenRepository
    │       │   ├── security/                    # PasswordEncoder, JwtTokenIssuer, CustomUserDetailsService
    │       │   └── service/                     # AuthService, UserService, TwoFactorService, IdentityService
    │       └── main/resources/
    │           ├── application.yaml
    │           └── db/migration/                # Flyway versioned migrations
    │               ├── V1_0__initial_iam_schema.sql
    │               └── V1_1__outbox_and_inbox.sql
    │
    ├── hyrrapp-profile-service/                 # Professional Member Profile (Port 8084)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/profile/
    │       │   ├── ProfileServiceApplication.java
    │       │   ├── client/                      # IdentityServiceClient (Feign for user basic info)
    │       │   ├── config/                      # S3StorageConfig, KafkaConfig, SecurityFilterConfig
    │       │   ├── controller/                  # ProfileController, ResumeController, PreferenceController
    │       │   ├── dto/                         # ProfileDto, ExperienceDto, ResumeUploadDto, PreferenceDto
    │       │   ├── entity/                      # UserProfile, UserExperience, Education, Skill, Resume, Preference
    │       │   ├── event/                       # ProfileUpdatedEvent, ResumeUploadedEvent
    │       │   ├── outbox/                      # ProfileOutboxPublisher
    │       │   ├── repository/                  # UserProfileRepository, ExperienceRepository, ResumeRepository
    │       │   └── service/                     # UserProfileService, ResumeParserService, PreferenceService
    │       └── main/resources/
    │           ├── application.yaml
    │           └── db/migration/
    │               ├── V1_0__initial_profile_schema.sql
    │               └── V1_1__outbox_and_inbox.sql
    │
    ├── hyrrapp-company-service/                 # Organization & Workspace Service (Port 8088)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/company/
    │       │   ├── CompanyServiceApplication.java
    │       │   ├── client/                      # ProfileServiceClient, IdentityServiceClient
    │       │   ├── config/                      # KafkaConfig, SecurityFilterConfig
    │       │   ├── controller/                  # CompanyController, MemberController, VerificationController, ManagerController
    │       │   ├── dto/                         # CompanyDto, MemberInviteDto, VerificationCaseDto, RequisitionDto
    │       │   ├── entity/                      # Company, CompanyMember, RolePermission, VerificationCase, Requisition
    │       │   ├── event/                       # CompanyRegisteredEvent, MemberAddedEvent, CompanyVerifiedEvent
    │       │   ├── outbox/                      # CompanyOutboxPublisher
    │       │   ├── repository/                  # CompanyRepository, CompanyMemberRepository, VerificationRepository
    │       │   └── service/                     # CompanyService, MemberService, VerificationService, ManagerService
    │       └── main/resources/
    │           ├── application.yaml
    │           └── db/migration/
    │               ├── V1_0__initial_company_schema.sql
    │               └── V1_1__outbox_and_inbox.sql
    │
    ├── hyrrapp-job-service/                     # Job Marketplace & Catalog Service (Port 8085)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/jobs/
    │       │   ├── JobServiceApplication.java
    │       │   ├── client/                      # CompanyServiceClient
    │       │   ├── config/                      # KafkaConfig, RedisCacheConfig
    │       │   ├── controller/                  # JobPostingController, JobCategoryController, DynamicFormController
    │       │   ├── dto/                         # JobPostingDto, DynamicFormDto, QuestionDto, JobFilterDto
    │       │   ├── entity/                      # JobPosting, JobCategory, DynamicFormTemplate, FormQuestion
    │       │   ├── event/                       # JobPostingPublishedEvent, JobPostingClosedEvent
    │       │   ├── outbox/                      # JobOutboxPublisher
    │       │   ├── repository/                  # JobPostingRepository, JobCategoryRepository, FormRepository
    │       │   └── service/                     # JobPostingService, FormEngineService, CategoryService
    │       └── main/resources/
    │           ├── application.yaml
    │           └── db/migration/
    │               ├── V1_0__initial_jobs_schema.sql
    │               └── V1_1__outbox_and_inbox.sql
    │
    ├── hyrrapp-application-service/             # Talent Pipeline & Application Service (Port 8086)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/application/
    │       │   ├── ApplicationServiceApplication.java
    │       │   ├── client/                      # JobServiceClient, ProfileServiceClient
    │       │   ├── config/                      # KafkaConfig, StateMachineConfig
    │       │   ├── controller/                  # ApplicationController, RecruiterPipelineController
    │       │   ├── dto/                         # ApplicationSubmitDto, StageTransitionDto, KanbanColumnDto
    │       │   ├── entity/                      # JobApplication, StatusHistory, StageTransition, SubmissionLedger
    │       │   ├── event/                       # ApplicationSubmittedEvent, StageChangedEvent
    │       │   ├── outbox/                      # ApplicationOutboxPublisher
    │       │   ├── repository/                  # JobApplicationRepository, SubmissionLedgerRepository
    │       │   └── service/                     # ApplicationLifecycleService, PipelineService, RecruiterNoteService
    │       └── main/resources/
    │           ├── application.yaml
    │           └── db/migration/
    │               ├── V1_0__initial_application_schema.sql
    │               └── V1_1__outbox_and_inbox.sql
    │
    ├── hyrrapp-interview-service/               # Interview & Scheduling Service (Port 8089)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/interview/
    │       │   ├── InterviewServiceApplication.java
    │       │   ├── client/                      # ApplicationServiceClient
    │       │   ├── config/                      # GoogleCalendarConfig, KafkaConfig
    │       │   ├── controller/                  # InterviewController, CalendarSyncController, ScorecardController
    │       │   ├── dto/                         # ScheduleInterviewDto, ScorecardDto, AvailabilitySlotDto
    │       │   ├── entity/                      # Interview, Participant, Scorecard, CalendarConnection, Rubric
    │       │   ├── event/                       # InterviewScheduledEvent, ScorecardSubmittedEvent
    │       │   ├── outbox/                      # InterviewOutboxPublisher
    │       │   ├── repository/                  # InterviewRepository, ScorecardRepository, CalendarRepository
    │       │   └── service/                     # InterviewService, CalendarSyncService, ScorecardService
    │       └── main/resources/
    │           ├── application.yaml
    │           └── db/migration/
    │               ├── V1_0__initial_interview_schema.sql
    │               └── V1_1__outbox_and_inbox.sql
    │
    ├── hyrrapp-social-service/                  # Network, Feed & InMail Messaging (Port 8090)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/social/
    │       │   ├── SocialServiceApplication.java
    │       │   ├── config/                      # WebSocketConfig, KafkaConfig
    │       │   ├── controller/                  # FeedController, FollowController, MessageController
    │       │   ├── dto/                         # PostDto, DirectMessageDto, ConnectionRequestDto
    │       │   ├── entity/                      # SocialPost, FollowRelation, CommunicationMessage, ChatThread
    │       │   ├── event/                       # DirectMessageSentEvent, CompanyFollowedEvent
    │       │   ├── outbox/                      # SocialOutboxPublisher
    │       │   ├── repository/                  # PostRepository, FollowRepository, MessageRepository
    │       │   ├── service/                     # FeedService, FollowService, InMailMessagingService
    │       │   └── websocket/                   # ChatWebSocketHandler, ConnectionSessionRegistry
    │       └── main/resources/
    │           ├── application.yaml
    │           └── db/migration/
    │               ├── V1_0__initial_social_schema.sql
    │               └── V1_1__outbox_and_inbox.sql
    │
    ├── hyrrapp-recommendation-service/          # AI Match & Candidate Ranking Engine (Port 8087)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/recommendation/
    │       │   ├── RecommendationServiceApplication.java
    │       │   ├── config/                      # KafkaConsumerConfig
    │       │   ├── consumer/                    # JobEventsListener, ProfileEventsListener
    │       │   ├── controller/                  # RecommendationQueryController, FeedbackController
    │       │   ├── dto/                         # RecommendedJobDto, CandidateMatchDto
    │       │   ├── entity/                      # CandidateJobMatch, RecommendationActivity, LearningObjective
    │       │   ├── repository/                  # MatchRepository, ActivityRepository
    │       │   └── service/                     # MatchingScoringEngine, RecommendationService
    │       └── main/resources/
    │           ├── application.yaml
    │           └── db/migration/
    │               ├── V1_0__initial_recommendation_schema.sql
    │               └── V1_1__outbox_and_inbox.sql
    │
    ├── hyrrapp-billing-service/                 # Subscriptions & Invoicing (Port 8083)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/billing/
    │       │   ├── BillingServiceApplication.java
    │       │   ├── config/                      # RazorpayConfig, StripeConfig, KafkaConfig
    │       │   ├── controller/                  # SubscriptionController, CheckoutController, WebhookController
    │       │   ├── dto/                         # CheckoutRequestDto, PlanDto, InvoiceDto, EntitlementDto
    │       │   ├── entity/                      # SubscriptionPlan, PlanVersion, Subscription, Invoice, Transaction
    │       │   ├── event/                       # SubscriptionActivatedEvent, InvoicePaidEvent
    │       │   ├── outbox/                      # BillingOutboxPublisher
    │       │   ├── repository/                  # PlanRepository, SubscriptionRepository, InvoiceRepository
    │       │   └── service/                     # BillingService, CheckoutService, PaymentWebhookHandler
    │       └── main/resources/
    │           ├── application.yaml
    │           └── db/migration/
    │               ├── V1_0__initial_billing_schema.sql
    │               └── V1_1__outbox_and_inbox.sql
    │
    ├── hyrrapp-notification-service/            # Multi-Channel Alert Dispatch (Port 8082)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/notification/
    │       │   ├── NotificationServiceApplication.java
    │       │   ├── config/                      # MailSenderConfig, KafkaConsumerConfig
    │       │   ├── consumer/                    # KafkaDomainEventsListener (Listens to all topics)
    │       │   ├── controller/                  # NotificationInboxController, PreferenceController
    │       │   ├── dto/                         # NotificationDto, PreferenceDto, DispatchRequestDto
    │       │   ├── entity/                      # Notification, Template, Preference, EmailDeliveryRecord
    │       │   ├── provider/                    # SmtpEmailProvider, SendGridProvider, TwilioSmsProvider
    │       │   ├── repository/                  # NotificationRepository, PreferenceRepository, DeliveryRepository
    │       │   └── service/                     # NotificationDispatchService, EmailDeliveryService
    │       └── main/resources/
    │           ├── application.yaml
    │           └── db/migration/
    │               ├── V1_0__initial_notification_schema.sql
    │               └── V1_1__outbox_and_inbox.sql
    │
    ├── hyrrapp-governance-service/              # Tamper-Evident Audit & Safety (Port 8091)
    │   ├── Dockerfile
    │   ├── pom.xml
    │   └── src/
    │       ├── main/java/com/hyrrapp/governance/
    │       │   ├── GovernanceServiceApplication.java
    │       │   ├── config/                      # SecurityConfig, KafkaConsumerConfig
    │       │   ├── controller/                  # AuditLogController, ContentModerationController, FeatureFlagController
    │       │   ├── dto/                         # AuditLogDto, ModerationReportDto, FlagEvaluationDto
    │       │   ├── entity/                      # SuperAdminAuditLog, ModerationReport, FeatureFlag, AutomationRule
    │       │   ├── repository/                  # AuditLogRepository, ModerationRepository, FeatureFlagRepository
    │       │   └── service/                     # AuditIntegrityService, ModerationService, AutomationEngine
    │       └── main/resources/
    │           ├── application.yaml
    │           └── db/migration/
    │               ├── V1_0__initial_governance_schema.sql
    │               └── V1_1__outbox_and_inbox.sql
    │
    └── hyrrapp-search-service/                  # Global Faceted Search Indexer (Port 8092)
        ├── Dockerfile
        ├── pom.xml
        └── src/
            ├── main/java/com/hyrrapp/search/
            │   ├── SearchServiceApplication.java
            │   ├── config/                      # ElasticsearchConfig, KafkaConsumerConfig
            │   ├── consumer/                    # SearchKafkaIndexingConsumer
            │   ├── controller/                  # JobSearchController, TalentSearchController
            │   ├── document/                    # JobSearchIndexDocument, CandidateSearchIndexDocument
            │   ├── repository/                  # ElasticsearchRepository interfaces
            │   └── service/                     # SearchQueryService, ElasticsearchIndexingService
            └── main/resources/
                └── application.yaml
```

---

## 4. Standard Microservice Architecture Archetype (Internal Packaging Pattern)

Every extracted microservice strictly adheres to the following internal layered architecture:

```
src/main/java/com/hyrrapp/<service_domain>/
├── <ServiceDomain>Application.java      # Spring Boot 4.x / 3.x Entrypoint
│
├── client/                              # OpenFeign clients for REST inter-service fallback
│   ├── TargetServiceClient.java
│   └── fallback/TargetClientFallback.java
│
├── config/                              # Configuration Beans
│   ├── SecurityConfig.java              # Stateless header authentication filter
│   ├── KafkaConfig.java                 # Producer/Consumer factory beans
│   └── OpenApiConfig.java               # Swagger / OpenAPI documentation
│
├── controller/                          # Ingress Web Controllers
│   ├── <Domain>Controller.java          # Public API (/api/v1/<domain>/**)
│   └── internal/<Domain>InternalController.java # Cluster API (/internal/v1/<domain>/**)
│
├── dto/                                 # Data Transfer Objects
│   ├── request/<Domain>CreateRequest.java
│   └── response/<Domain>Response.java
│
├── entity/                              # JPA Domain Entities (Scalar IDs only)
│   └── <Domain>Entity.java
│
├── event/                               # Domain Event Payloads
│   └── <Domain>CreatedEvent.java
│
├── outbox/                              # Transactional Outbox Pattern
│   ├── OutboxEvent.java
│   ├── OutboxEventRepository.java
│   └── OutboxEventPublisher.java
│
├── inbox/                               # Idempotent Consumer Inbox
│   ├── ConsumerInbox.java
│   └── ConsumerInboxRepository.java
│
├── repository/                          # Spring Data Repositories
│   └── <Domain>Repository.java
│
└── service/                             # Business Logic
    ├── <Domain>Service.java             # Interface
    └── impl/<Domain>ServiceImpl.java    # Implementation
```

---

## 5. Exhaustive 30-Module Conversion Blueprint

Below is the definitive, class-by-class migration contract mapping every single existing monolith module package directly into its target microservice:

### Module 1: `auth`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/auth`
- **Target Microservice:** `services/hyrrapp-identity-service`
- **Target Package:** `com.hyrrapp.iam.auth`
- **Primary Classes Migrated:**
  - Entities: `User`, `Role`, `UserRole`, `RefreshToken`, `UserCredential`, `TwoFactorSecret`
  - Repositories: `UserRepository`, `RoleRepository`, `RefreshTokenRepository`
  - Services: `AuthService`, `CustomUserDetailsService`, `JwtTokenProvider`, `TwoFactorService`
  - Controllers: `AuthController`, `TwoFactorController`
- **Decoupling Action:**
  - Remove all direct imports of `modules.user.entity.UserProfile` and `modules.company.entity.Company`.
  - On user registration, emit `MemberRegisteredEvent(userId, email, role, timestamp)` to Kafka topic `identity.member.v1`.

### Module 2: `identity`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/identity`
- **Target Microservice:** `services/hyrrapp-identity-service`
- **Target Package:** `com.hyrrapp.iam.identity`
- **Primary Classes Migrated:**
  - Entities: `ExternalIdentity`, `ProviderSubject`, `OAuthStateToken`
  - Services: `ExternalIdentityService`, `IdentityProviderMappingService`, `GoogleOAuthAdapter`, `LinkedInOAuthAdapter`
- **Decoupling Action:**
  - Store external OAuth claims with scalar `userId`. Emits login events via Outbox.

### Module 3: `user`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/user`
- **Target Microservice:** `services/hyrrapp-profile-service`
- **Target Package:** `com.hyrrapp.profile.user`
- **Primary Classes Migrated:**
  - Entities: `UserProfile`, `UserExperience`, `UserEducation`, `UserSkill`, `UserDocument`
  - Repositories: `UserProfileRepository`, `UserExperienceRepository`, `UserSkillRepository`
  - Services: `UserProfileService`, `SkillCatalogueService`, `DocumentStorageService`
  - Controllers: `UserProfileController`, `UserExperienceController`
- **Decoupling Action:**
  - **SEVER FOREIGN KEY:** Remove `@OneToOne User user` from `UserProfile`. Replace with scalar `Long userId` (indexed, unique).
  - Listens to Kafka topic `identity.member.v1` to initialize a blank `UserProfile` upon registration.
  - On profile update, emit `ProfileUpdatedEvent` to Kafka topic `profile.updated.v1`.

### Module 4: `candidate`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/candidate`
- **Target Microservice:** `services/hyrrapp-profile-service`
- **Target Package:** `com.hyrrapp.profile.candidate`
- **Primary Classes Migrated:**
  - Entities: `CandidateResume`, `ResumeParsingSession`, `ParsedWorkHistory`, `ParsedSkill`
  - Services: `CandidateResumeService`, `ResumeParserService`, `TesseractOcrAdapter`
  - Controllers: `CandidateResumeController`
- **Decoupling Action:**
  - Store resumes linked via scalar `Long candidateId` (maps to `userId`).

### Module 5: `preference`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/preference`
- **Target Microservice:** `services/hyrrapp-profile-service`
- **Target Package:** `com.hyrrapp.profile.preference`
- **Primary Classes Migrated:**
  - Entities: `UserPreference`, `UserJobPreference`, `LocationPreference`
  - Services: `PreferenceService`, `UserJobPreferenceService`
  - Controllers: `UserPreferenceController`
- **Decoupling Action:**
  - Link preferences via scalar `Long userId`. Emits `PreferenceUpdatedEvent` to Kafka.

### Module 6: `company`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/company`
- **Target Microservice:** `services/hyrrapp-company-service`
- **Target Package:** `com.hyrrapp.company`
- **Primary Classes Migrated:**
  - Entities: `Company`, `CompanyMember`, `CompanyRolePermission`, `CompanyVerificationCase`, `CompanyLocation`
  - Repositories: `CompanyRepository`, `CompanyMemberRepository`, `VerificationCaseRepository`
  - Services: `CompanyService`, `CompanyMemberService`, `CompanyVerificationService`, `BrandingService`
  - Controllers: `CompanyController`, `CompanyMemberController`, `CompanyVerificationController`
- **Decoupling Action:**
  - In `CompanyMember`, remove `@ManyToOne User user`. Replace with scalar `Long userId`.
  - Expose `/internal/v1/companies/{id}/status` for synchronous checks or publish `CompanyVerifiedEvent` to Kafka.

### Module 7: `hiringmanager`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/hiringmanager`
- **Target Microservice:** `services/hyrrapp-company-service`
- **Target Package:** `com.hyrrapp.company.manager`
- **Primary Classes Migrated:**
  - Entities: `HiringManagerWorkspace`, `TeamRequisition`, `RequisitionApproval`
  - Services: `HiringManagerService`, `TeamRequisitionService`
  - Controllers: `HiringManagerController`, `TeamRequisitionController`
- **Decoupling Action:**
  - Workspace references `companyId` and `managerUserId` as scalar `Long`.

### Module 8: `jobs`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/jobs`
- **Target Microservice:** `services/hyrrapp-job-service`
- **Target Package:** `com.hyrrapp.jobs`
- **Primary Classes Migrated:**
  - Entities: `JobPosting`, `JobCategory`, `JobFormTemplate`, `JobFormQuestion`, `JobSalaryRange`
  - Repositories: `JobPostingRepository`, `JobCategoryRepository`, `JobFormTemplateRepository`
  - Services: `JobPostingService`, `DynamicFormService`, `CategoryService`
  - Controllers: `JobPostingController`, `JobFormTemplateController`, `JobCategoryController`
- **Decoupling Action:**
  - In `JobPosting`, remove `@ManyToOne Company company`. Replace with scalar `Long companyId`.
  - In `JobPosting`, replace recruiter reference with scalar `Long recruiterUserId`.
  - On job publishing, emit `JobPostingPublishedEvent` to Kafka topic `jobs.lifecycle.v1`.

### Module 9: `application`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/application`
- **Target Microservice:** `services/hyrrapp-application-service`
- **Target Package:** `com.hyrrapp.application`
- **Primary Classes Migrated:**
  - Entities: `JobApplication`, `ApplicationStatusHistory`, `JobApplicationSubmissionLedger`, `ApplicationAnswer`
  - Repositories: `JobApplicationRepository`, `SubmissionLedgerRepository`, `StatusHistoryRepository`
  - Services: `JobApplicationLifecycleService`, `LedgerService`, `ApplicationSubmissionValidator`
  - Controllers: `JobApplicationController`
- **Decoupling Action:**
  - In `JobApplication`, remove direct `@ManyToOne JobPosting job` and `@ManyToOne User candidate`.
  - Replace with scalar `Long jobId` and `Long candidateId`.
  - On submission, write to Outbox -> emit `ApplicationSubmittedEvent` to Kafka topic `application.pipeline.v1`.

### Module 10: `recruiter`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/recruiter`
- **Target Microservice:** `services/hyrrapp-application-service`
- **Target Package:** `com.hyrrapp.application.recruiter`
- **Primary Classes Migrated:**
  - Entities: `RecruiterPipelineStage`, `RecruiterNote`, `CandidateTag`, `StageTransitionRule`
  - Services: `RecruiterPipelineService`, `RecruiterWorkflowService`, `CandidateTaggingService`
  - Controllers: `RecruiterPipelineController`, `RecruiterNoteController`
- **Decoupling Action:**
  - Operates on `applicationId`, `candidateId`, and `recruiterUserId` as scalar primitives.

### Module 11: `interview`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/interview`
- **Target Microservice:** `services/hyrrapp-interview-service`
- **Target Package:** `com.hyrrapp.interview`
- **Primary Classes Migrated:**
  - Entities: `Interview`, `InterviewParticipant`, `InterviewFeedback`, `InterviewSlot`
  - Repositories: `InterviewRepository`, `ParticipantRepository`
  - Services: `InterviewSchedulingService`, `FeedbackService`, `InterviewLifecycleService`
  - Controllers: `InterviewController`, `InterviewFeedbackController`
- **Decoupling Action:**
  - Replace entity associations with scalar `Long applicationId`, `Long candidateId`, `Long interviewerUserId`.
  - On interview booking, emit `InterviewScheduledEvent` to Kafka topic `interview.events.v1`.

### Module 12: `calendar`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/calendar`
- **Target Microservice:** `services/hyrrapp-interview-service`
- **Target Package:** `com.hyrrapp.interview.calendar`
- **Primary Classes Migrated:**
  - Entities: `CalendarConnection`, `CalendarEventRecord`, `AvailabilitySlot`
  - Services: `CalendarSyncService`, `GoogleCalendarIntegration`, `OutlookCalendarIntegration`
  - Controllers: `CalendarSyncController`, `AvailabilitySlotController`
- **Decoupling Action:**
  - Connects to user calendar via scalar `Long userId`.

### Module 13: `interviewer`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/interviewer`
- **Target Microservice:** `services/hyrrapp-interview-service`
- **Target Package:** `com.hyrrapp.interview.eval`
- **Primary Classes Migrated:**
  - Entities: `InterviewerScorecard`, `EvaluationRubric`, `ScorecardCriterion`
  - Services: `InterviewerScorecardService`, `EvaluationRubricService`
  - Controllers: `InterviewerScorecardController`
- **Decoupling Action:**
  - Binds to `interviewId` and `interviewerUserId`. On scorecard completion, emits `ScorecardSubmittedEvent`.

### Module 14: `follow`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/follow`
- **Target Microservice:** `services/hyrrapp-social-service`
- **Target Package:** `com.hyrrapp.social.follow`
- **Primary Classes Migrated:**
  - Entities: `CompanyFollow`, `MemberConnection`, `FollowNotificationSetting`
  - Repositories: `CompanyFollowRepository`, `MemberConnectionRepository`
  - Services: `FollowService`, `NetworkGraphService`
  - Controllers: `CompanyFollowController`, `MemberConnectionController`
- **Decoupling Action:**
  - Uses `Long followerUserId` and `Long targetCompanyId` / `Long targetUserId`.

### Module 15: `communications`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/communications`
- **Target Microservice:** `services/hyrrapp-social-service`
- **Target Package:** `com.hyrrapp.social.messaging`
- **Primary Classes Migrated:**
  - Entities: `CommunicationMessage`, `DirectChatThread`, `ThreadParticipant`
  - Repositories: `CommunicationMessageRepository`, `DirectChatThreadRepository`
  - Services: `InMailMessagingService`, `DirectMessageService`
  - Controllers: `InMailMessageController`, `DirectMessageController`
- **Decoupling Action:**
  - Chat threads track participant user IDs as scalar `Long`.

### Module 16: `websocket`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/websocket`
- **Target Microservice:** `services/hyrrapp-social-service`
- **Target Package:** `com.hyrrapp.social.realtime`
- **Primary Classes Migrated:**
  - Handlers: `ChatWebSocketHandler`, `ConnectionSessionRegistry`, `PrincipalHandshakeInterceptor`
- **Decoupling Action:**
  - Authenticates WebSocket connection via JWT query param, binds session to `userId`.

### Module 17: `dashboard`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/dashboard`
- **Target Microservice:** `services/hyrrapp-social-service`
- **Target Package:** `com.hyrrapp.social.dashboard`
- **Primary Classes Migrated:**
  - Entities: `MemberFeedPost`, `FeedComment`, `FeedReaction`, `Announcement`
  - Services: `FeedAggregationService`, `FeedPostService`
  - Controllers: `DashboardFeedController`, `FeedPostController`
- **Decoupling Action:**
  - Feed items reference author `userId` as scalar primitive.

### Module 18: `recommendation`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/recommendation`
- **Target Microservice:** `services/hyrrapp-recommendation-service`
- **Target Package:** `com.hyrrapp.recommendation`
- **Primary Classes Migrated:**
  - Entities: `CandidateJobMatch`, `RecommendationActivity`, `UserLearningObjective`
  - Repositories: `CandidateJobMatchRepository`, `RecommendationActivityRepository`
  - Services: `MatchScoringEngine`, `RecommendationAnalyticsService`, `RecommendationService`
  - Controllers: `RecommendationQueryController`, `RecommendationFeedbackController`
- **Decoupling Action:**
  - Consumes `JobPostingPublishedEvent` and `ProfileUpdatedEvent` asynchronously via Kafka to update match scores.

### Module 19: `billing`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/billing`
- **Target Microservice:** `services/hyrrapp-billing-service`
- **Target Package:** `com.hyrrapp.billing`
- **Primary Classes Migrated:**
  - Entities: `SubscriptionPlanEntity`, `PlanVersionEntity`, `SubscriptionEntity`, `InvoiceEntity`, `TransactionRecord`
  - Repositories: `SubscriptionPlanRepository`, `SubscriptionRepository`, `InvoiceRepository`
  - Services: `BillingService`, `CheckoutService`, `RazorpayWebhookHandler`, `EntitlementService`
  - Controllers: `SubscriptionController`, `CheckoutController`, `RazorpayWebhookController`
- **Decoupling Action:**
  - Operates on scalar `tenantId` / `companyId` / `userId`.
  - Publishes `SubscriptionActivatedEvent` on payment success.

### Module 20: `notification`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/notification`
- **Target Microservice:** `services/hyrrapp-notification-service`
- **Target Package:** `com.hyrrapp.notification`
- **Primary Classes Migrated:**
  - Entities: `NotificationRecord`, `NotificationPreference`, `NotificationTemplate`
  - Repositories: `NotificationRecordRepository`, `NotificationPreferenceRepository`
  - Services: `NotificationDispatchService`, `NotificationInboxService`
  - Controllers: `NotificationInboxController`, `NotificationPreferenceController`
- **Decoupling Action:**
  - Consumes events across all Kafka topics and dispatches alerts according to user preferences.

### Module 21: `email`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/email`
- **Target Microservice:** `services/hyrrapp-notification-service`
- **Target Package:** `com.hyrrapp.notification.email`
- **Primary Classes Migrated:**
  - Entities: `EmailDeliveryRecord`, `EmailTemplate`, `EmailBatchJob`
  - Services: `EmailDeliveryService`, `SmtpEmailProvider`, `SendGridEmailProvider`, `ThymeleafTemplateRenderer`
- **Decoupling Action:**
  - Consolidated directly into `hyrrapp-notification-service`.

### Module 22: `webhook`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/webhook`
- **Target Microservice:** `services/hyrrapp-notification-service`
- **Target Package:** `com.hyrrapp.notification.webhook`
- **Primary Classes Migrated:**
  - Entities: `InboundWebhookEvent`, `OutboundWebhookSubscription`, `WebhookDeliveryLog`
  - Services: `InboundWebhookReceiver`, `OutboundWebhookDispatcher`, `WebhookRetryWorker`
  - Controllers: `InboundWebhookController`, `WebhookSubscriptionController`
- **Decoupling Action:**
  - Handles external third-party inbound alerts and dispatches enterprise webhooks to client systems.

### Module 23: `superadmin`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/superadmin`
- **Target Microservice:** `services/hyrrapp-governance-service`
- **Target Package:** `com.hyrrapp.governance.admin`
- **Primary Classes Migrated:**
  - Entities: `SuperAdminAuditLog`, `ModerationReport`, `ModerationSettings`, `SystemAlert`
  - Repositories: `SuperAdminAuditLogRepository`, `ModerationReportRepository`
  - Services: `CanonicalAuditLogService`, `ContentModerationService`, `SystemAlertService`
  - Controllers: `SuperAdminAuditController`, `ContentModerationController`
- **Decoupling Action:**
  - Immutable SHA-256 hash-chained audit logging service. Consumes audit events from Kafka or gateway.

### Module 24: `automation`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/automation`
- **Target Microservice:** `services/hyrrapp-governance-service`
- **Target Package:** `com.hyrrapp.governance.auto`
- **Primary Classes Migrated:**
  - Entities: `AutomationRule`, `AutomationTrigger`, `AutomationAction`, `AutomationExecution`
  - Services: `AutomationExecutionEngine`, `RuleEvaluationService`
  - Controllers: `AutomationAdminController`
- **Decoupling Action:**
  - Evaluates rules against incoming Kafka domain event streams.

### Module 25: `featureflag`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/featureflag`
- **Target Microservice:** `services/hyrrapp-governance-service`
- **Target Package:** `com.hyrrapp.governance.flag`
- **Primary Classes Migrated:**
  - Entities: `FeatureFlag`, `FlagTargetRule`, `FlagEnvironmentConfig`
  - Services: `FeatureFlagEvaluationService`, `FeatureFlagAdminService`
  - Controllers: `FeatureFlagController`
- **Decoupling Action:**
  - Provides REST evaluation API (`/api/v1/flags/evaluate`) cached in Redis.

### Module 26: `integration`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/integration`
- **Target Microservice:** `services/hyrrapp-governance-service`
- **Target Package:** `com.hyrrapp.governance.integ`
- **Primary Classes Migrated:**
  - Entities: `IntegrationInstance`, `IntegrationLog`, `OAuthClientConfig`
  - Services: `IntegrationAdapterRegistry`, `IntegrationSyncService`
  - Controllers: `IntegrationAdminController`
- **Decoupling Action:**
  - Handles external enterprise ATS/CRM connectors (Workday, Greenhouse, Salesforce).

### Module 27: `search`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/search`
- **Target Microservice:** `services/hyrrapp-search-service`
- **Target Package:** `com.hyrrapp.search`
- **Primary Classes Migrated:**
  - Entities: `UserSearchHistory`, `SavedSearchQuery`
  - Services: `ElasticsearchQueryService`, `SearchIndexWorker`, `FacetedSearchEngine`
  - Controllers: `JobSearchController`, `TalentSearchController`, `SearchHistoryController`
- **Decoupling Action:**
  - Replaces database `LIKE '%...%'` queries with Elasticsearch 8 faceted search clusters.

### Module 28: `analytics`
- **Monolith Path:** `src/main/java/com/hyrrapp/modules/analytics`
- **Target Microservice:** `services/hyrrapp-search-service`
- **Target Package:** `com.hyrrapp.search.analytics`
- **Primary Classes Migrated:**
  - Entities: `FeatureAnalyticsEvent`, `UsageMetricSnapshot`, `ConversionFunnel`
  - Services: `AnalyticsAggregationService`, `FunnelAnalysisService`
  - Controllers: `RecruitmentAnalyticsController`, `PlatformAnalyticsController`
- **Decoupling Action:**
  - Aggregates event stream metrics from Kafka.

### Module 29: `persistence`
- **Status:** **Decommissioned & Migrated to Flyway**
- **Action:**
  - In the monolith, `modules.persistence` contained global entity listeners and shared repository configs.
  - In microservices, each service owns its isolated database schema with Flyway migrations located in `src/main/resources/db/migration/`. Shared entity auditing (`CreatedAt`, `UpdatedAt`) is placed in `hyrrapp-common`.

### Module 30: `eventbus`
- **Status:** **Decommissioned & Replaced by Kafka Outbox**
- **Action:**
  - In the monolith, `modules.eventbus` utilized Spring ApplicationEventPublisher (in-memory synchronous/asynchronous).
  - Replaced by the distributed Kafka Transactional Outbox Pattern (`OutboxEventPublisher` in each service).

---

## 6. Cross-Service Decoupling & Foreign Key Severance Strategy

### 6.1 Severing JPA Object Associations (Before vs. After)

In the monolith, entities across different domains were physically coupled via JPA annotations (`@ManyToOne`, `@OneToOne`, `@JoinColumn`). In microservices, this is strictly forbidden.

#### Example: Job Posting Entity Migration
**Before (Monolith Coupling):**
```java
// MONOLITH: High coupling, physical database FK constraint
@Entity
@Table(name = "job_postings")
public class JobPosting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company; // HARD DEPENDENCY on Company module

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recruiter_id", nullable = false)
    private User recruiter;  // HARD DEPENDENCY on User module
}
```

**After (Microservices Tier-1 Invariant):**
```java
// MICROSERVICES: Completely autonomous, scalar identifiers
@Entity
@Table(name = "job_postings")
public class JobPosting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId; // SCALAR IDENTIFIER: zero coupling to company schema

    @Column(name = "recruiter_user_id", nullable = false)
    private Long recruiterUserId; // SCALAR IDENTIFIER: zero coupling to iam schema
}
```

### 6.2 Data Aggregation Pattern: Backend-for-Frontend (BFF) vs OpenFeign

When a client needs aggregated data (e.g., Job Posting details along with Company Name and Recruiter Name):
1. **Asynchronous Cache Replication (Preferred for Read-Heavy LinkedIn Scale):**  
   `hyrrapp-job-service` listens to `company.lifecycle.v1` events and maintains a local de-normalized read cache of `company_name` and `company_logo` in Redis or a local read table.
2. **Synchronous OpenFeign with Resilience4j Circuit Breaker (Fallback for Infrequent Queries):**

```java
@FeignClient(name = "hyrrapp-company-service", url = "${hyrrapp.services.company.url}", fallback = CompanyFallback.class)
public interface CompanyServiceClient {

    @GetMapping("/internal/v1/companies/{id}/summary")
    CompanySummaryDto getCompanySummary(@PathVariable("id") Long companyId);
}
```

---

## 7. Event-Driven Architecture & Transactional Outbox Pattern

To eliminate distributed transactional failures (dual-write bugs), all microservices implement the **Transactional Outbox and Idempotent Inbox Pattern**.

### 7.1 Outbox Entity & DDL Definition
Every service database schema contains an `outbox_events` table:

```sql
CREATE TABLE IF NOT EXISTS outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(128) NOT NULL,
    topic VARCHAR(128) NOT NULL,
    payload JSONB NOT NULL,
    headers JSONB NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    retry_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITH TIME ZONE,
    error_message TEXT
);

CREATE INDEX idx_outbox_pending ON outbox_events (status, created_at) WHERE status = 'PENDING';
```

### 7.2 Outbox Publishing Worker (Spring Scheduled + SKIP LOCKED)
```java
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxEventPublisher {

    private final JdbcTemplate jdbcTemplate;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Scheduled(fixedDelay = 250) // 250ms polling loop
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEventRecord> pending = jdbcTemplate.query(
            "SELECT id, topic, aggregate_id, payload, headers FROM outbox_events " +
            "WHERE status = 'PENDING' ORDER BY created_at ASC LIMIT 100 FOR UPDATE SKIP LOCKED",
            (rs, rowNum) -> new OutboxEventRecord(
                UUID.fromString(rs.getString("id")),
                rs.getString("topic"),
                rs.getString("aggregate_id"),
                rs.getString("payload"),
                rs.getString("headers")
            )
        );

        for (OutboxEventRecord event : pending) {
            try {
                ProducerRecord<String, String> record = new ProducerRecord<>(
                    event.topic(),
                    event.aggregateId(),
                    event.payload()
                );
                kafkaTemplate.send(record).get(3, TimeUnit.SECONDS);

                jdbcTemplate.update(
                    "UPDATE outbox_events SET status = 'PUBLISHED', processed_at = CURRENT_TIMESTAMP WHERE id = ?",
                    event.id()
                );
            } catch (Exception ex) {
                log.error("Failed to publish outbox event {}: {}", event.id(), ex.getMessage());
                jdbcTemplate.update(
                    "UPDATE outbox_events SET retry_count = retry_count + 1, error_message = ? WHERE id = ?",
                    ex.getMessage(), event.id()
                );
            }
        }
    }
}
```

### 7.3 Consumer Inbox Table (Idempotent Event Consumption)
Every consumer tracks processed message IDs to guarantee exact-once processing semantics:

```sql
CREATE TABLE IF NOT EXISTS consumer_inbox (
    message_id VARCHAR(128) PRIMARY KEY,
    consumer_group VARCHAR(128) NOT NULL,
    topic VARCHAR(128) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### 7.4 Core Kafka Event Topics Catalog

| Kafka Topic | Event Type | Producer Service | Consumer Services | Payload Details |
|---|---|---|---|---|
| `identity.member.v1` | `MemberRegisteredEvent` | `identity-service` | `profile`, `notification`, `analytics` | `userId`, `email`, `name`, `timestamp` |
| `profile.updated.v1` | `ProfileUpdatedEvent` | `profile-service` | `recommendation`, `search`, `social` | `userId`, `headline`, `skills`, `version` |
| `company.lifecycle.v1`| `CompanyVerifiedEvent` | `company-service` | `billing`, `job`, `notification` | `companyId`, `legalName`, `verifiedAt` |
| `jobs.lifecycle.v1` | `JobPostingPublishedEvent`| `job-service` | `search`, `recommendation`, `notification`| `jobId`, `companyId`, `title`, `skills` |
| `application.pipeline.v1`| `ApplicationSubmittedEvent`| `application-service`| `notification`, `recruiter`, `recommendation` | `applicationId`, `jobId`, `candidateId` |
| `interview.events.v1`| `InterviewScheduledEvent` | `interview-service` | `notification`, `calendar-sync` | `interviewId`, `time`, `interviewerId` |
| `billing.events.v1` | `SubscriptionActivatedEvent`| `billing-service` | `company`, `profile`, `notification` | `tenantId`, `planCode`, `quotas` |

---

## 8. Edge Ingress API Gateway & Security Hardening

### 8.1 Gateway Security Architecture
```
[ Incoming Client Request ]
       │
       ▼
[ GatewayHeaderSanitizationFilter ]
  -> Strips any existing 'X-Auth-*' or 'X-Internal-*' headers sent by the client.
       │
       ▼
[ GatewayTokenAuthenticationFilter ]
  -> Extracts Bearer token from 'Authorization'.
  -> Verifies signature using Identity Service public key.
  -> Validates token against Redis revocation blacklist.
       │
       ▼
[ GatewayAuthorizationFilter ]
  -> Compares route definition (rolesAllowed) with token claims.
  -> Rejects with HTTP 403 Forbidden if role insufficient.
       │
       ▼
[ GatewayContextEnrichmentFilter ]
  -> Injects verified claims:
     - X-Auth-User-Id: 1042
     - X-Auth-User-Role: CANDIDATE
     - X-Auth-Tenant-Id: 88
     - X-Auth-Timestamp: 1730000000
     - X-Auth-Signature: HMAC_SHA256(userId + ":" + role + ":" + tenantId + ":" + timestamp, CLUSTER_SECRET)
       │
       ▼
[ Netty Routing Handler ] -> Forwards to target microservice with Resilience4j Circuit Breaker.
```

### 8.2 Secure Gateway Dispatcher Controller
```java
@Slf4j
@RestController
@RequiredArgsConstructor
public class SecureGatewayDispatcherController {

    private final GatewayRouteRegistry routeRegistry;
    private final GatewayTokenVerifier tokenVerifier;
    private final GatewayForwardingService forwardingService;

    @RequestMapping(value = "/api/**")
    public ResponseEntity<?> dispatch(HttpServletRequest request, HttpServletResponse response) {
        String path = request.getRequestURI();
        HttpMethod method = HttpMethod.valueOf(request.getMethod());

        GatewayRouteDefinition route = routeRegistry.matchRoute(path, method)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No route matched for: " + path));

        // 1. Enforce Authentication Gate
        AuthContext authContext = AuthContext.anonymous();
        if (route.isAuthRequired()) {
            String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(new GatewayErrorResponse("UNAUTHORIZED", "Missing or invalid Bearer token"));
            }
            authContext = tokenVerifier.verifyToken(authHeader.substring(7));

            // 2. Enforce Role-Based Access Control (RBAC) Gate
            if (!route.getRolesAllowed().isEmpty()) {
                boolean hasPermission = route.getRolesAllowed().stream()
                        .anyMatch(role -> authContext.hasRole(role));
                if (!hasPermission) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN)
                            .body(new GatewayErrorResponse("FORBIDDEN", "Insufficient privileges for route: " + path));
                }
            }
        }

        // 3. Forward with cryptographically signed downstream context
        return forwardingService.forwardRequest(request, route, authContext);
    }
}
```

---

## 9. Maven Multi-Module Reactor Architecture

The project builds via standard Maven reactor commands:

### `services/pom.xml` Target Aggregator
```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-parent</artifactId>
        <version>4.1.1</version>
        <relativePath/>
    </parent>

    <groupId>com.hyrrapp.services</groupId>
    <artifactId>hyrrapp-services-aggregator</artifactId>
    <version>0.0.1-SNAPSHOT</version>
    <packaging>pom</packaging>

    <modules>
        <!-- Common Shared Libraries -->
        <module>hyrrapp-common</module>

        <!-- Edge Ingress -->
        <module>hyrrapp-gateway</module>

        <!-- Core Tier-1 Microservices -->
        <module>hyrrapp-identity-service</module>
        <module>hyrrapp-profile-service</module>
        <module>hyrrapp-company-service</module>
        <module>hyrrapp-job-service</module>
        <module>hyrrapp-application-service</module>
        <module>hyrrapp-interview-service</module>
        <module>hyrrapp-social-service</module>
        <module>hyrrapp-recommendation-service</module>
        <module>hyrrapp-billing-service</module>
        <module>hyrrapp-notification-service</module>
        <module>hyrrapp-governance-service</module>
        <module>hyrrapp-search-service</module>
    </modules>
</project>
```

---

## 10. Concrete Step-by-Step Implementation Runbook

### Phase 1: Gateway Hardening & Security Isolation (Days 1–10)
1. **Harden `hyrrapp-gateway`**:
   - Implement `GatewayHeaderSanitizationFilter` to discard client-provided `X-Auth-*` or `X-Internal-*` headers.
   - Enforce route-level RBAC matching `route.getRolesAllowed()`.
   - Implement Redis-backed token revocation check (`tokenVerifier.isRevoked(jti)`).
2. **Harden `hyrrapp-billing-service` & `hyrrapp-notification-service`**:
   - Make payment webhook signature verification mandatory in `BillingController`.
   - Require verified `X-Auth-User-Id` or internal HMAC signature on all notification read/update endpoints.
   - Create distinct database roles: `hyrrapp_billing_user` and `hyrrapp_notification_user`.

### Phase 2: Schema Segregation & Outbox Infrastructure (Days 11–20)
1. **Split PostgreSQL into Domain Schemas**:
   ```sql
   CREATE SCHEMA IF NOT EXISTS iam;
   CREATE SCHEMA IF NOT EXISTS candidate_profile;
   CREATE SCHEMA IF NOT EXISTS company_tenant;
   CREATE SCHEMA IF NOT EXISTS jobs_catalog;
   CREATE SCHEMA IF NOT EXISTS application_pipeline;
   CREATE SCHEMA IF NOT EXISTS interview_calendar;
   CREATE SCHEMA IF NOT EXISTS social_network;
   CREATE SCHEMA IF NOT EXISTS recommendation_engine;
   CREATE SCHEMA IF NOT EXISTS billing_entitlement;
   CREATE SCHEMA IF NOT EXISTS notification_dispatch;
   CREATE SCHEMA IF NOT EXISTS governance_audit;
   ```
2. **Add Outbox & Inbox Tables**:
   - Execute outbox and inbox table DDL across all domain schemas.
3. **Add Kafka Configuration**:
   - Spin up Kafka 3.x cluster in `docker-compose.enterprise.yml`.
   - Add Kafka producer/consumer configuration to `hyrrapp-common`.

### Phase 3: Extraction of Identity & Member Profile Services (Days 21–35)
1. **Create `services/hyrrapp-identity-service`**:
   - Port `com.hyrrapp.modules.auth` and `com.hyrrapp.modules.identity`.
   - Connect to `hyrrapp_iam_db`.
   - Publish `MemberRegisteredEvent` to Kafka `identity.member.v1`.
   - Update `hyrrapp-gateway` route registry to dispatch `/api/v1/auth/**` to `http://hyrrapp-identity-service:8081`.
2. **Create `services/hyrrapp-profile-service`**:
   - Port `com.hyrrapp.modules.user`, `com.hyrrapp.modules.candidate`, `com.hyrrapp.modules.preference`.
   - Connect to `hyrrapp_profile_db`.
   - Replace physical `@ManyToOne` references to `User` with scalar `Long userId`.
   - Update `hyrrapp-gateway` route registry to dispatch `/api/v1/profiles/**` to `http://hyrrapp-profile-service:8084`.

### Phase 4: Extraction of Company, Jobs & Application Services (Days 36–55)
1. **Create `services/hyrrapp-company-service` (Port 8088)**:
   - Port `modules.company`, `modules.hiringmanager`.
   - Expose `/internal/v1/companies/{id}/status` for internal company validations.
2. **Create `services/hyrrapp-job-service` (Port 8085)**:
   - Port `modules.jobs`.
   - On job publish -> writes to outbox -> Kafka topic `jobs.lifecycle.v1`.
3. **Create `services/hyrrapp-application-service` (Port 8086)**:
   - Port `modules.application`, `modules.recruiter`.
   - On application submit -> stores application + publishes `ApplicationSubmittedEvent` to Kafka.
   - `NotificationService` consumes event and dispatches recruiter email alert.

### Phase 5: Extraction of Interview, Social, Governance & Recommendations (Days 56–75)
1. **Create `services/hyrrapp-interview-service` (Port 8089)**:
   - Port `modules.interview`, `modules.calendar`, `modules.interviewer`.
2. **Create `services/hyrrapp-social-service` (Port 8090)**:
   - Port `modules.follow`, `modules.communications`, `modules.websocket`, `modules.dashboard`.
3. **Create `services/hyrrapp-governance-service` (Port 8091)**:
   - Port `modules.superadmin`, `modules.automation`, `modules.featureflag`, `modules.integration`.
4. **Create `services/hyrrapp-recommendation-service` (Port 8087)**:
   - Port `modules.recommendation`.
   - Consumes `JobPostingPublishedEvent` and `ProfileUpdatedEvent` from Kafka to recalculate match vectors in background.
5. **Deploy `services/hyrrapp-search-service` (Port 8092)**:
   - Port `modules.search`, `modules.analytics`.
   - Ingest job listings and candidate profiles via Kafka into Elasticsearch indices for faceted sub-millisecond searches.

### Phase 6: Monolith Decommissioning & Kubernetes Go-Live (Days 76–90)
1. Shut down the monolith container (`hyrrapp-core-backend`).
2. Verify all gateway routes successfully point to extracted microservices.
3. Deploy Kubernetes production manifests with:
   - Istio service mesh for mutual TLS.
   - Horizontal Pod Autoscalers (HPA) targeting 70% CPU/Memory threshold.
   - Prometheus & Grafana alerts for error rates exceeding 0.1%.

---

## 11. Enterprise Docker Compose Topology (`docker-compose.enterprise.yml`)

```yaml
version: '3.8'

networks:
  hyrrapp-mesh:
    driver: bridge

volumes:
  postgres_iam_data:
  postgres_profile_data:
  postgres_company_data:
  postgres_jobs_data:
  postgres_app_data:
  postgres_billing_data:
  postgres_notif_data:
  kafka_data:
  redis_data:

services:
  # Distributed Event Backbone: Apache Kafka (KRaft mode - no Zookeeper required)
  kafka:
    image: confluentinc/cp-kafka:7.5.0
    container_name: hyrrapp-kafka
    networks:
      - hyrrapp-mesh
    ports:
      - "9092:9092"
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: 'CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT'
      KAFKA_ADVERTISED_LISTENERS: 'PLAINTEXT://kafka:29092,PLAINTEXT_HOST://localhost:9092'
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      KAFKA_PROCESS_ROLES: 'broker,controller'
      KAFKA_CONTROLLER_QUORUM_VOTERS: '1@kafka:29093'
      KAFKA_LISTENERS: 'PLAINTEXT://0.0.0.0:29092,CONTROLLER://0.0.0.0:29093,PLAINTEXT_HOST://0.0.0.0:9092'
      KAFKA_INTER_BROKER_LISTENER_NAME: 'PLAINTEXT'
      KAFKA_CONTROLLER_LISTENER_NAMES: 'CONTROLLER'
      CLUSTER_ID: 'MkU3OEVBNTcwNTJENDM2Qk'
    volumes:
      - kafka_data:/var/lib/kafka/data

  # Shared In-Memory Cache & Rate Limiting
  redis-cluster:
    image: redis:7-alpine
    container_name: hyrrapp-redis
    networks:
      - hyrrapp-mesh
    ports:
      - "6379:6379"
    volumes:
      - redis_data:/data
    command: ["redis-server", "--appendonly", "yes", "--maxmemory", "512mb", "--maxmemory-policy", "allkeys-lru"]

  # Edge API Gateway
  hyrrapp-gateway:
    build:
      context: ./services/hyrrapp-gateway
      dockerfile: Dockerfile
    container_name: hyrrapp-gateway
    networks:
      - hyrrapp-mesh
    ports:
      - "8080:8080"
    environment:
      SERVER_PORT: 8080
      SPRING_DATA_REDIS_HOST: redis-cluster
      KAFKA_BOOTSTRAP_SERVERS: kafka:29092
      HYRRAPP_SERVICES_IAM_URL: http://hyrrapp-identity-service:8081
      HYRRAPP_SERVICES_PROFILE_URL: http://hyrrapp-profile-service:8084
      HYRRAPP_SERVICES_COMPANY_URL: http://hyrrapp-company-service:8088
      HYRRAPP_SERVICES_JOBS_URL: http://hyrrapp-job-service:8085
      HYRRAPP_SERVICES_APP_URL: http://hyrrapp-application-service:8086
      HYRRAPP_SERVICES_INTERVIEW_URL: http://hyrrapp-interview-service:8089
      HYRRAPP_SERVICES_SOCIAL_URL: http://hyrrapp-social-service:8090
      HYRRAPP_SERVICES_RECOMMENDATION_URL: http://hyrrapp-recommendation-service:8087
      HYRRAPP_SERVICES_BILLING_URL: http://hyrrapp-billing-service:8083
      HYRRAPP_SERVICES_NOTIFICATION_URL: http://hyrrapp-notification-service:8082
      HYRRAPP_SERVICES_GOVERNANCE_URL: http://hyrrapp-governance-service:8091
      HYRRAPP_SERVICES_SEARCH_URL: http://hyrrapp-search-service:8092
    depends_on:
      - kafka
      - redis-cluster

  # Domain Services Declaration Pattern
  hyrrapp-identity-service:
    build:
      context: ./services/hyrrapp-identity-service
      dockerfile: Dockerfile
    container_name: hyrrapp-identity-service
    networks:
      - hyrrapp-mesh
    ports:
      - "8081:8081"
    environment:
      SERVER_PORT: 8081
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres-iam:5432/hyrrapp_iam_db
      SPRING_KAFKA_BOOTSTRAP_SERVERS: kafka:29092
      SPRING_DATA_REDIS_HOST: redis-cluster

  postgres-iam:
    image: postgres:16-alpine
    container_name: postgres-iam
    networks:
      - hyrrapp-mesh
    environment:
      POSTGRES_DB: hyrrapp_iam_db
      POSTGRES_USER: iam_service_user
      POSTGRES_PASSWORD: ${IAM_DB_PASSWORD:-iam_secure_pass_2026}
    volumes:
      - postgres_iam_data:/var/lib/postgresql/data
```

---

## 12. Verification, Quality Gates & SRE Operational Readiness

### 1. Consumer-Driven Contract Verification (Pact Framework)
- Every microservice exports its OpenAPI 3.1 specification on build.
- Consumer-driven contract tests via Pact verify that changes in provider services (e.g., `IdentityService`) do not break consumers (`ProfileService`, `Gateway`). CI automatically blocks deployment on contract violation.

### 2. Service Level Objectives (SLOs) & Error Budgets
| Service | Journey / Operation | Availability SLO | Latency SLO (P95) | Latency SLO (P99) | Error Budget (Monthly) |
|---|---|---|---|---|---|
| `hyrrapp-gateway` | Edge HTTP Ingress | 99.99% | < 25 ms | < 50 ms | 4.3 minutes downtime |
| `identity-service` | User Login & Token Verification | 99.95% | < 50 ms | < 120 ms | 21.6 minutes downtime |
| `job-service` | Public Job Details Fetch | 99.9% | < 40 ms | < 90 ms | 43.2 minutes downtime |
| `application-service`| Candidate Application Submit | 99.9% | < 150 ms | < 300 ms | 43.2 minutes downtime |
| `billing-service` | Payment Webhook Reconciliation | 99.99% | < 100 ms | < 250 ms | 4.3 minutes downtime |
| `notification-svc` | Outbound Transactional Alert | 99.5% | < 800 ms | < 2000 ms | 3.6 hours downtime |

### 3. Chaos Engineering Drill (Resilience Certification)
- **Container Kill Drill:** Randomly terminating `hyrrapp-notification-service` or `hyrrapp-recommendation-service` during peak load must produce **0% failed job applications** at the edge gateway.
- **Network Partition Drill:** Simulating a 5-second network drop between `application-service` and Kafka verifies that outbox events accumulate safely in `outbox_events` and flush completely upon reconnection with zero message loss.
