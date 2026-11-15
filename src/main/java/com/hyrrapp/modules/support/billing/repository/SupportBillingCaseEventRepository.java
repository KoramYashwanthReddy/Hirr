package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportBillingCaseEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportBillingCaseEventRepository extends JpaRepository<SupportBillingCaseEventEntity, Long> {

    List<SupportBillingCaseEventEntity> findByCaseIdOrderByCreatedAtDesc(Long caseId);

    long countByCaseId(Long caseId);
}

