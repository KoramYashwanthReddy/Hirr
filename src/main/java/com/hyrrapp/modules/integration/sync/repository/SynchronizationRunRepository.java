package com.hyrrapp.modules.integration.sync.repository;

import com.hyrrapp.modules.integration.sync.entity.SynchronizationRun;
import com.hyrrapp.modules.integration.sync.model.SynchronizationRunStatus;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;

public interface SynchronizationRunRepository extends JpaRepository<SynchronizationRun, Long> {
    Optional<SynchronizationRun> findByActiveKey(String activeKey);
    Page<SynchronizationRun> findByInstanceIdOrderByCreatedAtDesc(Long instanceId, Pageable pageable);
    Optional<SynchronizationRun> findByIdAndInstanceId(Long id, Long instanceId);
    List<SynchronizationRun> findByStatusAndNextRetryAtLessThanEqual(SynchronizationRunStatus status, LocalDateTime time);
    @Modifying
    @Transactional
    @Query("update SynchronizationRun r set r.status = com.hyrrapp.modules.integration.sync.model.SynchronizationRunStatus.QUEUED, r.nextRetryAt = null where r.id = :id and r.status = com.hyrrapp.modules.integration.sync.model.SynchronizationRunStatus.RECOVERABLE and r.nextRetryAt <= :time")
    int claimRecovery(@Param("id") Long id, @Param("time") LocalDateTime time);
    @Modifying
    @Transactional
    @Query("update SynchronizationRun r set r.status = com.hyrrapp.modules.integration.sync.model.SynchronizationRunStatus.RUNNING, r.startedAt = :time, r.lastProgressAt = :time where r.id = :id and r.status = com.hyrrapp.modules.integration.sync.model.SynchronizationRunStatus.QUEUED")
    int claimQueued(@Param("id") Long id, @Param("time") LocalDateTime time);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from SynchronizationRun r where r.id = :id")
    Optional<SynchronizationRun> findForUpdate(@Param("id") Long id);
}
