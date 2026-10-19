# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 05: DATA ACCESS & REPOSITORY LAYER SPECIFICATION

### 1. Spring Data JPA Repositories Inventory

#### A. UserRecommendationPreferenceRepository
* **Entity**: `UserRecommendationPreference`
* **Query Methods**:
  - `Optional<UserRecommendationPreference> findByUserId(Long userId)`: Primary resolution method for effective user preferences.
  - `boolean existsByUserId(Long userId)`: Lightweight check for preference initialization.
  - `void deleteByUserId(Long userId)`: Account-deletion and preference-reset handler.

#### B. RecommendationHistoryRepository
* **Entity**: `RecommendationHistory`
* **Query Methods**:
  - `Page<RecommendationHistory> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable)`: Bounded pagination of user recommendation delivery history.
  - `Page<RecommendationHistory> findByUserIdAndCategoryOrderByCreatedAtDesc(Long userId, RecommendationCategory category, Pageable pageable)`: Category-filtered pagination.
  - `List<RecommendationHistory> findByUserIdAndTrackingId(Long userId, String trackingId)`: Retrieves batch recommendations for a given delivery tracking UUID.
  - `@Modifying @Query("DELETE FROM RecommendationHistory h WHERE h.expiresAt < :cutoff") int deleteExpiredHistory(LocalDateTime cutoff)`: High-performance batch purge.
  - `long countByUserId(Long userId)`: Audit counter.

#### C. RecommendationImpressionRepository (Extended in Module 05)
* **Entity**: `RecommendationImpression`
* **Added Query Method**:
  - `@Modifying @Query("DELETE FROM RecommendationImpression i WHERE i.createdAt < :cutoff") int deleteOldImpressions(LocalDateTime cutoff)`: Automated impression retention cleanup.

---

### 2. Transaction Boundaries & Performance Guarantees
* **Read Queries**: Annotated with `@Transactional(readOnly = true)` to avoid Hibernate dirty-checking overhead.
* **Mutations**: Scoped to targeted `@Transactional` boundaries.
* **Pagination Safety**: All user-facing history queries strictly enforce a server-side maximum page size limit of 100 items (`MAX_PAGE_SIZE = 100`) to prevent unbounded memory allocation or denial-of-service attempts.
