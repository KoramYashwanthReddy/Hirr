package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportRefundApprovalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRefundApprovalRepository extends JpaRepository<SupportRefundApprovalEntity, Long> {
    Optional<SupportRefundApprovalEntity> findByApprovalReference(String approvalReference);
    List<SupportRefundApprovalEntity> findByRefundRequestIdOrderByApprovalLevelAsc(Long refundRequestId);
    Optional<SupportRefundApprovalEntity> findByRefundRequestIdAndApproverId(Long refundRequestId, String approverId);
    long countByRefundRequestIdAndDecision(Long refundRequestId, String decision);
}
