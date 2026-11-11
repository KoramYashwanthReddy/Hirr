package com.hyrrapp.modules.referral.tax.repository;

import com.hyrrapp.modules.referral.tax.entity.ReferralRewardTaxClassificationEntity;
import com.hyrrapp.modules.referral.tax.enums.TaxClassificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralRewardTaxClassificationRepository extends JpaRepository<ReferralRewardTaxClassificationEntity, Long> {

    Optional<ReferralRewardTaxClassificationEntity> findByClassificationReference(String classificationReference);

    Optional<ReferralRewardTaxClassificationEntity> findByRewardObligationReference(String rewardObligationReference);

    Page<ReferralRewardTaxClassificationEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<ReferralRewardTaxClassificationEntity> findByCompanyIdAndClassificationStatus(
            Long companyId,
            TaxClassificationStatus status,
            Pageable pageable
    );
}
