package com.hyrrapp.modules.jobs.bulk.repository;

import com.hyrrapp.modules.jobs.bulk.entity.BulkJobBatch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BulkJobBatchRepository extends JpaRepository<BulkJobBatch, Long> {

    Optional<BulkJobBatch> findByBatchReference(String batchReference);

    Page<BulkJobBatch> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    Page<BulkJobBatch> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
}
