package com.hyrrapp.common.iam.delegation;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface DelegationRepository extends JpaRepository<DelegationEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select d from DelegationEntity d where d.id = :id")
    Optional<DelegationEntity> findByIdForUpdate(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select d from DelegationEntity d where d.parentDelegationId = :parentId")
    List<DelegationEntity> findByParentDelegationIdForUpdate(@Param("parentId") Long parentId);
}
