package com.hyrrapp.common.iam.company;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IamM54CompanyCustomRoleRepository extends JpaRepository<IamM54CompanyCustomRoleEntity, Long> {
    List<IamM54CompanyCustomRoleEntity> findByTenantIdOrderByIdAsc(Long tenantId);
    boolean existsByTenantIdAndRoleCode(Long tenantId, String roleCode);
}
