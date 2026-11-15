package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportRefundDisputeNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportRefundDisputeNoteRepository extends JpaRepository<SupportRefundDisputeNoteEntity, Long> {
    List<SupportRefundDisputeNoteEntity> findByDisputeIdOrderByCreatedAtAsc(Long disputeId);
    List<SupportRefundDisputeNoteEntity> findByRefundRequestIdOrderByCreatedAtAsc(Long refundRequestId);
    List<SupportRefundDisputeNoteEntity> findByDisputeIdAndCustomerVisibleTrueOrderByCreatedAtAsc(Long disputeId);
}
