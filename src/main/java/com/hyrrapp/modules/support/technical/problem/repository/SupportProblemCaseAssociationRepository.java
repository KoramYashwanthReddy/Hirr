package com.hyrrapp.modules.support.technical.problem.repository;

import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemCaseAssociationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportProblemCaseAssociationRepository extends JpaRepository<SupportProblemCaseAssociationEntity, Long> {

    List<SupportProblemCaseAssociationEntity> findByProblemId(Long problemId);

    List<SupportProblemCaseAssociationEntity> findByCaseId(String caseId);

    Optional<SupportProblemCaseAssociationEntity> findByProblemIdAndCaseId(Long problemId, String caseId);

    boolean existsByProblemIdAndCaseId(Long problemId, String caseId);

    void deleteByProblemIdAndCaseId(Long problemId, String caseId);

    long countByProblemId(Long problemId);
}
