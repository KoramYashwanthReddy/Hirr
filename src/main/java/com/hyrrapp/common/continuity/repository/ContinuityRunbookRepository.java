package com.hyrrapp.common.continuity.repository;

import com.hyrrapp.common.continuity.entity.ContinuityRunbookEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContinuityRunbookRepository extends JpaRepository<ContinuityRunbookEntity, Long> {

    Optional<ContinuityRunbookEntity> findByRunbookId(String runbookId);

    Optional<ContinuityRunbookEntity> findByScenarioCode(String scenarioCode);

    List<ContinuityRunbookEntity> findAllByOrderByRunbookIdAsc();
}
