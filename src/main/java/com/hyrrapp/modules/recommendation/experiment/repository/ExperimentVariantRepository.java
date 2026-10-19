package com.hyrrapp.modules.recommendation.experiment.repository;

import com.hyrrapp.modules.recommendation.experiment.entity.ExperimentVariant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExperimentVariantRepository extends JpaRepository<ExperimentVariant, Long> {

    List<ExperimentVariant> findByExperimentId(Long experimentId);

    List<ExperimentVariant> findByExperimentIdAndActiveTrue(Long experimentId);

    Optional<ExperimentVariant> findByExperimentIdAndVariantKey(Long experimentId, String variantKey);

    Optional<ExperimentVariant> findByExperimentIdAndIsControlTrue(Long experimentId);
}
