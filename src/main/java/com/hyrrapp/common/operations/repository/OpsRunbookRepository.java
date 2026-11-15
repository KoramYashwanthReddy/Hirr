package com.hyrrapp.common.operations.repository;

import com.hyrrapp.common.operations.entity.OpsRunbookEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OpsRunbookRepository extends JpaRepository<OpsRunbookEntity, Long> {

    Optional<OpsRunbookEntity> findByRunbookId(String runbookId);

    List<OpsRunbookEntity> findByCategory(String category);

    List<OpsRunbookEntity> findByStatus(String status);

    List<OpsRunbookEntity> findAllByOrderByCreatedAtDesc();
}

