package com.hyrrapp.modules.referral.ledger.period.repository;

import com.hyrrapp.modules.referral.ledger.period.entity.ReferralFinancialPeriodAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralFinancialPeriodAuditLogRepository extends JpaRepository<ReferralFinancialPeriodAuditLogEntity, Long> {

    List<ReferralFinancialPeriodAuditLogEntity> findByFinancialPeriodIdOrderByCreatedAtDesc(Long financialPeriodId);
}

