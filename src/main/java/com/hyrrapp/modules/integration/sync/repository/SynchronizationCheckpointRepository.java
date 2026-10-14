package com.hyrrapp.modules.integration.sync.repository;

import com.hyrrapp.modules.integration.sync.entity.SynchronizationCheckpoint;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface SynchronizationCheckpointRepository extends JpaRepository<SynchronizationCheckpoint, Long> {
    List<SynchronizationCheckpoint> findByRunIdOrderBySequenceNumberDesc(Long runId);
    Optional<SynchronizationCheckpoint> findFirstByRunIdOrderBySequenceNumberDesc(Long runId);
}
