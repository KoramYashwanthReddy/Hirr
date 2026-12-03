package com.hyrrapp.common.iam.accessrequest;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.*;
public interface ApprovalTaskRepository extends JpaRepository<ApprovalTaskEntity, Long> {
    Page<ApprovalTaskEntity> findByApproverIdOrderByDueAtAscIdAsc(Long approverId, Pageable pageable);
    List<ApprovalTaskEntity> findByRequestIdOrderByIdAsc(Long requestId);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select t from ApprovalTaskEntity t where t.id = :id") Optional<ApprovalTaskEntity> findByIdForUpdate(@Param("id") Long id);
}
