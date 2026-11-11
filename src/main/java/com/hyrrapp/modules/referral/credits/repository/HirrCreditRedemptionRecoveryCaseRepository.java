package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditRedemptionRecoveryCaseEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionRecoveryState;
import com.hyrrapp.modules.referral.credits.enums.CreditRedemptionWorkflowType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface HirrCreditRedemptionRecoveryCaseRepository
        extends JpaRepository<HirrCreditRedemptionRecoveryCaseEntity, Long> {

    Optional<HirrCreditRedemptionRecoveryCaseEntity> findByCaseReference(String caseReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM HirrCreditRedemptionRecoveryCaseEntity c WHERE c.caseReference = :caseReference")
    Optional<HirrCreditRedemptionRecoveryCaseEntity> findWithLockByCaseReference(
            @Param("caseReference") String caseReference
    );

    Optional<HirrCreditRedemptionRecoveryCaseEntity> findByWorkflowTypeAndOperationReference(
            CreditRedemptionWorkflowType workflowType,
            String operationReference
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM HirrCreditRedemptionRecoveryCaseEntity c WHERE c.workflowType = :workflowType AND c.operationReference = :operationReference")
    Optional<HirrCreditRedemptionRecoveryCaseEntity> findWithLockByWorkflowTypeAndOperationReference(
            @Param("workflowType") CreditRedemptionWorkflowType workflowType,
            @Param("operationReference") String operationReference
    );

    Optional<HirrCreditRedemptionRecoveryCaseEntity> findByOperationReference(String operationReference);

    Page<HirrCreditRedemptionRecoveryCaseEntity> findByCompanyIdOrderByUpdatedAtDesc(Long companyId, Pageable pageable);

    Page<HirrCreditRedemptionRecoveryCaseEntity> findByOwnerUserIdOrderByUpdatedAtDesc(Long ownerUserId, Pageable pageable);

    Page<HirrCreditRedemptionRecoveryCaseEntity> findByRecoveryStateOrderByUpdatedAtDesc(
            CreditRedemptionRecoveryState recoveryState,
            Pageable pageable
    );

    @Query("SELECT c FROM HirrCreditRedemptionRecoveryCaseEntity c WHERE c.recoveryState IN :states AND (c.nextRetryAt IS NULL OR c.nextRetryAt <= :now) ORDER BY c.updatedAt ASC")
    List<HirrCreditRedemptionRecoveryCaseEntity> findDueForRecovery(
            @Param("states") List<CreditRedemptionRecoveryState> states,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    long countByRecoveryState(CreditRedemptionRecoveryState recoveryState);

    List<HirrCreditRedemptionRecoveryCaseEntity> findByRecoveryState(CreditRedemptionRecoveryState recoveryState);

    long countByCompanyIdAndRecoveryState(Long companyId, CreditRedemptionRecoveryState recoveryState);
}

