package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationBulkOperation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface VerificationBulkOperationRepository extends JpaRepository<VerificationBulkOperation, Long> {

    Optional<VerificationBulkOperation> findByOperationId(String operationId);

    Optional<VerificationBulkOperation> findByIdempotencyKeyAndInitiatedByEmail(String idempotencyKey, String initiatedByEmail);

    Page<VerificationBulkOperation> findByInitiatedByEmailOrderByCreatedAtDesc(String initiatedByEmail, Pageable pageable);

    List<VerificationBulkOperation> findByInitiatedBy_IdOrderByCreatedAtDesc(Long initiatedByUserId);
}
