package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditRefundPolicyEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditAdjustmentCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HirrCreditRefundPolicyRepository extends JpaRepository<HirrCreditRefundPolicyEntity, Long> {

    Optional<HirrCreditRefundPolicyEntity> findFirstByPolicyCodeAndPolicyStatusOrderByPolicyVersionDesc(
            String policyCode,
            String policyStatus
    );

    Optional<HirrCreditRefundPolicyEntity> findByPolicyCodeAndPolicyVersion(
            String policyCode,
            Integer policyVersion
    );

    Optional<HirrCreditRefundPolicyEntity> findFirstByAdjustmentCategoryAndTargetWorkflowTypeAndPolicyStatusOrderByPolicyVersionDesc(
            CreditAdjustmentCategory adjustmentCategory,
            String targetWorkflowType,
            String policyStatus
    );

    List<HirrCreditRefundPolicyEntity> findByPolicyStatusOrderByPolicyCodeAscPolicyVersionDesc(String policyStatus);
}

