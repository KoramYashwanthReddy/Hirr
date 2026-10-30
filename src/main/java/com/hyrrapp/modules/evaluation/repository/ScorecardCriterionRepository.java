package com.hyrrapp.modules.evaluation.repository;

import com.hyrrapp.modules.evaluation.entity.ScorecardCriterion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScorecardCriterionRepository extends JpaRepository<ScorecardCriterion, Long> {

    List<ScorecardCriterion> findByScorecardIdOrderBySequenceOrderAsc(Long scorecardId);

    void deleteByScorecardId(Long scorecardId);
}

