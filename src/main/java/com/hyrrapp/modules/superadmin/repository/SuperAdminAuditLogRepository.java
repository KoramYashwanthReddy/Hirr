package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SuperAdminAuditLogRepository extends JpaRepository<SuperAdminAuditLog, Long> {

    Page<SuperAdminAuditLog> findAllByOrderByTimestampDesc(Pageable pageable);

    Optional<SuperAdminAuditLog> findTopByOrderByTimestampDesc();

    Optional<SuperAdminAuditLog> findByEventRef(String eventRef);

    List<SuperAdminAuditLog> findByCorrelationIdOrderByTimestampDesc(String correlationId);

    List<SuperAdminAuditLog> findByTenantIdOrderByTimestampDesc(Long tenantId);

    Page<SuperAdminAuditLog> findByTenantIdOrderByTimestampDesc(Long tenantId, Pageable pageable);

    List<SuperAdminAuditLog> findTop5ByTargetIdOrderByTimestampDesc(Long targetId);

    List<SuperAdminAuditLog> findByTargetIdOrderByTimestampDesc(Long targetId);

    Page<SuperAdminAuditLog> findByTargetIdOrderByTimestampDesc(Long targetId, Pageable pageable);

    Page<SuperAdminAuditLog> findByTargetIdAndTenantIdOrderByTimestampDesc(Long targetId, Long tenantId, Pageable pageable);

    List<SuperAdminAuditLog> findByTargetIdAndTenantIdOrderByTimestampDesc(Long targetId, Long tenantId);

    long countByTargetId(Long targetId);

    @Query("SELECT l FROM SuperAdminAuditLog l WHERE " +
           "(:query IS NULL OR :query = '' OR " +
           " LOWER(l.actorEmail) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(l.targetEmail) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(l.action) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(l.details) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(l.ipAddress) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:action IS NULL OR :action = '' OR l.action = :action) " +
           "ORDER BY l.timestamp DESC")
    Page<SuperAdminAuditLog> searchAuditLogs(
            @Param("query") String query,
            @Param("action") String action,
            Pageable pageable);
}
