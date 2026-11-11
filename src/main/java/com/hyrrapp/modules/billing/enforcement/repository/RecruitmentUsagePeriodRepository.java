package com.hyrrapp.modules.billing.enforcement.repository;

import com.hyrrapp.modules.billing.enforcement.entity.RecruitmentUsagePeriodEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecruitmentUsagePeriodRepository extends JpaRepository<RecruitmentUsagePeriodEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM RecruitmentUsagePeriodEntity p WHERE p.id = :id")
    Optional<RecruitmentUsagePeriodEntity> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM RecruitmentUsagePeriodEntity p WHERE p.companyId = :companyId AND p.featureKey = :featureKey AND p.periodStart <= :now AND p.periodEnd >= :now")
    Optional<RecruitmentUsagePeriodEntity> findCurrentPeriodForUpdate(
            @Param("companyId") Long companyId,
            @Param("featureKey") String featureKey,
            @Param("now") Instant now
    );

    @Query("SELECT p FROM RecruitmentUsagePeriodEntity p WHERE p.companyId = :companyId AND p.featureKey = :featureKey AND p.periodStart <= :now AND p.periodEnd >= :now")
    Optional<RecruitmentUsagePeriodEntity> findCurrentPeriod(
            @Param("companyId") Long companyId,
            @Param("featureKey") String featureKey,
            @Param("now") Instant now
    );

    Optional<RecruitmentUsagePeriodEntity> findFirstByCompanyIdAndFeatureKeyOrderByPeriodEndDesc(Long companyId, String featureKey);

    List<RecruitmentUsagePeriodEntity> findByCompanyId(Long companyId);

    @Query("SELECT p FROM RecruitmentUsagePeriodEntity p WHERE p.companyId = :companyId AND p.periodStart <= :now AND p.periodEnd >= :now")
    List<RecruitmentUsagePeriodEntity> findActivePeriodsForCompany(
            @Param("companyId") Long companyId,
            @Param("now") Instant now
    );
}

