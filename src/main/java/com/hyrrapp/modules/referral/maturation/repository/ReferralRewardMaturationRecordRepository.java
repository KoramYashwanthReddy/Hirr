package com.hyrrapp.modules.referral.maturation.repository;

import com.hyrrapp.modules.referral.maturation.entity.ReferralRewardMaturationRecordEntity;
import com.hyrrapp.modules.referral.maturation.enums.MaturationRecordStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralRewardMaturationRecordRepository extends JpaRepository<ReferralRewardMaturationRecordEntity, Long> {

    Optional<ReferralRewardMaturationRecordEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<ReferralRewardMaturationRecordEntity> findByMaturationReference(String maturationReference);

    Optional<ReferralRewardMaturationRecordEntity> findByPayableId(Long payableId);

    Page<ReferralRewardMaturationRecordEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<ReferralRewardMaturationRecordEntity> findByCompanyIdAndStatus(
            Long companyId, MaturationRecordStatus status, Pageable pageable);
}

