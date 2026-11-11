package com.hyrrapp.modules.referral.escrow.repository;

import com.hyrrapp.modules.referral.escrow.entity.ReferralEscrowAuditLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralEscrowAuditLogRepository extends JpaRepository<ReferralEscrowAuditLogEntity, Long> {

    Page<ReferralEscrowAuditLogEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<ReferralEscrowAuditLogEntity> findByCompanyIdAndAllocationId(Long companyId, Long allocationId, Pageable pageable);

    List<ReferralEscrowAuditLogEntity> findByAllocationIdOrderByCreatedAtDesc(Long allocationId);
}

