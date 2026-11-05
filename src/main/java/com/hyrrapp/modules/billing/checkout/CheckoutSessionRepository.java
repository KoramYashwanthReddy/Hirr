package com.hyrrapp.modules.billing.checkout;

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
public interface CheckoutSessionRepository extends JpaRepository<CheckoutSessionEntity, Long> {

    Optional<CheckoutSessionEntity> findByCheckoutReference(String checkoutReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CheckoutSessionEntity c WHERE c.checkoutReference = :checkoutReference")
    Optional<CheckoutSessionEntity> findByCheckoutReferenceForUpdate(@Param("checkoutReference") String checkoutReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CheckoutSessionEntity c WHERE c.providerOrderId = :providerOrderId")
    Optional<CheckoutSessionEntity> findByProviderOrderIdForUpdate(@Param("providerOrderId") String providerOrderId);

    Optional<CheckoutSessionEntity> findByIdempotencyKeyAndBillingAccountId(String idempotencyKey, Long billingAccountId);

    Page<CheckoutSessionEntity> findByBillingAccountId(Long billingAccountId, Pageable pageable);

    Page<CheckoutSessionEntity> findByUserId(Long userId, Pageable pageable);

    Page<CheckoutSessionEntity> findByCompanyId(Long companyId, Pageable pageable);

    Optional<CheckoutSessionEntity> findByProviderOrderId(String providerOrderId);

    Optional<CheckoutSessionEntity> findByPaymentTransactionId(Long paymentTransactionId);

    @Query("SELECT c FROM CheckoutSessionEntity c WHERE c.status IN :statuses AND c.expiresAt < :now")
    List<CheckoutSessionEntity> findExpiredSessions(
            @Param("statuses") List<CheckoutStatus> statuses,
            @Param("now") LocalDateTime now
    );
}
