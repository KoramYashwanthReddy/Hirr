package com.hyrrapp.common.continuity.repository;

import com.hyrrapp.common.continuity.entity.ContinuityScenarioEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContinuityScenarioRepository extends JpaRepository<ContinuityScenarioEntity, Long> {

    Optional<ContinuityScenarioEntity> findByScenarioId(String scenarioId);

    Optional<ContinuityScenarioEntity> findByScenarioCode(String scenarioCode);

    List<ContinuityScenarioEntity> findBySeverityOrderByScenarioCodeAsc(String severity);

    List<ContinuityScenarioEntity> findAllByOrderByScenarioCodeAsc();
}
