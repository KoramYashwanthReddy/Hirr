package com.hyrrapp.common.iam.matrix;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IamM52RolePermissionMappingRepository extends JpaRepository<IamM52RolePermissionMappingEntity, Long> {
    List<IamM52RolePermissionMappingEntity> findByTenantIdIsNull();
    List<IamM52RolePermissionMappingEntity> findByTenantId(Long tenantId);
    List<IamM52RolePermissionMappingEntity> findByCanonicalRoleId(String canonicalRoleId);
    long countByPermissionKey(String permissionKey);
}
