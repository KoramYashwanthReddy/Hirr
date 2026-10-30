# HirrApp Recruitment Architecture — Module 11
## Entity and Repository Implementation Changes

### 1. Overview of Code Modifications
To operationalize the recruitment domain foundation and database constraints, targeted additions and enhancements were made to JPA entities, enums, and Spring Data JPA repositories in `com.hyrrapp.modules.recruitment`, `com.hyrrapp.modules.application`, and `com.hyrrapp.modules.interview`.

---

### 2. Summary of Created and Modified Files

#### 2.1 Newly Created Artifacts
1. **`com.hyrrapp.modules.recruitment.enums.OfferStatus`**:
   - Enumerates legal offer lifecycle states: `DRAFT`, `PENDING_APPROVAL`, `APPROVED`, `EXTENDED`, `ACCEPTED`, `REJECTED`, `WITHDRAWN`, `EXPIRED`.
2. **`com.hyrrapp.modules.recruitment.entity.JobOffer`**:
   - Root aggregate for employment offers.
   - Enforces non-null foreign keys (`applicationId`, `jobId`, `companyId`, `candidateId`, `createdByUserId`).
   - Armed with `@Version private Long version = 1L;` for optimistic locking.
   - Contains business helpers such as `isExpired()`.
3. **`com.hyrrapp.modules.recruitment.entity.OfferTerm`**:
   - Tracks itemized compensation terms (bonuses, allowances, equity vesting, taxability).
4. **`com.hyrrapp.modules.recruitment.entity.OfferNegotiation`**:
   - Tracks iterative candidate-employer negotiations, counter-offers, round numbers, and rationale.
5. **`com.hyrrapp.modules.recruitment.repository.JobOfferRepository`**:
   - Exposes tenant-isolated query methods:
     - `Optional<JobOffer> findByIdAndCompanyId(Long id, Long companyId)`
     - `Optional<JobOffer> findByApplicationIdAndCompanyId(Long applicationId, Long companyId)`
     - `Page<JobOffer> findByCompanyIdAndStatus(Long companyId, OfferStatus status, Pageable pageable)`
     - `long countByCompanyIdAndStatus(Long companyId, OfferStatus status)`
     - `List<JobOffer> findByCandidateId(Long candidateId)`

#### 2.2 Modified Existing Entities & Repositories
1. **`com.hyrrapp.modules.interview.entity.Interview`**:
   - Added `@Column(name = "company_id") private Long companyId;`.
   - Added `@Version @Column(name = "version", nullable = false) private Long version = 1L;`.
   - Updated `@PrePersist protected void onCreate()` to auto-derive `companyId` from `application.getCompanyId()` if not explicitly supplied.
   - Added index annotations for `company_id`.
2. **`com.hyrrapp.modules.interview.repository.InterviewRepository`**:
   - Added tenant-isolated accessors:
     - `Optional<Interview> findByIdAndCompanyId(Long id, Long companyId)`
     - `List<Interview> findByCompanyIdAndApplicationId(Long companyId, Long applicationId)`
3. **`com.hyrrapp.modules.application.repository.JobApplicationRepository`**:
   - Added tenant isolation queries:
     - `Optional<JobApplication> findByIdAndCompanyId(Long id, Long companyId)`
     - `boolean existsByIdAndCompanyId(Long id, Long companyId)`
   - Added cooldown query helper:
     - `Optional<JobApplication> findTopByJobIdAndUserIdOrderByCreatedAtDesc(Long jobId, Long userId)`
4. **`com.hyrrapp.modules.recruitment.entity.HiringDecision`**:
   - Added `@Version @Column(name = "version", nullable = false) private Long version = 1L;`.
5. **`com.hyrrapp.modules.recruitment.repository.HiringDecisionRepository`**:
   - Added tenant isolation accessors:
     - `Optional<HiringDecision> findByIdAndCompanyId(Long id, Long companyId)`
     - `Optional<HiringDecision> findByApplicationIdAndCompanyId(Long applicationId, Long companyId)`

---

### 3. Concurrency and Locking Semantics
All mutable recruitment domain entities now feature JPA `@Version` optimistic locking:
```java
@Version
@Column(name = "version", nullable = false)
@Builder.Default
private Long version = 1L;
```
When two concurrent operations attempt to modify the same entity (e.g., simultaneous candidate status update or concurrent interviewer feedback submission), Hibernate verifies that the entity version matches the database record. If an update conflict occurs, Spring throws an `ObjectOptimisticLockingFailureException`, preventing lost updates and silent state corruption.
