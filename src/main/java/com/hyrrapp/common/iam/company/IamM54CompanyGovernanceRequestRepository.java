package com.hyrrapp.common.iam.company;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import static com.hyrrapp.common.iam.company.IamCompanyModels.CompanyRequestStatus;

public interface IamM54CompanyGovernanceRequestRepository extends JpaRepository<IamM54CompanyGovernanceRequestEntity, Long> {
    Page<IamM54CompanyGovernanceRequestEntity> findByTenantIdOrderByRequestedAtDescIdDesc(Long tenantId, Pageable pageable);
    long countByTenantIdAndStatus(Long tenantId, CompanyRequestStatus status);
}
