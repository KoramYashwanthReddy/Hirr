package com.hyrrapp.common.contract.accessassignment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;

public interface RoleAssignmentRepository extends JpaRepository<RoleAssignmentEntity, Long> {
    List<RoleAssignmentEntity> findByPrincipalIdOrderByIdAsc(Long principalId);
    boolean existsByPrincipalIdAndCanonicalRoleAndScopeTypeAndTenantIdAndScopeIdAndSourceAndStatus(
            Long principalId, String canonicalRole, AccessAssignmentModels.ScopeType scopeType, Long tenantId,
            String scopeId, AccessAssignmentModels.AssignmentSource source, AccessAssignmentModels.AssignmentStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select assignment from RoleAssignmentEntity assignment where assignment.status = :status and assignment.expiresAt <= :now")
    List<RoleAssignmentEntity> findExpiringForUpdate(@Param("status") AccessAssignmentModels.AssignmentStatus status,
                                                      @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select assignment from RoleAssignmentEntity assignment where assignment.status = :status and assignment.effectiveAt <= :now and (assignment.expiresAt is null or assignment.expiresAt > :now)")
    List<RoleAssignmentEntity> findActivatingForUpdate(@Param("status") AccessAssignmentModels.AssignmentStatus status,
                                                        @Param("now") Instant now);
}
