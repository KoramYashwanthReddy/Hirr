package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.NotificationDigestBatch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface NotificationDigestBatchRepository extends JpaRepository<NotificationDigestBatch, Long> {

    Optional<NotificationDigestBatch> findByBatchKey(String batchKey);

    Page<NotificationDigestBatch> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    @Query("SELECT b FROM NotificationDigestBatch b WHERE b.userId = :userId AND (:tenantId IS NULL OR b.tenantId IS NULL OR b.tenantId = :tenantId) ORDER BY b.createdAt DESC")
    Page<NotificationDigestBatch> findTenantSafeByUserId(@Param("userId") Long userId, @Param("tenantId") Long tenantId, Pageable pageable);

    Optional<NotificationDigestBatch> findByIdAndUserId(Long id, Long userId);
}

