package com.hyrrapp.common.iam.company;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IamM54CompanyCustomRoleRepository extends JpaRepository<IamM54CompanyCustomRoleEntity, Long> {
    List<IamM54CompanyCustomRoleEntity> findByTenantIdOrderByIdAsc(Long tenantId);
    boolean existsByTenantIdAndRoleCode(Long tenantId, String roleCode);
    Optional<IamM54CompanyCustomRoleEntity> findByTenantIdAndRoleCode(Long tenantId, String roleCode);
}
