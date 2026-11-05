package com.hyrrapp.modules.cache.distributed.repository;

import com.hyrrapp.modules.cache.distributed.entity.DistributedCacheInvalidationEventEntity;
import com.hyrrapp.modules.cache.distributed.enums.InvalidationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DistributedCacheInvalidationEventRepository extends JpaRepository<DistributedCacheInvalidationEventEntity, Long> {

    Optional<DistributedCacheInvalidationEventEntity> findByInvalidationId(String invalidationId);

    List<DistributedCacheInvalidationEventEntity> findByStatusOrderByCreatedAtDesc(InvalidationStatus status);

    List<DistributedCacheInvalidationEventEntity> findTop100ByOrderByCreatedAtDesc();

    @Query("SELECT e FROM DistributedCacheInvalidationEventEntity e WHERE e.status = :status AND e.retryCount < :maxRetries ORDER BY e.createdAt ASC")
    List<DistributedCacheInvalidationEventEntity> findRetryableEvents(@Param("status") InvalidationStatus status, @Param("maxRetries") int maxRetries);

    long countByStatus(InvalidationStatus status);
}

