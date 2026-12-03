package com.hyrrapp.common.iam.delegation;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DelegationPermissionRepository extends JpaRepository<DelegationPermissionEntity, Long> {
    List<DelegationPermissionEntity> findByDelegationIdOrderByCanonicalPermissionAsc(Long delegationId);
}
