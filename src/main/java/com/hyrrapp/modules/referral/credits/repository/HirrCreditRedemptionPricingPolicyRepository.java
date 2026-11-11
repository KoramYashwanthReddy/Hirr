package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditRedemptionPricingPolicyEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditPolicyStatus;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.RedeemableFeatureType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HirrCreditRedemptionPricingPolicyRepository extends JpaRepository<HirrCreditRedemptionPricingPolicyEntity, Long> {

    Optional<HirrCreditRedemptionPricingPolicyEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<HirrCreditRedemptionPricingPolicyEntity> findByPricingReference(String pricingReference);

    Optional<HirrCreditRedemptionPricingPolicyEntity> findByPolicyCodeAndPolicyVersion(
            String policyCode, Integer policyVersion
    );

    Optional<HirrCreditRedemptionPricingPolicyEntity> findFirstByPolicyCodeOrderByPolicyVersionDesc(String policyCode);

    Optional<HirrCreditRedemptionPricingPolicyEntity> findFirstByFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPolicyVersionDesc(
            RedeemableFeatureType featureType,
            String featureCode,
            HirrCreditAccountType allowedAccountType,
            CreditPolicyStatus status
    );

    List<HirrCreditRedemptionPricingPolicyEntity> findByStatusOrderByFeatureCodeAscPolicyVersionDesc(CreditPolicyStatus status);

    List<HirrCreditRedemptionPricingPolicyEntity> findByPolicyCodeOrderByPolicyVersionDesc(String policyCode);

    List<HirrCreditRedemptionPricingPolicyEntity> findByCompanyIdAndFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPriorityPrecedenceDescPolicyVersionDesc(
            Long companyId,
            RedeemableFeatureType featureType,
            String featureCode,
            HirrCreditAccountType allowedAccountType,
            CreditPolicyStatus status
    );

    List<HirrCreditRedemptionPricingPolicyEntity> findByCompanyIdIsNullAndFeatureTypeAndFeatureCodeAndAllowedAccountTypeAndStatusOrderByPriorityPrecedenceDescPolicyVersionDesc(
            RedeemableFeatureType featureType,
            String featureCode,
            HirrCreditAccountType allowedAccountType,
            CreditPolicyStatus status
    );

    List<HirrCreditRedemptionPricingPolicyEntity> findByCompanyIdIsNullAndFeatureTypeAndFeatureCodeAndPlatformWideRestrictionTrueAndRedemptionBlockedTrue(
            RedeemableFeatureType featureType,
            String featureCode
    );

    List<HirrCreditRedemptionPricingPolicyEntity> findByCompanyIdOrderByFeatureCodeAscPolicyVersionDesc(Long companyId);

    List<HirrCreditRedemptionPricingPolicyEntity> findByCompanyIdIsNullOrderByFeatureCodeAscPolicyVersionDesc();
}

