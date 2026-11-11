package com.hyrrapp.modules.referral.linking.repository;

import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralApplicationLinkageHistoryRepository extends JpaRepository<ReferralApplicationLinkageHistoryEntity, Long> {

    List<ReferralApplicationLinkageHistoryEntity> findByLinkageIdOrderByCreatedAtDesc(Long linkageId);
}

