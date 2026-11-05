package com.hyrrapp.search.validation;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ValidationCheckpointRepository extends JpaRepository<ValidationCheckpoint, Long> {

    Optional<ValidationCheckpoint> findByRunIdAndDomain(String runId, IndexFamily domain);

    List<ValidationCheckpoint> findByRunId(String runId);
}

