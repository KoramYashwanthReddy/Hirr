package com.hyrrapp.common.slo.repository;

import com.hyrrapp.common.slo.entity.SloEvaluationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SloEvaluationRepository extends JpaRepository<SloEvaluationEntity, Long> {
    Optional<SloEvaluationEntity> findByEvaluationId(String evaluationId);
    List<SloEvaluationEntity> findBySloIdOrderByEvaluatedAtDesc(String sloId);
    List<SloEvaluationEntity> findByReliabilityState(String reliabilityState);
    List<SloEvaluationEntity> findAllByOrderByEvaluatedAtDesc();
}

