package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportTransactionInvestigationEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportTransactionInvestigationEventRepository extends JpaRepository<SupportTransactionInvestigationEventEntity, Long> {

    List<SupportTransactionInvestigationEventEntity> findByInvestigationIdOrderByCreatedAtDesc(Long investigationId);

    List<SupportTransactionInvestigationEventEntity> findByTransactionIdOrderByCreatedAtDesc(Long transactionId);
}

