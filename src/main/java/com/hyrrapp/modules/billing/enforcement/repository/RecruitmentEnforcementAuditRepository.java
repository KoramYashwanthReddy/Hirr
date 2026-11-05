package com.hyrrapp.modules.billing.enforcement.repository;

import com.hyrrapp.modules.billing.enforcement.entity.RecruitmentEnforcementAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecruitmentEnforcementAuditRepository extends JpaRepository<RecruitmentEnforcementAuditEntity, Long> {

    List<RecruitmentEnforcementAuditEntity> findByCompanyIdOrderByEvaluatedAtDesc(Long companyId);

    List<RecruitmentEnforcementAuditEntity> findByCorrelationId(String correlationId);
}

