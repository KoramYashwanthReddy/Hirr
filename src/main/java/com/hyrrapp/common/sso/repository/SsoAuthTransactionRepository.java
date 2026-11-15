package com.hyrrapp.common.sso.repository;

import com.hyrrapp.common.sso.entity.SsoAuthTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface SsoAuthTransactionRepository extends JpaRepository<SsoAuthTransactionEntity, Long> {
    Optional<SsoAuthTransactionEntity> findByState(String state);
    Optional<SsoAuthTransactionEntity> findByTransactionId(String transactionId);
    void deleteByExpiresAtBefore(Instant now);
}

