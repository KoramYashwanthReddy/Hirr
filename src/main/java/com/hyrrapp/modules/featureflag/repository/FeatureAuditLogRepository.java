package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.dto.AuditCategory;
import com.hyrrapp.modules.featureflag.dto.AuditOutcome;
import com.hyrrapp.modules.featureflag.entity.FeatureAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface FeatureAuditLogRepository extends JpaRepository<FeatureAuditLog, Long>, JpaSpecificationExecutor<FeatureAuditLog> {

    Optional<FeatureAuditLog> findByEventId(String eventId);

    Optional<FeatureAuditLog> findTopByOrderByIdDesc();

    Page<FeatureAuditLog> findByCompanyIdOrderByTimestampDesc(Long companyId, Pageable pageable);

    Page<FeatureAuditLog> findByFeatureKeyOrderByTimestampDesc(String featureKey, Pageable pageable);

    long countByCategory(AuditCategory category);

    long countByOutcome(AuditOutcome outcome);

    @Query("SELECT l.featureKey AS featureKey, COUNT(l) AS changeCount FROM FeatureAuditLog l " +
           "WHERE l.featureKey IS NOT NULL AND l.featureKey <> '' " +
           "GROUP BY l.featureKey ORDER BY COUNT(l) DESC")
    List<Object[]> findTopModifiedFeatures(Pageable pageable);

    List<FeatureAuditLog> findAllByOrderByIdAsc();

    @Query("SELECT l FROM FeatureAuditLog l WHERE l.timestamp >= :since ORDER BY l.id ASC")
    List<FeatureAuditLog> findAllSinceOrderByIdAsc(@Param("since") Instant since);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    @Query(value = "DELETE FROM feature_audit_logs", nativeQuery = true)
    void hardDeleteAllNative();
}
