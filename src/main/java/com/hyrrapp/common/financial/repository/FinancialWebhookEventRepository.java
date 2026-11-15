package com.hyrrapp.common.financial.repository;

import com.hyrrapp.common.financial.entity.FinancialWebhookEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FinancialWebhookEventRepository extends JpaRepository<FinancialWebhookEventEntity, Long> {

    Optional<FinancialWebhookEventEntity> findByEventId(String eventId);

    Optional<FinancialWebhookEventEntity> findByProviderEventId(String providerEventId);

    List<FinancialWebhookEventEntity> findAllByOrderByReceivedAtDesc();
}

