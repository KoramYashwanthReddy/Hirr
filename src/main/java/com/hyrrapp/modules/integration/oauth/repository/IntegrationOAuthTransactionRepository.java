package com.hyrrapp.modules.integration.oauth.repository;

import com.hyrrapp.modules.integration.oauth.entity.IntegrationOAuthTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface IntegrationOAuthTransactionRepository extends JpaRepository<IntegrationOAuthTransaction, Long> {

    Optional<IntegrationOAuthTransaction> findByState(String state);

    Optional<IntegrationOAuthTransaction> findByTransactionId(String transactionId);

    void deleteByExpiresAtBefore(LocalDateTime dateTime);
}
