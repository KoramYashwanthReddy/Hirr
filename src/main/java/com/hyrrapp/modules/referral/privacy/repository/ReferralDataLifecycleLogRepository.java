package com.hyrrapp.modules.referral.privacy.repository;

import com.hyrrapp.modules.referral.privacy.entity.ReferralDataLifecycleLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralDataLifecycleLogRepository extends JpaRepository<ReferralDataLifecycleLogEntity, Long> {

    Page<ReferralDataLifecycleLogEntity> findByOperationType(String operationType, Pageable pageable);

    List<ReferralDataLifecycleLogEntity> findByTargetUserIdOrderByCreatedAtDesc(Long targetUserId);
}

