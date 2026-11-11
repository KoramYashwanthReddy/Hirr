package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

@Repository
public interface SuperAdminAuditLogRepository extends JpaRepository<SuperAdminAuditLog, Long> {

    @Query("SELECT MIN(l.timestamp) FROM SuperAdminAuditLog l")
    Optional<LocalDateTime> findOldestTimestamp();

    @Query("SELECT COUNT(l) FROM SuperAdminAuditLog l WHERE l.timestamp < :cutoff " +
            "AND (l.category IS NULL OR l.category NOT IN :protectedCategories)")
    long countPurgeableBefore(@Param("cutoff") LocalDateTime cutoff,
                              @Param("protectedCategories") java.util.Collection<String> protectedCategories);

    @Query("SELECT l FROM SuperAdminAuditLog l WHERE l.timestamp < :cutoff " +
            "AND (l.category IS NULL OR l.category NOT IN :protectedCategories) ORDER BY l.timestamp ASC, l.id ASC")
    List<SuperAdminAuditLog> findPurgeableBefore(@Param("cutoff") LocalDateTime cutoff,
                                                 @Param("protectedCategories") java.util.Collection<String> protectedCategories,
                                                 Pageable pageable);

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

    @Query("SELECT l FROM SuperAdminAuditLog l WHERE " +
            "(:query IS NULL OR :query = '' OR " +
            "LOWER(l.actorEmail) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(l.targetEmail) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(l.action) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(l.details) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(l.ipAddress) LIKE LOWER(CONCAT('%', :query, '%'))) ORDER BY l.timestamp DESC")
    List<SuperAdminAuditLog> searchGlobal(@Param("query") String query, Pageable pageable);
}
