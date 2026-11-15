package com.hyrrapp.modules.support.technical.problem.repository;

import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemFiveWhysEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportProblemFiveWhysRepository extends JpaRepository<SupportProblemFiveWhysEntity, Long> {

    Optional<SupportProblemFiveWhysEntity> findByStepId(String stepId);

    List<SupportProblemFiveWhysEntity> findByProblemIdOrderByWhyOrderAsc(Long problemId);

    void deleteByProblemId(Long problemId);

    long countByProblemId(Long problemId);
}
