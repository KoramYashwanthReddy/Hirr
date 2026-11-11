package com.hyrrapp.modules.referral.lifecycle.repository;

import com.hyrrapp.modules.referral.lifecycle.entity.ReferralLifecycleHistoryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralLifecycleHistoryRepository extends JpaRepository<ReferralLifecycleHistoryEntity, Long> {

    List<ReferralLifecycleHistoryEntity> findByReferralSubmissionIdOrderByOccurredAtDesc(Long referralSubmissionId);

    Page<ReferralLifecycleHistoryEntity> findByReferralSubmissionIdOrderByOccurredAtDesc(Long referralSubmissionId, Pageable pageable);

    Optional<ReferralLifecycleHistoryEntity> findByReferralSubmissionIdAndIdempotencyKey(Long referralSubmissionId, String idempotencyKey);

    Optional<ReferralLifecycleHistoryEntity> findByIdempotencyKey(String idempotencyKey);

    long countByReferralSubmissionId(Long referralSubmissionId);
}

