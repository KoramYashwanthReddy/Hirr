package com.hyrrapp.common.iam.compliance;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CompliancePolicyRepository extends JpaRepository<CompliancePolicyEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from CompliancePolicyEntity p where p.id = :id")
    Optional<CompliancePolicyEntity> findByIdForUpdate(@Param("id") Long id);

    @Query("select p from CompliancePolicyEntity p where (:tenantId is null or p.tenantId = :tenantId) order by p.createdAt desc, p.id desc")
    List<CompliancePolicyEntity> findFiltered(@Param("tenantId") Long tenantId);
}
