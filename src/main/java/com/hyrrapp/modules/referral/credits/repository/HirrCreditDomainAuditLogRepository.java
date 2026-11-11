package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditDomainAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HirrCreditDomainAuditLogRepository extends JpaRepository<HirrCreditDomainAuditLogEntity, Long> {

    List<HirrCreditDomainAuditLogEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<HirrCreditDomainAuditLogEntity> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, Long entityId);
}

