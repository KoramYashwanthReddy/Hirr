package com.hyrrapp.common.operations.repository;

import com.hyrrapp.common.operations.entity.OpsRunbookVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OpsRunbookVersionRepository extends JpaRepository<OpsRunbookVersionEntity, Long> {

    Optional<OpsRunbookVersionEntity> findByVersionId(String versionId);

    List<OpsRunbookVersionEntity> findByRunbookIdOrderByVersionDesc(String runbookId);

    Optional<OpsRunbookVersionEntity> findByRunbookIdAndVersion(String runbookId, Integer version);
}

