package com.hyrrapp.search.backfill;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA Repository for managing backfill checkpoints.
 */
@Repository
public interface BackfillCheckpointRepository extends JpaRepository<BackfillCheckpoint, Long> {

    Optional<BackfillCheckpoint> findByRunIdAndDomain(String runId, IndexFamily domain);

    List<BackfillCheckpoint> findByRunId(String runId);

    List<BackfillCheckpoint> findByStatus(BackfillRunStatus status);
}

