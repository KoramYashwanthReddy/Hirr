package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralRewardEligibilityEntity;
import com.hyrrapp.modules.referral.model.RewardEligibilityStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralRewardEligibilityRepository extends JpaRepository<ReferralRewardEligibilityEntity, Long> {

    Optional<ReferralRewardEligibilityEntity> findByIdAndCompanyId(Long id, Long companyId);

    Optional<ReferralRewardEligibilityEntity> findByIdAndReferrerUserId(Long id, Long referrerUserId);

    Optional<ReferralRewardEligibilityEntity> findByReferralSubmissionId(Long referralSubmissionId);

    Optional<ReferralRewardEligibilityEntity> findByReferralSubmissionIdAndCompanyId(Long referralSubmissionId, Long companyId);

    List<ReferralRewardEligibilityEntity> findByCompanyId(Long companyId);

    List<ReferralRewardEligibilityEntity> findByIdInAndCompanyId(Collection<Long> ids, Long companyId);

    List<ReferralRewardEligibilityEntity> findByReferrerUserId(Long referrerUserId);

    List<ReferralRewardEligibilityEntity> findByCompanyIdAndReferrerUserId(Long companyId, Long referrerUserId);

    List<ReferralRewardEligibilityEntity> findByCompanyIdAndRewardStatus(Long companyId, RewardEligibilityStatus status);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndRewardStatus(Long companyId, RewardEligibilityStatus status);

    long countByRewardStatus(RewardEligibilityStatus status);

    @org.springframework.data.jpa.repository.Query("SELECT r.rewardStatus, COUNT(r) FROM ReferralRewardEligibilityEntity r GROUP BY r.rewardStatus")
    List<Object[]> countGroupedByRewardStatus();
}
