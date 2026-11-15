package com.hyrrapp.modules.support.audit.repository;

import com.hyrrapp.modules.support.audit.entity.FindingCategory;
import com.hyrrapp.modules.support.audit.entity.FindingSeverity;
import com.hyrrapp.modules.support.audit.entity.FindingVerificationStatus;
import com.hyrrapp.modules.support.audit.entity.SupportAuditFindingEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAuditFindingRepository extends JpaRepository<SupportAuditFindingEntity, Long> {

    Optional<SupportAuditFindingEntity> findByFindingId(String findingId);

    List<SupportAuditFindingEntity> findByAuditRunId(String auditRunId);

    @Query("SELECT f FROM SupportAuditFindingEntity f WHERE f.auditRunId = :auditRunId " +
           "AND (:severity IS NULL OR f.severity = :severity) " +
           "AND (:category IS NULL OR f.category = :category) " +
           "AND (:verificationStatus IS NULL OR f.verificationStatus = :verificationStatus) " +
           "AND (:component IS NULL OR LOWER(f.affectedComponent) LIKE LOWER(CONCAT('%', :component, '%'))) " +
           "ORDER BY f.id ASC")
    Page<SupportAuditFindingEntity> searchFindings(
            @Param("auditRunId") String auditRunId,
            @Param("severity") FindingSeverity severity,
            @Param("category") FindingCategory category,
            @Param("verificationStatus") FindingVerificationStatus verificationStatus,
            @Param("component") String component,
            Pageable pageable
    );

    long countByAuditRunIdAndSeverity(String auditRunId, FindingSeverity severity);

    long countByAuditRunId(String auditRunId);
}

