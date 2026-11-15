package com.hyrrapp.common.audit.repository;

import com.hyrrapp.common.audit.entity.AuditIntegrityCheckpointEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AuditIntegrityCheckpointRepository extends JpaRepository<AuditIntegrityCheckpointEntity, Long> {

    Optional<AuditIntegrityCheckpointEntity> findByCheckpointId(String checkpointId);

    List<AuditIntegrityCheckpointEntity> findByPartitionKeyOrderByHighestSequenceDesc(String partitionKey);

    List<AuditIntegrityCheckpointEntity> findAllByOrderByCheckpointTimestampDesc();
}

