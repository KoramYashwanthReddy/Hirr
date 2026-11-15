package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportRefundDisputeEvidenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportRefundDisputeEvidenceRepository extends JpaRepository<SupportRefundDisputeEvidenceEntity, Long> {
    List<SupportRefundDisputeEvidenceEntity> findByDisputeIdOrderByUploadedAtDesc(Long disputeId);
    List<SupportRefundDisputeEvidenceEntity> findByRefundRequestIdOrderByUploadedAtDesc(Long refundRequestId);
}
