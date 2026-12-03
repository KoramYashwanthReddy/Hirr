package com.hyrrapp.common.iam.accessrequest;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;

public interface AccessRequestRepository extends JpaRepository<AccessRequestEntity, Long> {
    Page<AccessRequestEntity> findByRequesterIdOrderByCreatedAtDescIdDesc(Long requesterId, Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select r from AccessRequestEntity r where r.id = :id")
    Optional<AccessRequestEntity> findByIdForUpdate(@Param("id") Long id);
}
