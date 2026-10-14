package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.FeatureFlagDependencyHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FeatureFlagDependencyHistoryRepository extends JpaRepository<FeatureFlagDependencyHistory, Long> {

    List<FeatureFlagDependencyHistory> findByDependencyIdOrderByCreatedAtDesc(Long dependencyId);

    List<FeatureFlagDependencyHistory> findByDependentFlagIdOrderByCreatedAtDesc(Long dependentFlagId);

    List<FeatureFlagDependencyHistory> findByRequiredFlagIdOrderByCreatedAtDesc(Long requiredFlagId);
}
