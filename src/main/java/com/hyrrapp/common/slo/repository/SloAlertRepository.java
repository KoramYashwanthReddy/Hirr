package com.hyrrapp.common.slo.repository;

import com.hyrrapp.common.slo.entity.SloAlertEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SloAlertRepository extends JpaRepository<SloAlertEntity, Long> {
    Optional<SloAlertEntity> findByAlertId(String alertId);
    Optional<SloAlertEntity> findByDedupFingerprintAndState(String dedupFingerprint, String state);
    List<SloAlertEntity> findByState(String state);
    List<SloAlertEntity> findBySeverity(String severity);
    List<SloAlertEntity> findBySloId(String sloId);
    List<SloAlertEntity> findAllByOrderByFiredAtDesc();
    long countByState(String state);
    long countBySeverity(String severity);
}

