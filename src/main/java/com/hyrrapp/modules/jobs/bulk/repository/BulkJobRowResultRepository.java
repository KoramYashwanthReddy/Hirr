package com.hyrrapp.modules.jobs.bulk.repository;

import com.hyrrapp.modules.jobs.bulk.entity.BulkJobRowResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BulkJobRowResultRepository extends JpaRepository<BulkJobRowResult, Long> {

    List<BulkJobRowResult> findByBatchIdOrderByRowNumberAsc(Long batchId);

    Page<BulkJobRowResult> findByBatchIdOrderByRowNumberAsc(Long batchId, Pageable pageable);

    long countByBatchId(Long batchId);
}
