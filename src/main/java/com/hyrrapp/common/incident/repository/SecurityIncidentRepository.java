package com.hyrrapp.common.incident.repository;

import com.hyrrapp.common.incident.entity.SecurityIncidentEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SecurityIncidentRepository extends JpaRepository<SecurityIncidentEntity, Long> {

    Optional<SecurityIncidentEntity> findByIncidentReference(String incidentReference);

    Optional<SecurityIncidentEntity> findByDetectionFingerprintAndStatusNotIn(
            String detectionFingerprint, List<String> closedStatuses);

    List<SecurityIncidentEntity> findAllByOrderByCreatedAtDesc();

    Page<SecurityIncidentEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    Page<SecurityIncidentEntity> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);

    Page<SecurityIncidentEntity> findBySeverityOrderByCreatedAtDesc(String severity, Pageable pageable);

    Page<SecurityIncidentEntity> findByCategoryOrderByCreatedAtDesc(String category, Pageable pageable);

    long countBySeverity(String severity);

    long countByStatus(String status);

    long countByBreachStatus(String breachStatus);
}

