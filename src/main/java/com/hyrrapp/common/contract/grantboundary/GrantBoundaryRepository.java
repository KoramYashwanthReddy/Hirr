package com.hyrrapp.common.contract.grantboundary;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.List;

public interface GrantBoundaryRepository extends JpaRepository<GrantBoundaryEntity, Long> {
    /** Must be invoked in the same transaction as any eventual protected mutation. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from GrantBoundaryEntity b where b.actorId = :actorId and b.targetId = :targetId and b.scopeType = :scopeType and ((:tenantId is null and b.tenantId is null) or b.tenantId = :tenantId) and b.operation = :operation and b.canonicalIdentifier = :identifier and b.status = 'ACTIVE' order by b.id")
    List<GrantBoundaryEntity> lockCandidates(@Param("actorId") Long actorId, @Param("targetId") Long targetId,
            @Param("scopeType") String scopeType, @Param("tenantId") Long tenantId,
            @Param("operation") String operation, @Param("identifier") String identifier);
}
