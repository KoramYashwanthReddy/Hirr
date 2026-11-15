package com.hyrrapp.common.financial.repository;

import com.hyrrapp.common.financial.entity.FinancialIdempotencyKeyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface FinancialIdempotencyKeyRepository extends JpaRepository<FinancialIdempotencyKeyEntity, Long> {

    Optional<FinancialIdempotencyKeyEntity> findByIdempotencyKeyAndScope(String idempotencyKey, String scope);

    void deleteByExpiresAtBefore(Instant expiryTime);
}

