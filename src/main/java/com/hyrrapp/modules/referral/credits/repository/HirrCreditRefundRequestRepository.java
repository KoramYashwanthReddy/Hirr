package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditRefundRequestEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRefundRequestStatus;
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
public interface HirrCreditRefundRequestRepository extends JpaRepository<HirrCreditRefundRequestEntity, Long> {

    Optional<HirrCreditRefundRequestEntity> findByRequestReference(String requestReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM HirrCreditRefundRequestEntity r WHERE r.requestReference = :requestReference")
    Optional<HirrCreditRefundRequestEntity> findWithLockByRequestReference(
            @Param("requestReference") String requestReference
    );

    Optional<HirrCreditRefundRequestEntity> findByIdempotencyKey(String idempotencyKey);

    List<HirrCreditRefundRequestEntity> findByOriginalOperationReferenceOrderByCreatedAtDesc(String originalOperationReference);

    List<HirrCreditRefundRequestEntity> findByOriginalAwardReferenceOrderByCreatedAtDesc(String originalAwardReference);

    List<HirrCreditRefundRequestEntity> findByOriginalLedgerTxReferenceOrderByCreatedAtDesc(String originalLedgerTxReference);

    Page<HirrCreditRefundRequestEntity> findByAccountPositionIdOrderByCreatedAtDesc(Long accountPositionId, Pageable pageable);

    Page<HirrCreditRefundRequestEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    Page<HirrCreditRefundRequestEntity> findByOwnerUserIdOrderByCreatedAtDesc(Long ownerUserId, Pageable pageable);

    Page<HirrCreditRefundRequestEntity> findByRequestStatusOrderByCreatedAtDesc(CreditRefundRequestStatus requestStatus, Pageable pageable);
}

