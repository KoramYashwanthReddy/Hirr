package com.hyrrapp.modules.messaging.reliability.repository;

import com.hyrrapp.modules.messaging.reliability.entity.EventReconciliationRunEntity;
import com.hyrrapp.modules.messaging.reliability.enums.ReconciliationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EventReconciliationRunRepository extends JpaRepository<EventReconciliationRunEntity, Long> {

    Optional<EventReconciliationRunEntity> findByRunId(String runId);

    Page<EventReconciliationRunEntity> findByOrderByStartedAtDesc(Pageable pageable);

    Optional<EventReconciliationRunEntity> findFirstByOrderByStartedAtDesc();

    long countByStatus(ReconciliationStatus status);
}

