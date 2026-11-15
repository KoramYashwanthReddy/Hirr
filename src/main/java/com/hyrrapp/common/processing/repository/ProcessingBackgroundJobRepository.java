package com.hyrrapp.common.processing.repository;

import com.hyrrapp.common.processing.entity.ProcessingBackgroundJobEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProcessingBackgroundJobRepository extends JpaRepository<ProcessingBackgroundJobEntity, Long> {

    Optional<ProcessingBackgroundJobEntity> findByJobId(String jobId);

    Optional<ProcessingBackgroundJobEntity> findByIdempotencyKey(String idempotencyKey);

    List<ProcessingBackgroundJobEntity> findByStatusOrderByPriorityDescCreatedAtAsc(
            String status, Pageable pageable);

    List<ProcessingBackgroundJobEntity> findByTenantIdOrderByCreatedAtDesc(Long tenantId);

    List<ProcessingBackgroundJobEntity> findAllByOrderByCreatedAtDesc();

    long countByStatus(String status);

    long countByTenantId(Long tenantId);
}

