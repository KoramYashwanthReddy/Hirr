package com.hyrrapp.modules.referral.dispute.repository;

import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralDisputeMessageRepository extends JpaRepository<ReferralDisputeMessageEntity, Long> {

    List<ReferralDisputeMessageEntity> findByDisputeIdOrderByCreatedAtAsc(Long disputeId);
}

