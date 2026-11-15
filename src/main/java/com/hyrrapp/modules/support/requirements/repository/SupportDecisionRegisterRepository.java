package com.hyrrapp.modules.support.requirements.repository;

import com.hyrrapp.modules.support.requirements.entity.DecisionCategory;
import com.hyrrapp.modules.support.requirements.entity.SupportDecisionRegisterEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDecisionRegisterRepository extends JpaRepository<SupportDecisionRegisterEntity, Long> {

    Optional<SupportDecisionRegisterEntity> findByDecisionId(String decisionId);

    List<SupportDecisionRegisterEntity> findByCategoryOrderByIdAsc(DecisionCategory category);

    List<SupportDecisionRegisterEntity> findByStatusOrderByIdAsc(String status);

    List<SupportDecisionRegisterEntity> findAllByOrderByIdAsc();
}

