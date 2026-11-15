package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.CompanyOnboardingMilestoneEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyOnboardingMilestoneRepository extends JpaRepository<CompanyOnboardingMilestoneEntity, Long> {

    Optional<CompanyOnboardingMilestoneEntity> findByMilestoneId(String milestoneId);

    List<CompanyOnboardingMilestoneEntity> findByOnboarding_OnboardingIdOrderByDisplayOrderAsc(String onboardingId);

    long countByOnboarding_OnboardingIdAndRequiredFlagTrue(String onboardingId);

    long countByOnboarding_OnboardingIdAndRequiredFlagTrueAndStatus(String onboardingId, String status);

    @Query("SELECT m FROM CompanyOnboardingMilestoneEntity m WHERE m.requiredFlag = true AND m.status NOT IN ('COMPLETED', 'SKIPPED') AND m.targetDate < :now ORDER BY m.targetDate ASC")
    List<CompanyOnboardingMilestoneEntity> findOverdueRequiredMilestones(@Param("now") LocalDateTime now);

    @Query("SELECT COUNT(m) FROM CompanyOnboardingMilestoneEntity m WHERE m.requiredFlag = true AND m.status NOT IN ('COMPLETED', 'SKIPPED') AND m.targetDate < :now")
    long countOverdueRequiredMilestones(@Param("now") LocalDateTime now);
}

