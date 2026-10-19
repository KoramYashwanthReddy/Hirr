package com.hyrrapp.modules.billing.organization;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OrganizationBillingProfileRepository extends JpaRepository<OrganizationBillingProfileEntity, Long> {

    Optional<OrganizationBillingProfileEntity> findByCompanyId(Long companyId);

    Optional<OrganizationBillingProfileEntity> findByBillingAccountId(Long billingAccountId);

    boolean existsByCompanyId(Long companyId);
}
