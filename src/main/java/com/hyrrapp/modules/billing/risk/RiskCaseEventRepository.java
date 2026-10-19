package com.hyrrapp.modules.billing.risk;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RiskCaseEventRepository extends JpaRepository<RiskCaseEventEntity, Long> {

    List<RiskCaseEventEntity> findByCaseIdOrderByCreatedAtDesc(String caseId);
}
