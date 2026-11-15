package com.hyrrapp.modules.support.technical.problem.repository;

import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemWorkaroundEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportProblemWorkaroundRepository extends JpaRepository<SupportProblemWorkaroundEntity, Long> {

    Optional<SupportProblemWorkaroundEntity> findByWorkaroundReference(String workaroundReference);

    List<SupportProblemWorkaroundEntity> findByProblemIdOrderByCreatedAtDesc(Long problemId);

    List<SupportProblemWorkaroundEntity> findByProblemIdAndStatus(Long problemId, String status);

    long countByProblemId(Long problemId);
}
