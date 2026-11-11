package com.hyrrapp.modules.referral.distribution.repository;

import com.hyrrapp.modules.referral.distribution.entity.DistributionAuditLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DistributionAuditLogRepository extends JpaRepository<DistributionAuditLogEntity, Long> {

    List<DistributionAuditLogEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Page<DistributionAuditLogEntity> findByCompanyIdAndCampaignIdOrderByCreatedAtDesc(Long companyId, Long campaignId, Pageable pageable);
}

