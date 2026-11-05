package com.hyrrapp.search.reconciliation;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReconciliationCheckpointRepository extends JpaRepository<ReconciliationCheckpoint, Long> {

    List<ReconciliationCheckpoint> findByRunId(String runId);

    Optional<ReconciliationCheckpoint> findByRunIdAndDomain(String runId, IndexFamily domain);

    List<ReconciliationCheckpoint> findByStatus(ReconciliationRunState status);
}

