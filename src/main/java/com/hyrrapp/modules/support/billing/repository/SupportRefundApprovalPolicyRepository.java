package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportRefundApprovalPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRefundApprovalPolicyRepository extends JpaRepository<SupportRefundApprovalPolicyEntity, Long> {
    Optional<SupportRefundApprovalPolicyEntity> findByPolicyCode(String policyCode);
    List<SupportRefundApprovalPolicyEntity> findByActiveTrueOrderByMinAmountAsc();
}
