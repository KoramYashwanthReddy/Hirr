package com.hyrrapp.common.incident.repository;

import com.hyrrapp.common.incident.entity.IncidentNotificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentNotificationRepository extends JpaRepository<IncidentNotificationEntity, Long> {

    Optional<IncidentNotificationEntity> findByNotificationId(String notificationId);

    List<IncidentNotificationEntity> findByIncidentReferenceOrderByCreatedAtDesc(String incidentReference);

    List<IncidentNotificationEntity> findByApprovalStatus(String approvalStatus);
}

