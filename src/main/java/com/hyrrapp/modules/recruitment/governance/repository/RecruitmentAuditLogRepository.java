package com.hyrrapp.modules.recruitment.governance.repository;

import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentAuditLog;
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
public interface RecruitmentAuditLogRepository extends JpaRepository<RecruitmentAuditLog, Long> {

    Optional<RecruitmentAuditLog> findByEventRef(String eventRef);

    Optional<RecruitmentAuditLog> findTopByTenantIdOrderByIdDesc(Long tenantId);

    Optional<RecruitmentAuditLog> findTopByOrderByIdDesc();

    List<RecruitmentAuditLog> findByTenantIdOrderByIdAsc(Long tenantId);

    List<RecruitmentAuditLog> findByTenantIdAndResourceTypeAndResourceIdOrderByTimestampDesc(
            Long tenantId, String resourceType, Long resourceId);

    List<RecruitmentAuditLog> findByCorrelationId(String correlationId);

    @Query("SELECT a FROM RecruitmentAuditLog a WHERE a.tenantId = :tenantId " +
           "AND (:eventType IS NULL OR a.eventType = :eventType) " +
           "AND (:resourceType IS NULL OR a.resourceType = :resourceType) " +
           "AND (:actorEmail IS NULL OR a.actorEmail = :actorEmail) " +
           "AND (:startDate IS NULL OR a.timestamp >= :startDate) " +
           "AND (:endDate IS NULL OR a.timestamp <= :endDate) " +
           "ORDER BY a.timestamp DESC")
    Page<RecruitmentAuditLog> searchAuditLogs(
            @Param("tenantId") Long tenantId,
            @Param("eventType") String eventType,
            @Param("resourceType") String resourceType,
            @Param("actorEmail") String actorEmail,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable);

    long countByTenantId(Long tenantId);

    @Query("SELECT COUNT(a) FROM RecruitmentAuditLog a WHERE a.timestamp < :cutoff")
    long countExpiredAuditLogs(@Param("cutoff") LocalDateTime cutoff);
}

