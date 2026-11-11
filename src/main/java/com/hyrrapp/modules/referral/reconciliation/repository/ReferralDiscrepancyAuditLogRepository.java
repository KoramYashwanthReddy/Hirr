package com.hyrrapp.modules.referral.reconciliation.repository;

import com.hyrrapp.modules.referral.reconciliation.entity.ReferralDiscrepancyAuditLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralDiscrepancyAuditLogRepository extends JpaRepository<ReferralDiscrepancyAuditLogEntity, Long> {

    List<ReferralDiscrepancyAuditLogEntity> findByDiscrepancyIdOrderByCreatedAtDesc(Long discrepancyId);

    Page<ReferralDiscrepancyAuditLogEntity> findByDiscrepancyId(Long discrepancyId, Pageable pageable);
}

