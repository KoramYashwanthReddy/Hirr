package com.hyrrapp.modules.support.technical.problem.repository;

import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportProblemRepository extends JpaRepository<SupportProblemEntity, Long>, JpaSpecificationExecutor<SupportProblemEntity> {

    Optional<SupportProblemEntity> findByProblemReference(String problemReference);

    List<SupportProblemEntity> findByStatus(String status);

    List<SupportProblemEntity> findByCategory(String category);

    List<SupportProblemEntity> findBySeverity(String severity);

    List<SupportProblemEntity> findAllByOrderByCreatedAtDesc();

    long countByStatus(String status);

    long countBySeverity(String severity);
}
