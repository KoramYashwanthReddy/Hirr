package com.hyrrapp.modules.support.technical.problem.repository;

import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemCorrectiveActionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportProblemCorrectiveActionRepository extends JpaRepository<SupportProblemCorrectiveActionEntity, Long> {

    Optional<SupportProblemCorrectiveActionEntity> findByActionReference(String actionReference);

    List<SupportProblemCorrectiveActionEntity> findByProblemIdOrderByCreatedAtDesc(Long problemId);

    List<SupportProblemCorrectiveActionEntity> findByStatus(String status);

    long countByProblemId(Long problemId);
}
