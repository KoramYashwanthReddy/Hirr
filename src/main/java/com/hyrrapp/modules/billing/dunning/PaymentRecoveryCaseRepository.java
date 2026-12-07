package com.hyrrapp.modules.billing.dunning;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRecoveryCaseRepository extends JpaRepository<PaymentRecoveryCaseEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM PaymentRecoveryCaseEntity c WHERE c.id = :id")
    Optional<PaymentRecoveryCaseEntity> findByIdForUpdate(@Param("id") Long id);

    Optional<PaymentRecoveryCaseEntity> findByRecoveryCaseRef(String recoveryCaseRef);

    Optional<PaymentRecoveryCaseEntity> findTopBySubscriptionIdAndStatusInOrderByCreatedAtDesc(
            Long subscriptionId, Collection<RecoveryStatus> statuses
    );

    List<PaymentRecoveryCaseEntity> findBySubscriptionIdOrderByCreatedAtDesc(Long subscriptionId);

    List<PaymentRecoveryCaseEntity> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    @Query("SELECT c FROM PaymentRecoveryCaseEntity c WHERE c.status = :status AND c.nextRetryAt <= :now AND (c.lockedUntil IS NULL OR c.lockedUntil < :now) ORDER BY c.nextRetryAt ASC")
    List<PaymentRecoveryCaseEntity> findDueCasesForExecution(
            @Param("status") RecoveryStatus status,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    @Query("SELECT c FROM PaymentRecoveryCaseEntity c WHERE c.status = 'PROCESSING' AND c.lockedUntil IS NOT NULL AND c.lockedUntil < :now")
    List<PaymentRecoveryCaseEntity> findAbandonedProcessingLeases(
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    @Query("SELECT c FROM PaymentRecoveryCaseEntity c WHERE " +
           "(:status IS NULL OR c.status = :status) AND " +
           "(:category IS NULL OR c.failureCategory = :category) AND " +
           "(:search IS NULL OR LOWER(c.recoveryCaseRef) LIKE :search " +
           "OR CAST(c.subscriptionId AS string) LIKE :search)")
    Page<PaymentRecoveryCaseEntity> filterRecoveryCases(
            @Param("status") RecoveryStatus status,
            @Param("category") PaymentFailureCategory category,
            @Param("search") String search,
            Pageable pageable
    );

    long countByStatus(RecoveryStatus status);

    long countByStatusIn(Collection<RecoveryStatus> statuses);

    long countByCustomerActionRequiredTrueAndStatusNot(RecoveryStatus terminalStatus);
}
