package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.OnboardingBlockerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OnboardingBlockerRepository extends JpaRepository<OnboardingBlockerEntity, Long> {

    Optional<OnboardingBlockerEntity> findByBlockerId(String blockerId);

    List<OnboardingBlockerEntity> findByOnboardingIdOrderByCreatedAtDesc(String onboardingId);

    List<OnboardingBlockerEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<OnboardingBlockerEntity> findByOnboardingIdAndStatusIn(String onboardingId, List<String> statuses);

    long countByStatus(String status);

    long countBySeverityAndStatus(String severity, String status);
}

