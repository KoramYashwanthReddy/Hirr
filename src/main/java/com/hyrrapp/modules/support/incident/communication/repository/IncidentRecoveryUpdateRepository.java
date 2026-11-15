package com.hyrrapp.modules.support.incident.communication.repository;

import com.hyrrapp.modules.support.incident.communication.entity.IncidentRecoveryUpdateEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentRecoveryUpdateRepository extends JpaRepository<IncidentRecoveryUpdateEntity, Long> {

    Optional<IncidentRecoveryUpdateEntity> findByRecoveryUpdateReference(String reference);

    List<IncidentRecoveryUpdateEntity> findByIncidentIdOrderByCreatedAtDesc(Long incidentId);

    @Query("SELECT r FROM IncidentRecoveryUpdateEntity r WHERE r.incidentId = :incidentId AND r.status = 'PUBLISHED' AND r.visibility = 'PUBLIC_STATUS' ORDER BY r.publishedAt DESC")
    List<IncidentRecoveryUpdateEntity> findPublicPublishedByIncidentId(@Param("incidentId") Long incidentId);

    long countByStatus(String status);

    @Query("SELECT r FROM IncidentRecoveryUpdateEntity r WHERE " +
           "(:incidentId IS NULL OR r.incidentId = :incidentId) AND " +
           "(:stage IS NULL OR r.recoveryStage = :stage) AND " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:visibility IS NULL OR r.visibility = :visibility)")
    Page<IncidentRecoveryUpdateEntity> searchRecoveryUpdates(
            @Param("incidentId") Long incidentId,
            @Param("stage") String stage,
            @Param("status") String status,
            @Param("visibility") String visibility,
            Pageable pageable
    );
}

