package com.hyrrapp.modules.support.technical.problem.repository;

import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemHypothesisEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportProblemHypothesisRepository extends JpaRepository<SupportProblemHypothesisEntity, Long> {

    Optional<SupportProblemHypothesisEntity> findByHypothesisReference(String hypothesisReference);

    List<SupportProblemHypothesisEntity> findByProblemIdOrderByHypothesisOrderAsc(Long problemId);

    List<SupportProblemHypothesisEntity> findByProblemIdAndStatus(Long problemId, String status);

    long countByProblemId(Long problemId);
}
