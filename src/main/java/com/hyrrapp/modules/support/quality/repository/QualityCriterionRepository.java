package com.hyrrapp.modules.support.quality.repository;

import com.hyrrapp.modules.support.quality.entity.QualityCriterionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QualityCriterionRepository extends JpaRepository<QualityCriterionEntity, Long> {

    Optional<QualityCriterionEntity> findByCriterionId(String criterionId);

    List<QualityCriterionEntity> findByForm_FormIdOrderByDisplayOrderAsc(String formId);

    void deleteByForm_FormId(String formId);
}

