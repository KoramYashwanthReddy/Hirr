package com.hyrrapp.modules.integration.governance.repository;

import com.hyrrapp.modules.integration.governance.entity.IntegrationCompliancePolicy;
import com.hyrrapp.modules.integration.governance.model.CompliancePolicyCategory;
import com.hyrrapp.modules.integration.governance.model.CompliancePolicyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IntegrationCompliancePolicyRepository extends JpaRepository<IntegrationCompliancePolicy, Long> {

    @Query("SELECT p FROM IntegrationCompliancePolicy p WHERE " +
            "(:isPlatformAdmin = true OR p.companyId = :companyId OR p.companyId IS NULL) " +
            "ORDER BY p.updatedAt DESC")
    List<IntegrationCompliancePolicy> findAccessiblePolicies(
            @Param("isPlatformAdmin") boolean isPlatformAdmin,
            @Param("companyId") Long companyId
    );

    @Query("SELECT p FROM IntegrationCompliancePolicy p WHERE " +
            "(:isPlatformAdmin = true OR p.companyId = :companyId OR p.companyId IS NULL) AND " +
            "p.category = :category AND p.status = 'ACTIVE' ORDER BY p.version DESC")
    List<IntegrationCompliancePolicy> findActivePoliciesByCategory(
            @Param("isPlatformAdmin") boolean isPlatformAdmin,
            @Param("companyId") Long companyId,
            @Param("category") CompliancePolicyCategory category
    );

    Optional<IntegrationCompliancePolicy> findFirstByCategoryAndCompanyIdAndStatusOrderByVersionDesc(
            CompliancePolicyCategory category,
            Long companyId,
            CompliancePolicyStatus status
    );

    Optional<IntegrationCompliancePolicy> findFirstByCategoryAndCompanyIdIsNullAndStatusOrderByVersionDesc(
            CompliancePolicyCategory category,
            CompliancePolicyStatus status
    );
}
