package com.hyrrapp.modules.fraudgovernance.repository;

import com.hyrrapp.modules.fraudgovernance.entity.FraudDetectionMonitoringEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FraudDetectionMonitoringEventRepository extends JpaRepository<FraudDetectionMonitoringEventEntity, Long> {

    List<FraudDetectionMonitoringEventEntity> findTop20ByOrderByCreatedAtDesc();

    Page<FraudDetectionMonitoringEventEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long count();
}

