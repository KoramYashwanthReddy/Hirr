package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportBillingConsolidatedAuditEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SupportBillingConsolidatedAuditRepository extends JpaRepository<SupportBillingConsolidatedAuditEntity, Long> {

    List<SupportBillingConsolidatedAuditEntity> findByBillingCaseIdOrderByCreatedAtDesc(Long billingCaseId);

    List<SupportBillingConsolidatedAuditEntity> findByVerificationIdOrderByCreatedAtDesc(Long verificationId);

    @Query("SELECT a FROM SupportBillingConsolidatedAuditEntity a WHERE " +
           "(:billingCaseId IS NULL OR a.billingCaseId = :billingCaseId) AND " +
           "(:eventType IS NULL OR a.eventType = :eventType) AND " +
           "(:actorId IS NULL OR a.actorId = :actorId) AND " +
           "(:startDate IS NULL OR a.createdAt >= :startDate) AND " +
           "(:endDate IS NULL OR a.createdAt <= :endDate) AND " +
           "(:query IS NULL OR LOWER(a.actionSummary) LIKE LOWER(CONCAT('%', :query, '%')) " +
           " OR LOWER(a.caseReference) LIKE LOWER(CONCAT('%', :query, '%')) " +
           " OR LOWER(a.actorName) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<SupportBillingConsolidatedAuditEntity> searchAudits(
            @Param("billingCaseId") Long billingCaseId,
            @Param("eventType") String eventType,
            @Param("actorId") String actorId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            @Param("query") String query,
            Pageable pageable);
}
