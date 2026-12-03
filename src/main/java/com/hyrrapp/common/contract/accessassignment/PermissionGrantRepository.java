package com.hyrrapp.common.contract.accessassignment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;

public interface PermissionGrantRepository extends JpaRepository<PermissionGrantEntity, Long> {
    List<PermissionGrantEntity> findByPrincipalIdOrderByIdAsc(Long principalId);
    boolean existsByPrincipalIdAndCanonicalPermissionAndEffectAndScopeTypeAndTenantIdAndScopeId(
            Long principalId, String canonicalPermission, AccessAssignmentModels.GrantEffect effect,
            AccessAssignmentModels.ScopeType scopeType, Long tenantId, String scopeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select permissionGrant from PermissionGrantEntity permissionGrant where permissionGrant.status = :status and permissionGrant.expiresAt <= :now")
    List<PermissionGrantEntity> findExpiringForUpdate(@Param("status") AccessAssignmentModels.AssignmentStatus status,
                                                       @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select permissionGrant from PermissionGrantEntity permissionGrant where permissionGrant.status = :status and permissionGrant.effectiveAt <= :now and (permissionGrant.expiresAt is null or permissionGrant.expiresAt > :now)")
    List<PermissionGrantEntity> findActivatingForUpdate(@Param("status") AccessAssignmentModels.AssignmentStatus status,
                                                        @Param("now") Instant now);
}
