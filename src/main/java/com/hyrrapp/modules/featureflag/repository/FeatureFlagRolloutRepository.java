package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.FeatureFlagRollout;
import com.hyrrapp.modules.featureflag.entity.RolloutStatus;
import com.hyrrapp.modules.featureflag.entity.RolloutUnit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeatureFlagRolloutRepository extends JpaRepository<FeatureFlagRollout, Long> {

    Optional<FeatureFlagRollout> findByFeatureFlagIdAndEnvironmentIdAndStatus(
            Long featureFlagId, Long environmentId, RolloutStatus status
    );

    Optional<FeatureFlagRollout> findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatus(
            String flagKey, String envKey, RolloutStatus status
    );

    List<FeatureFlagRollout> findByFeatureFlagIdAndEnvironmentId(Long featureFlagId, Long environmentId);

    @Query("SELECT r FROM FeatureFlagRollout r WHERE " +
            "(:featureFlagId IS NULL OR r.featureFlag.id = :featureFlagId) AND " +
            "(:environmentId IS NULL OR r.environment.id = :environmentId) AND " +
            "(:status IS NULL OR r.status = :status) AND " +
            "(:rolloutUnit IS NULL OR r.rolloutUnit = :rolloutUnit) AND " +
            "(CAST(:search AS string) IS NULL OR LOWER(r.name) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) " +
            "OR LOWER(r.description) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) " +
            "OR LOWER(r.featureFlag.name) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) " +
            "OR LOWER(r.featureFlag.flagKey) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))")
    Page<FeatureFlagRollout> searchRollouts(
            @Param("featureFlagId") Long featureFlagId,
            @Param("environmentId") Long environmentId,
            @Param("status") RolloutStatus status,
            @Param("rolloutUnit") RolloutUnit rolloutUnit,
            @Param("search") String search,
            Pageable pageable
    );

    long countByStatus(RolloutStatus status);
}
