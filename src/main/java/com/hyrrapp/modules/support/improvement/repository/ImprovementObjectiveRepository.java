package com.hyrrapp.modules.support.improvement.repository;

import com.hyrrapp.modules.support.improvement.entity.ImprovementObjectiveEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ImprovementObjectiveRepository extends JpaRepository<ImprovementObjectiveEntity, Long> {

    Optional<ImprovementObjectiveEntity> findByObjectiveId(String objectiveId);

    List<ImprovementObjectiveEntity> findByPlan_PlanIdOrderByCreatedAtAsc(String planId);
}

