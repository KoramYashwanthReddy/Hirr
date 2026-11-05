# Cross-Domain Coupling Register
## Comprehensive Audit of Discovered JPA Relationships, Repository Dependencies & Shared Transactions

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** MIGRATION-DELIVERABLE-02-03  
**Status:** Baseline Final  

---

## 1. Coupling Audit Methodology

Every Java class across the 30 monolith packages was scanned for architectural coupling patterns that violate microservices autonomy:
1. **JPA Cross-Domain Relationships:** Entity fields annotated with `@ManyToOne`, `@OneToOne`, `@OneToMany`, or `@ManyToMany` pointing to an entity in another domain.
2. **Repository Cross-Injection:** Spring beans injecting `@Autowired` or `@RequiredArgsConstructor` repository interfaces belonging to an external domain.
3. **Cross-Domain JPQL / SQL Joins:** Queries performing SQL `JOIN` across disparate domain tables.
4. **Shared Transaction Boundaries:** `@Transactional` methods updating records belonging to multiple domains within a single local transaction.

---

## 2. Exhaustive Coupling Register

| Coupling ID | Severity | Source Class & Location | Target Entity / Domain | Nature of Coupling | Architectural Hazard | Recommended Remediation | Target Module |
|---|---|---|---|---|---|---|---|
| **CPL-01** | **CRITICAL** | `com.hyrrapp.modules.company.entity.CompanyMember` (lines 33-39) | `com.hyrrapp.modules.auth.entity.User`, `com.hyrrapp.modules.superadmin.entity.Company` | `@ManyToOne User user`, `@ManyToOne Company company`, `@ManyToOne User invitedBy` | Prevents `CompanyService` from running in an isolated database; creates hard compile-time and runtime database foreign key dependency on IAM User and Company tables. | Replace `@ManyToOne User user` with `@Column(name = "user_id") private Long userId;`. Replace `Company company` with scalar `Long companyId`. | **Module 02 / Module 16** |
| **CPL-02** | **CRITICAL** | `com.hyrrapp.modules.user.entity.UserProfile` (lines 22-26) | `com.hyrrapp.modules.auth.entity.User` | `@OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "user_id", nullable = false) private User user;` | Binds the candidate profile schema physically to the IAM user account table; prevents independent profile database deployment. | Replace `@OneToOne User user` with `@Column(name = "user_id", nullable = false, unique = true) private Long userId;`. Identity verified via token context. | **Module 02 / Module 10** |
| **CPL-03** | **CRITICAL** | `com.hyrrapp.modules.application.entity.JobApplication` (lines 42-46, 110-112) | `com.hyrrapp.modules.auth.entity.User` | `@ManyToOne private User user;` and `@ManyToOne private User assignedRecruiter;` | Prevents candidate application pipeline from persisting records independently of IAM schema. | Replace `@ManyToOne User user` with `@Column(name = "candidate_id", nullable = false) private Long candidateId;`. Replace recruiter reference with scalar `Long assignedRecruiterId;`. | **Module 02 / Module 25** |
| **CPL-04** | **CRITICAL** | `com.hyrrapp.modules.interview.entity.Interview` (lines 40-43) | `com.hyrrapp.modules.application.entity.JobApplication` | `@ManyToOne private JobApplication application;` | Links interview scheduling physically to job application persistence; prevents interview calendar service extraction. | Replace `@ManyToOne JobApplication application` with `@Column(name = "application_id", nullable = false) private Long applicationId;`. | **Module 02 / Module 29** |
| **CPL-05** | **HIGH** | `com.hyrrapp.modules.superadmin.entity` | Multiple domains (`Company`, `JobPosting`, `Audit`) | Duplicate entity classes declared in `superadmin` package for tables owned by `company` and `jobs` domains. | Ambiguous domain ownership; potential divergent schema definitions and split-brain mutations. | Consolidate `JobPosting` into `modules.jobs` and `Company` into `modules.company`. Super Admin becomes a pure governance consumer. | **Module 02 / Module 43** |
| **CPL-06** | **HIGH** | `com.hyrrapp.modules.application.service.impl.JobApplicationServiceImpl` | `modules.notification.service.NotificationService` | Direct synchronous method call to dispatch applicant notification inside `@Transactional` submission workflow. | Notification failure or SMTP timeout causes job application submission to fail or experience latency spikes. | Publish `ApplicationSubmittedEvent` to Kafka topic `application.pipeline.v1`. Notification service consumes asynchronously. | **Module 05 / Module 28** |
| **CPL-07** | **HIGH** | `com.hyrrapp.modules.jobs.service.impl.JobPostingServiceImpl` | `modules.search.service.JobSearchService` | Synchronous invocation of search index update upon job posting publication. | Coupled transaction; search indexing failure rolls back job publication or leaves database out of sync with index. | Publish `JobPostingPublishedEvent` to Kafka topic `jobs.lifecycle.v1`. Search service updates index via consumer. | **Module 05 / Module 24** |
| **CPL-08** | **MEDIUM** | `com.hyrrapp.modules.recommendation.service.impl.MatchScoringEngineImpl` | `modules.jobs.repository`, `modules.user.repository` | Cross-repository read queries joining job posting requirements with candidate profile skills. | Requires read access to foreign domain tables; prevents recommendation service from operating on a separate database. | Recommendation service listens to `JobPostingPublishedEvent` and `ProfileUpdatedEvent` to maintain local candidate-job match vectors in `candidate_job_matches`. | **Module 02 / Module 38** |
| **CPL-09** | **MEDIUM** | `src/main/resources/schema.sql` (line 420) | Cross-domain physical DDL foreign keys | `CONSTRAINT fk_applications_user FOREIGN KEY (user_id) REFERENCES users(id)` and `CONSTRAINT fk_company_members_company FOREIGN KEY (company_id) REFERENCES companies(id)` | Physical database constraints prevent creating separate database instances for services. | Drop physical cross-schema foreign keys in migration scripts. Replace with scalar indexes (`CREATE INDEX idx_... ON ... (user_id)`). | **Module 02 (Schema Isolation)** |
| **CPL-10** | **LOW** | `services/hyrrapp-gateway/.../GatewayRouteRegistry.java` | Monolith kernel at `http://hyrrapp-core-backend:8081` | Gateway route definitions for 10 core hiring domains pointing to single core monolith target. | Single point of failure for core domains during transition. | Strangler Fig progressive route repointing as each domain service is extracted and validated. | **Modules 09, 15, 20, 24, 28, 33** |

---

## 3. Concrete Code Remediation Template

### Example: Severing CPL-01 (`CompanyMember`)
```java
// BEFORE (Coupled to IAM User and SuperAdmin Company)
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "user_id", nullable = false)
private User user;

@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "company_id", nullable = false)
private Company company;

// AFTER (Completely Autonomous Tier-1 Microservice Entity)
@Column(name = "user_id", nullable = false)
private Long userId;

@Column(name = "company_id", nullable = false)
private Long companyId;
```
