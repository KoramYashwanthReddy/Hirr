package com.hyrrapp.modules.support.incident.escalation.repository;

import com.hyrrapp.modules.support.incident.escalation.entity.SupportEscalationEntity;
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
public interface SupportEscalationRepository extends JpaRepository<SupportEscalationEntity, Long> {

    Optional<SupportEscalationEntity> findByEscalationReference(String escalationReference);

    List<SupportEscalationEntity> findByCaseId(String caseId);

    List<SupportEscalationEntity> findByIncidentId(Long incidentId);

    List<SupportEscalationEntity> findByCurrentOwnerId(String currentOwnerId);

    List<SupportEscalationEntity> findByAssignedManagerId(String assignedManagerId);

    @Query("SELECT e FROM SupportEscalationEntity e WHERE e.caseId = :caseId AND e.category = :category AND e.status NOT IN ('CLOSED', 'REJECTED', 'CANCELLED')")
    List<SupportEscalationEntity> findActiveByCaseIdAndCategory(@Param("caseId") String caseId, @Param("category") String category);

    long countByStatus(String status);

    long countByStatusIn(List<String> statuses);

    long countByPriority(String priority);

    long countByCurrentOwnerIdIsNull();

    long countByAcknowledgementStatus(String acknowledgementStatus);

    long countByIsDeadlineBreachedTrue();

    long countByIncidentIdIsNotNull();

    @Query("SELECT e FROM SupportEscalationEntity e WHERE " +
           "(:status IS NULL OR e.status = :status) AND " +
           "(:priority IS NULL OR e.priority = :priority) AND " +
           "(:category IS NULL OR e.category = :category) AND " +
           "(:ownerId IS NULL OR e.currentOwnerId = :ownerId) AND " +
           "(:isBreached IS NULL OR e.isDeadlineBreached = :isBreached) AND " +
           "(:incidentLinked IS NULL OR (:incidentLinked = true AND e.incidentId IS NOT NULL) OR (:incidentLinked = false AND e.incidentId IS NULL)) AND " +
           "(:query IS NULL OR LOWER(e.escalationReference) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(e.caseReference) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(e.reason) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(e.companyName) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<SupportEscalationEntity> searchEscalations(
            @Param("status") String status,
            @Param("priority") String priority,
            @Param("category") String category,
            @Param("ownerId") String ownerId,
            @Param("isBreached") Boolean isBreached,
            @Param("incidentLinked") Boolean incidentLinked,
            @Param("query") String query,
            Pageable pageable
    );

    @Query("SELECT e FROM SupportEscalationEntity e WHERE e.status NOT IN ('RESOLVED', 'CLOSED', 'REJECTED', 'CANCELLED') AND e.targetResponseAt IS NOT NULL AND e.targetResponseAt < :now")
    List<SupportEscalationEntity> findOverdueEscalations(@Param("now") LocalDateTime now);
}

