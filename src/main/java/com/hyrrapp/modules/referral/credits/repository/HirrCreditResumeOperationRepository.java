package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditResumeOperationEntity;
import com.hyrrapp.modules.referral.credits.enums.ResumeCreditOperationType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HirrCreditResumeOperationRepository extends JpaRepository<HirrCreditResumeOperationEntity, Long> {

    Optional<HirrCreditResumeOperationEntity> findByOperationReference(String operationReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM HirrCreditResumeOperationEntity o WHERE o.operationReference = :operationReference")
    Optional<HirrCreditResumeOperationEntity> findWithLockByOperationReference(@Param("operationReference") String operationReference);

    Optional<HirrCreditResumeOperationEntity> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM HirrCreditResumeOperationEntity o WHERE o.idempotencyKey = :idempotencyKey")
    Optional<HirrCreditResumeOperationEntity> findWithLockByIdempotencyKey(@Param("idempotencyKey") String idempotencyKey);

    Optional<HirrCreditResumeOperationEntity> findByProcessingJobKey(String processingJobKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM HirrCreditResumeOperationEntity o WHERE o.processingJobKey = :processingJobKey")
    Optional<HirrCreditResumeOperationEntity> findWithLockByProcessingJobKey(@Param("processingJobKey") String processingJobKey);

    Page<HirrCreditResumeOperationEntity> findByOwnerUserIdOrderByCreatedAtDesc(Long ownerUserId, Pageable pageable);

    List<HirrCreditResumeOperationEntity> findByOwnerUserIdAndDocumentIdOrderByCreatedAtDesc(Long ownerUserId, Long documentId);

    Optional<HirrCreditResumeOperationEntity> findTopByOwnerUserIdAndDocumentIdAndOperationTypeOrderByCreatedAtDesc(
            Long ownerUserId,
            Long documentId,
            ResumeCreditOperationType operationType
    );
}

