package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.FeatureFlagEnvironmentConfig;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeatureFlagEnvironmentConfigRepository extends JpaRepository<FeatureFlagEnvironmentConfig, Long> {

    Optional<FeatureFlagEnvironmentConfig> findByFeatureFlagIdAndEnvironmentId(Long featureFlagId, Long environmentId);

    Optional<FeatureFlagEnvironmentConfig> findByFeatureFlagFlagKeyAndEnvironmentKey(String flagKey, String envKey);

    List<FeatureFlagEnvironmentConfig> findByEnvironmentId(Long environmentId);

    List<FeatureFlagEnvironmentConfig> findByFeatureFlagId(Long featureFlagId);

    long countByEnvironmentId(Long environmentId);

    long countByEnvironmentIdAndEnabledTrue(Long environmentId);

    void deleteByEnvironmentId(Long environmentId);

    void deleteByFeatureFlagId(Long featureFlagId);

    @Query("SELECT c FROM FeatureFlagEnvironmentConfig c WHERE c.environment.id = :environmentId AND " +
            "(CAST(:search AS string) IS NULL OR LOWER(c.featureFlag.name) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) " +
            "OR LOWER(c.featureFlag.flagKey) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) " +
            "OR LOWER(c.featureFlag.description) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))")
    Page<FeatureFlagEnvironmentConfig> searchByEnvironment(
            @Param("environmentId") Long environmentId,
            @Param("search") String search,
            Pageable pageable
    );
}
