package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyOnboarding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanyOnboardingRepository extends JpaRepository<CompanyOnboarding, Long> {
    Optional<CompanyOnboarding> findByCompanyId(Long companyId);
}
