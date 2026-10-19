package com.hyrrapp.modules.billing.security;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BillingSecurityAuthorizationAuditRepository extends JpaRepository<BillingSecurityAuthorizationAuditEntity, Long> {

    Optional<BillingSecurityAuthorizationAuditEntity> findByAuditId(String auditId);

    List<BillingSecurityAuthorizationAuditEntity> findTop50ByOrderByCreatedAtDesc();

    long countByOutcome(String outcome);

    long countBySeverity(String severity);

    long countByOutcomeStartingWith(String prefix);

    @Query("SELECT a FROM BillingSecurityAuthorizationAuditEntity a WHERE " +
           "(:outcome IS NULL OR :outcome = '' OR a.outcome = :outcome) AND " +
           "(:resourceType IS NULL OR :resourceType = '' OR a.resourceType = :resourceType) AND " +
           "(:severity IS NULL OR :severity = '' OR a.severity = :severity) AND " +
           "(:actorEmail IS NULL OR :actorEmail = '' OR LOWER(a.actorEmail) LIKE LOWER(CONCAT('%', :actorEmail, '%'))) AND " +
           "(a.createdAt >= :startDate) AND " +
           "(a.createdAt <= :endDate) " +
           "ORDER BY a.createdAt DESC")
    Page<BillingSecurityAuthorizationAuditEntity> filterAudits(
            @Param("outcome") String outcome,
            @Param("resourceType") String resourceType,
            @Param("severity") String severity,
            @Param("actorEmail") String actorEmail,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable
    );
}
