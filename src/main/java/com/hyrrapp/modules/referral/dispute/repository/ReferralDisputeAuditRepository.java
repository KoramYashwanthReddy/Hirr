package com.hyrrapp.modules.referral.dispute.repository;

import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralDisputeAuditRepository extends JpaRepository<ReferralDisputeAuditEntity, Long> {

    List<ReferralDisputeAuditEntity> findByDisputeIdOrderByCreatedAtDesc(Long disputeId);
}

