package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.HiringDecisionAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HiringDecisionActionRepository extends JpaRepository<HiringDecisionAction, Long> {

    List<HiringDecisionAction> findByDecisionIdOrderByCreatedAtAsc(Long decisionId);

    List<HiringDecisionAction> findByDecisionIdOrderByCreatedAtDesc(Long decisionId);
}

