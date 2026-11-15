package com.hyrrapp.common.operations.repository;

import com.hyrrapp.common.operations.entity.OpsRunbookDrillEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OpsRunbookDrillRepository extends JpaRepository<OpsRunbookDrillEntity, Long> {

    Optional<OpsRunbookDrillEntity> findByDrillId(String drillId);

    List<OpsRunbookDrillEntity> findByRunbookIdOrderByExecutedAtDesc(String runbookId);

    List<OpsRunbookDrillEntity> findAllByOrderByExecutedAtDesc();
}

