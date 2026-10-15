package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationBulkItemResult;
import com.hyrrapp.modules.company.entity.VerificationBulkItemStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VerificationBulkItemResultRepository extends JpaRepository<VerificationBulkItemResult, Long> {

    Page<VerificationBulkItemResult> findByBulkOperationId(Long bulkOperationId, Pageable pageable);

    Page<VerificationBulkItemResult> findByBulkOperationIdAndStatus(Long bulkOperationId, VerificationBulkItemStatus status, Pageable pageable);

    List<VerificationBulkItemResult> findByBulkOperationIdAndRetryEligibleTrue(Long bulkOperationId);

    List<VerificationBulkItemResult> findByBulkOperationId(Long bulkOperationId);
}
