package com.hyrrapp.billing.repository;

import com.hyrrapp.billing.entity.PaymentRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaymentRecordRepository extends JpaRepository<PaymentRecord, Long> {

    Optional<PaymentRecord> findByIdempotencyKey(String idempotencyKey);

    Optional<PaymentRecord> findByTransactionId(String transactionId);

    Optional<PaymentRecord> findByGatewayProviderAndTransactionId(String gatewayProvider, String transactionId);
}
