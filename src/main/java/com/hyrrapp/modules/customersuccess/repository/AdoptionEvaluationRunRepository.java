package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.AdoptionEvaluationRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AdoptionEvaluationRunRepository extends JpaRepository<AdoptionEvaluationRunEntity, Long> {

    Optional<AdoptionEvaluationRunEntity> findByRunId(String runId);

    List<AdoptionEvaluationRunEntity> findTop10ByOrderByStartedAtDesc();
}

