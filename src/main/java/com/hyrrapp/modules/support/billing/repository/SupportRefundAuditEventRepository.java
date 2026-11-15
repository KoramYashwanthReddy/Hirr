package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportRefundAuditEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportRefundAuditEventRepository extends JpaRepository<SupportRefundAuditEventEntity, Long> {
    List<SupportRefundAuditEventEntity> findByRefundRequestIdOrderByCreatedAtDesc(Long refundRequestId);
    List<SupportRefundAuditEventEntity> findByDisputeIdOrderByCreatedAtDesc(Long disputeId);
}
