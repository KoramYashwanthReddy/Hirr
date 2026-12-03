package com.hyrrapp.common.contract.role;
import org.springframework.data.domain.*;
import org.springframework.data.repository.Repository;
public interface LegacyRoleMappingRepository extends Repository<LegacyRoleMappingEntity, Long> {
    Page<LegacyRoleMappingEntity> findByTenantIdAndRoleIdOrderByIdAsc(Long tenantId, Long roleId, Pageable pageable);
}
