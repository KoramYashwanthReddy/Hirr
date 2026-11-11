package com.hyrrapp.modules.billing.cache;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CacheInvalidationAuditRepository extends JpaRepository<CacheInvalidationAuditEntity, Long> {
    Optional<CacheInvalidationAuditEntity> findByInvalidationId(String invalidationId);

    List<CacheInvalidationAuditEntity> findTop20ByOrderByCreatedAtDesc();

    Page<CacheInvalidationAuditEntity> findByCacheCategoryOrderByCreatedAtDesc(CacheCategory category, Pageable pageable);

    long countByStatus(String status);

    Page<CacheInvalidationAuditEntity> findByStatusAndRetryCountLessThanOrderByCreatedAtAsc(
            String status, int retryCount, Pageable pageable);
}
