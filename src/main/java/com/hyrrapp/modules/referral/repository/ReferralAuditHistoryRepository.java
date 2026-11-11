package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralAuditHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralAuditHistoryRepository extends JpaRepository<ReferralAuditHistoryEntity, Long> {

    List<ReferralAuditHistoryEntity> findByFindingIdOrderByCreatedAtDesc(Long findingId);

    List<ReferralAuditHistoryEntity> findTop50ByOrderByCreatedAtDesc();
}

