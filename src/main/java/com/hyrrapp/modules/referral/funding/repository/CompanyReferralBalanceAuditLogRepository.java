package com.hyrrapp.modules.referral.funding.repository;

import com.hyrrapp.modules.referral.funding.entity.CompanyReferralBalanceAuditLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanyReferralBalanceAuditLogRepository extends JpaRepository<CompanyReferralBalanceAuditLogEntity, Long> {

    Optional<CompanyReferralBalanceAuditLogEntity> findByAuditUuid(String auditUuid);

    Page<CompanyReferralBalanceAuditLogEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    Page<CompanyReferralBalanceAuditLogEntity> findByFundingAccountIdOrderByCreatedAtDesc(Long fundingAccountId, Pageable pageable);
}

