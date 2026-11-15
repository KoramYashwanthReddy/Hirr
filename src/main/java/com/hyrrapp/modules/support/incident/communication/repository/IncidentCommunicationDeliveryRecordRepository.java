package com.hyrrapp.modules.support.incident.communication.repository;

import com.hyrrapp.modules.support.incident.communication.entity.IncidentCommunicationDeliveryRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IncidentCommunicationDeliveryRecordRepository extends JpaRepository<IncidentCommunicationDeliveryRecordEntity, Long> {

    List<IncidentCommunicationDeliveryRecordEntity> findByCommunicationId(Long communicationId);

    List<IncidentCommunicationDeliveryRecordEntity> findByDeliveryStatus(String deliveryStatus);

    long countByDeliveryStatus(String deliveryStatus);
}

