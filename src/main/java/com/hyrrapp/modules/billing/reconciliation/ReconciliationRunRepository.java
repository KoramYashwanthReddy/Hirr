package com.hyrrapp.modules.billing.reconciliation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReconciliationRunRepository extends JpaRepository<ReconciliationRunEntity, Long> {

    Optional<ReconciliationRunEntity> findByRunRef(String runRef);

    List<ReconciliationRunEntity> findByStatus(ReconciliationRunStatus status);

    Optional<ReconciliationRunEntity> findTopByOrderByCreatedAtDesc();

    Optional<ReconciliationRunEntity> findTopByStatusOrderByCreatedAtDesc(ReconciliationRunStatus status);

    @Query("SELECT r FROM ReconciliationRunEntity r WHERE " +
           "(:status IS NULL OR r.status = :status) AND " +
           "(:runType IS NULL OR r.runType = :runType) AND " +
           "(:scope IS NULL OR r.scope = :scope) ORDER BY r.createdAt DESC")
    Page<ReconciliationRunEntity> filterRuns(
            @Param("status") ReconciliationRunStatus status,
            @Param("runType") ReconciliationRunType runType,
            @Param("scope") ReconciliationScope scope,
            Pageable pageable
    );

    long countByStatus(ReconciliationRunStatus status);
}
