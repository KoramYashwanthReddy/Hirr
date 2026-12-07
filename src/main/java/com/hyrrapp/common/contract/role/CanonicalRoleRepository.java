package com.hyrrapp.common.contract.role;
import org.springframework.data.domain.*;
import org.springframework.data.repository.Repository;
import java.util.Optional;
public interface CanonicalRoleRepository extends Repository<CanonicalRoleEntity, Long> {
    Optional<CanonicalRoleEntity> findById(Long id);
    Page<CanonicalRoleEntity> findByTenantIdOrderByIdAsc(Long tenantId, Pageable pageable);
    Optional<CanonicalRoleEntity> findByCanonicalIdAndTenantId(String canonicalId, Long tenantId);
}
