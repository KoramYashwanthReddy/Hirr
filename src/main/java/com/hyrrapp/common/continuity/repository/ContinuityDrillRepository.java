package com.hyrrapp.common.continuity.repository;

import com.hyrrapp.common.continuity.entity.ContinuityDrillEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContinuityDrillRepository extends JpaRepository<ContinuityDrillEntity, Long> {

    Optional<ContinuityDrillEntity> findByDrillId(String drillId);

    List<ContinuityDrillEntity> findByScenarioCodeOrderByStartedAtDesc(String scenarioCode);

    List<ContinuityDrillEntity> findAllByOrderByStartedAtDesc();
}
