package com.hyrrapp.common.contract.role;
import org.springframework.data.domain.*;
import org.springframework.data.repository.Repository;
public interface CanonicalRoleVersionRepository extends Repository<CanonicalRoleVersionEntity, Long> {
    Page<CanonicalRoleVersionEntity> findByRoleIdOrderByRevisionDesc(Long roleId, Pageable pageable);
}
