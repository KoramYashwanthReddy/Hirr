package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.CompanyOverrideStatus;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagCompanyOverride;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface FeatureFlagCompanyOverrideRepository extends JpaRepository<FeatureFlagCompanyOverride, Long>, JpaSpecificationExecutor<FeatureFlagCompanyOverride> {

    @Query("SELECT o FROM FeatureFlagCompanyOverride o WHERE o.company.id = :companyId " +
           "AND o.featureFlag.id = :flagId " +
           "AND (o.environment.id = :envId OR (o.environment IS NULL AND :envId IS NULL)) " +
           "AND o.status IN :statuses")
    Optional<FeatureFlagCompanyOverride> findExactOverride(
            @Param("companyId") Long companyId,
            @Param("flagId") Long flagId,
            @Param("envId") Long envId,
            @Param("statuses") Collection<CompanyOverrideStatus> statuses
    );

    @Query("SELECT o FROM FeatureFlagCompanyOverride o WHERE o.company.id = :companyId " +
           "AND o.featureFlag.id = :flagId " +
           "AND (o.environment.id = :envId OR o.environment IS NULL) " +
           "AND o.status IN ('ACTIVE', 'SCHEDULED') " +
           "ORDER BY o.environment.id DESC NULLS LAST")
    List<FeatureFlagCompanyOverride> findApplicableOverrides(
            @Param("companyId") Long companyId,
            @Param("flagId") Long flagId,
            @Param("envId") Long envId
    );

    @Query("SELECT o FROM FeatureFlagCompanyOverride o WHERE o.status = 'ACTIVE' " +
           "AND o.expiresAt IS NOT NULL AND o.expiresAt <= :now")
    List<FeatureFlagCompanyOverride> findExpiredActiveOverrides(@Param("now") Instant now);

    @Query("SELECT o FROM FeatureFlagCompanyOverride o WHERE o.status = 'SCHEDULED' " +
           "AND o.startsAt <= :now AND (o.expiresAt IS NULL OR o.expiresAt > :now)")
    List<FeatureFlagCompanyOverride> findDueScheduledOverrides(@Param("now") Instant now);

    List<FeatureFlagCompanyOverride> findByCompanyId(Long companyId);

    List<FeatureFlagCompanyOverride> findByFeatureFlagId(Long featureFlagId);

    List<FeatureFlagCompanyOverride> findByEnvironmentId(Long environmentId);

    long countByStatus(CompanyOverrideStatus status);
}
