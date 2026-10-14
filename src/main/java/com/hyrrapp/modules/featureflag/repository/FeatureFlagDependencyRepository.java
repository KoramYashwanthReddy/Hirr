package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.DependencyStatus;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagDependency;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeatureFlagDependencyRepository extends JpaRepository<FeatureFlagDependency, Long>, JpaSpecificationExecutor<FeatureFlagDependency> {

    Optional<FeatureFlagDependency> findByDependentFlagIdAndRequiredFlagId(Long dependentFlagId, Long requiredFlagId);

    List<FeatureFlagDependency> findByDependentFlagIdAndStatus(Long dependentFlagId, DependencyStatus status);

    List<FeatureFlagDependency> findByRequiredFlagIdAndStatus(Long requiredFlagId, DependencyStatus status);

    List<FeatureFlagDependency> findByDependentFlagId(Long dependentFlagId);

    List<FeatureFlagDependency> findByRequiredFlagId(Long requiredFlagId);

    @Query("SELECT d FROM FeatureFlagDependency d JOIN FETCH d.requiredFlag WHERE d.dependentFlag.id = :dependentFlagId AND d.status = :status")
    List<FeatureFlagDependency> findActiveDependenciesWithRequiredFlag(@Param("dependentFlagId") Long dependentFlagId, @Param("status") DependencyStatus status);

    @Query("SELECT d FROM FeatureFlagDependency d JOIN FETCH d.dependentFlag WHERE d.requiredFlag.id = :requiredFlagId AND d.status = :status")
    List<FeatureFlagDependency> findActiveDependentsWithDependentFlag(@Param("requiredFlagId") Long requiredFlagId, @Param("status") DependencyStatus status);

    @Query("SELECT COUNT(DISTINCT d.dependentFlag.id) FROM FeatureFlagDependency d WHERE d.status = 'ACTIVE'")
    long countDistinctFeaturesWithDependencies();

    long countByStatus(DependencyStatus status);
}
