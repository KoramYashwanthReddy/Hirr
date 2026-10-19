package com.hyrrapp.modules.billing.dunning;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRecoveryAttemptRepository extends JpaRepository<PaymentRecoveryAttemptEntity, Long> {

    List<PaymentRecoveryAttemptEntity> findByRecoveryCaseIdOrderByAttemptNumberDesc(Long recoveryCaseId);

    Optional<PaymentRecoveryAttemptEntity> findByIdempotencyKey(String idempotencyKey);

    long countByStatus(String status);
}
