package com.hyrrapp.modules.referral.outcome.repository;

import com.hyrrapp.modules.referral.outcome.entity.ReferralRecruitmentOutcomeEntity;
import com.hyrrapp.modules.referral.outcome.model.OutcomeCategory;
import com.hyrrapp.modules.referral.outcome.model.OutcomeTargetEntityType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralRecruitmentOutcomeRepository extends JpaRepository<ReferralRecruitmentOutcomeEntity, Long> {

    Optional<ReferralRecruitmentOutcomeEntity> findByIdempotencyKey(String idempotencyKey);

    List<ReferralRecruitmentOutcomeEntity> findByJobApplicationIdOrderByEffectiveAtDesc(Long jobApplicationId);

    List<ReferralRecruitmentOutcomeEntity> findByReferralSubmissionIdOrderByEffectiveAtDesc(Long referralSubmissionId);

    List<ReferralRecruitmentOutcomeEntity> findByTargetEntityTypeAndTargetEntityIdOrderByEffectiveAtDesc(
            OutcomeTargetEntityType targetEntityType, Long targetEntityId);

    Page<ReferralRecruitmentOutcomeEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<ReferralRecruitmentOutcomeEntity> findByCompanyIdAndOutcomeCategory(
            Long companyId, OutcomeCategory outcomeCategory, Pageable pageable);
}

