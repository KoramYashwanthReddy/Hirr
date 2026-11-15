package com.hyrrapp.modules.support.incident.communication.repository;

import com.hyrrapp.modules.support.incident.communication.entity.IncidentServiceStatusEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentServiceStatusRepository extends JpaRepository<IncidentServiceStatusEntity, Long> {

    Optional<IncidentServiceStatusEntity> findByServiceName(String serviceName);

    List<IncidentServiceStatusEntity> findByIncidentId(Long incidentId);

    List<IncidentServiceStatusEntity> findByCurrentStatus(String currentStatus);

    @Query("SELECT s FROM IncidentServiceStatusEntity s WHERE s.visibility = 'PUBLIC_STATUS' ORDER BY s.serviceDisplayName ASC")
    List<IncidentServiceStatusEntity> findPublicStatuses();

    long countByCurrentStatus(String currentStatus);

    @Query("SELECT COUNT(s) FROM IncidentServiceStatusEntity s WHERE s.currentStatus <> 'OPERATIONAL'")
    long countDegradedOrOutageServices();
}

