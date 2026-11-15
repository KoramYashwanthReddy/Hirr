package com.hyrrapp.modules.support.incident.communication.repository;

import com.hyrrapp.modules.support.incident.communication.entity.IncidentCommunicationVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentCommunicationVersionRepository extends JpaRepository<IncidentCommunicationVersionEntity, Long> {

    List<IncidentCommunicationVersionEntity> findByCommunicationIdOrderByVersionNumberDesc(Long communicationId);

    Optional<IncidentCommunicationVersionEntity> findByCommunicationIdAndVersionNumber(Long communicationId, Integer versionNumber);
}

