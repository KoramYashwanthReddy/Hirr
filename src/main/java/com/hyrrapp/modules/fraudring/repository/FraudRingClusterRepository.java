package com.hyrrapp.modules.fraudring.repository;

import com.hyrrapp.modules.fraudring.entity.FraudRingClusterEntity;
import com.hyrrapp.modules.fraudring.model.ClusterSeverity;
import com.hyrrapp.modules.fraudring.model.ClusterStatus;
import com.hyrrapp.modules.fraudring.model.FraudRingPatternCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudRingClusterRepository extends JpaRepository<FraudRingClusterEntity, Long> {

    Optional<FraudRingClusterEntity> findByClusterReferenceAndCompanyId(String clusterReference, Long companyId);

    Page<FraudRingClusterEntity> findByCompanyIdOrderByDetectedAtDesc(Long companyId, Pageable pageable);

    Page<FraudRingClusterEntity> findByCompanyIdAndStatusOrderByDetectedAtDesc(
            Long companyId, ClusterStatus status, Pageable pageable);

    Page<FraudRingClusterEntity> findByCompanyIdAndSeverityOrderByDetectedAtDesc(
            Long companyId, ClusterSeverity severity, Pageable pageable);

    @Query("SELECT c FROM FraudRingClusterEntity c WHERE c.companyId = :companyId " +
           "AND (:severity IS NULL OR c.severity = :severity) " +
           "AND (:status IS NULL OR c.status = :status) " +
           "AND (:pattern IS NULL OR c.primaryPattern = :pattern) " +
           "ORDER BY c.detectedAt DESC")
    Page<FraudRingClusterEntity> findWithFilters(
            @Param("companyId") Long companyId,
            @Param("severity") ClusterSeverity severity,
            @Param("status") ClusterStatus status,
            @Param("pattern") FraudRingPatternCategory pattern,
            Pageable pageable);

    List<FraudRingClusterEntity> findByCompanyIdAndStatus(Long companyId, ClusterStatus status);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndSeverityIn(Long companyId, List<ClusterSeverity> severities);

    long countByCompanyIdAndStatus(Long companyId, ClusterStatus status);
}

