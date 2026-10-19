package com.hyrrapp.modules.billing.capability;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeatureDependencyRepository extends JpaRepository<FeatureDependencyEntity, Long> {

    List<FeatureDependencyEntity> findByFeatureCodeAndIsActiveTrue(String featureCode);

    List<FeatureDependencyEntity> findByDependsOnFeatureCodeAndIsActiveTrue(String dependsOnFeatureCode);

    List<FeatureDependencyEntity> findByFeatureCode(String featureCode);

    Optional<FeatureDependencyEntity> findByFeatureCodeAndDependsOnFeatureCode(String featureCode, String dependsOnFeatureCode);

    boolean existsByFeatureCodeAndDependsOnFeatureCodeAndIsActiveTrue(String featureCode, String dependsOnFeatureCode);
}
