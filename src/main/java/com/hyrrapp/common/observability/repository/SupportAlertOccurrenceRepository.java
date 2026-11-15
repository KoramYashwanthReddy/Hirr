package com.hyrrapp.common.observability.repository;

import com.hyrrapp.common.observability.entity.SupportAlertOccurrenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAlertOccurrenceRepository extends JpaRepository<SupportAlertOccurrenceEntity, Long> {

    Optional<SupportAlertOccurrenceEntity> findByAlertId(String alertId);

    Optional<SupportAlertOccurrenceEntity> findByFingerprint(String fingerprint);

    List<SupportAlertOccurrenceEntity> findByStatus(String status);

    List<SupportAlertOccurrenceEntity> findByStatusIn(Collection<String> statuses);

    List<SupportAlertOccurrenceEntity> findBySeverity(String severity);

    List<SupportAlertOccurrenceEntity> findByServiceId(String serviceId);

    List<SupportAlertOccurrenceEntity> findAllByOrderByLastTriggeredAtDesc();
}

