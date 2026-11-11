package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.CompanyReferralPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanyReferralPolicyRepository extends JpaRepository<CompanyReferralPolicyEntity, Long> {

    Optional<CompanyReferralPolicyEntity> findByIdAndCompanyId(Long id, Long companyId);

    Optional<CompanyReferralPolicyEntity> findByCompanyId(Long companyId);

    boolean existsByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyId(Long companyId);

    void deleteByCompanyId(Long companyId);

    long deleteByIdAndCompanyId(Long id, Long companyId);
}
