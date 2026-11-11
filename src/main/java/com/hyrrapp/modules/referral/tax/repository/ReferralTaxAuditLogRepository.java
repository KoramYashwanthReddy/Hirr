package com.hyrrapp.modules.referral.tax.repository;

import com.hyrrapp.modules.referral.tax.entity.ReferralTaxAuditLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralTaxAuditLogRepository extends JpaRepository<ReferralTaxAuditLogEntity, Long> {

    List<ReferralTaxAuditLogEntity> findByTargetReferenceOrderByCreatedAtDesc(String targetReference);

    Page<ReferralTaxAuditLogEntity> findByCompanyId(Long companyId, Pageable pageable);
}
