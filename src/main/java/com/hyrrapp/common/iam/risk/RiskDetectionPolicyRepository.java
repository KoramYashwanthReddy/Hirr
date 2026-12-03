package com.hyrrapp.common.iam.risk;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

import static com.hyrrapp.common.iam.risk.AccessRiskModels.PolicyStatus;

public interface RiskDetectionPolicyRepository extends JpaRepository<RiskDetectionPolicyEntity, Long> {
    @Query("select p from RiskDetectionPolicyEntity p where p.status = :status and (p.tenantId is null or p.tenantId = :tenantId) order by p.id asc")
    List<RiskDetectionPolicyEntity> findActiveApplicable(@Param("status") PolicyStatus status, @Param("tenantId") Long tenantId);
    long countByStatus(PolicyStatus status);
    long countByTenantIdAndStatus(Long tenantId, PolicyStatus status);
}
