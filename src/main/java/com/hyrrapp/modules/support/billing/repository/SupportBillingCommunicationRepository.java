package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportBillingCommunicationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportBillingCommunicationRepository extends JpaRepository<SupportBillingCommunicationEntity, Long> {

    List<SupportBillingCommunicationEntity> findByCaseIdOrderByCreatedAtAsc(Long caseId);

    List<SupportBillingCommunicationEntity> findByCaseIdAndIsVisibleToCustomerTrueOrderByCreatedAtAsc(Long caseId);

    long countByCaseId(Long caseId);
}

