package com.hyrrapp.modules.support.incident.communication.repository;

import com.hyrrapp.modules.support.incident.communication.entity.IncidentCommunicationEntity;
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
public interface IncidentCommunicationRepository extends JpaRepository<IncidentCommunicationEntity, Long> {

    Optional<IncidentCommunicationEntity> findByCommunicationReference(String communicationReference);

    List<IncidentCommunicationEntity> findByIncidentId(Long incidentId);

    List<IncidentCommunicationEntity> findByIncidentReference(String incidentReference);

    List<IncidentCommunicationEntity> findByLifecycleStatus(String lifecycleStatus);

    List<IncidentCommunicationEntity> findByIncidentIdAndLifecycleStatus(Long incidentId, String lifecycleStatus);

    @Query("SELECT c FROM IncidentCommunicationEntity c WHERE c.lifecycleStatus = 'PUBLISHED' AND c.visibility = 'PUBLIC_STATUS' ORDER BY c.publishedAt DESC")
    List<IncidentCommunicationEntity> findPublishedPublicCommunications();

    @Query("SELECT c FROM IncidentCommunicationEntity c WHERE c.incidentId = :incidentId AND c.lifecycleStatus = 'PUBLISHED' AND c.visibility = 'PUBLIC_STATUS' ORDER BY c.publishedAt DESC")
    List<IncidentCommunicationEntity> findPublishedPublicCommunicationsByIncidentId(@Param("incidentId") Long incidentId);

    @Query("SELECT c FROM IncidentCommunicationEntity c WHERE c.lifecycleStatus = 'SCHEDULED' AND c.scheduledPublishAt <= :cutoffTime")
    List<IncidentCommunicationEntity> findScheduledReadyForPublication(@Param("cutoffTime") LocalDateTime cutoffTime);

    long countByLifecycleStatus(String lifecycleStatus);

    long countByVisibility(String visibility);

    @Query("SELECT c FROM IncidentCommunicationEntity c WHERE " +
           "(:incidentId IS NULL OR c.incidentId = :incidentId) AND " +
           "(:status IS NULL OR c.lifecycleStatus = :status) AND " +
           "(:type IS NULL OR c.communicationType = :type) AND " +
           "(:visibility IS NULL OR c.visibility = :visibility) AND " +
           "(:authorId IS NULL OR c.authorUserId = :authorId) AND " +
           "(:query IS NULL OR LOWER(c.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.communicationReference) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<IncidentCommunicationEntity> searchCommunications(
            @Param("incidentId") Long incidentId,
            @Param("status") String status,
            @Param("type") String type,
            @Param("visibility") String visibility,
            @Param("authorId") String authorId,
            @Param("query") String query,
            Pageable pageable
    );
}

