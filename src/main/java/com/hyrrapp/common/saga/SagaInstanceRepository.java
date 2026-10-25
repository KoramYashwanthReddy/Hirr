package com.hyrrapp.common.saga;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface SagaInstanceRepository extends JpaRepository<SagaInstance, Long> {

    Optional<SagaInstance> findBySagaId(String sagaId);

    Optional<SagaInstance> findBySagaIdAndClaimToken(String sagaId, String claimToken);

    List<SagaInstance> findByStatusAndClaimUntilBefore(SagaStatus status, LocalDateTime claimUntil);

    List<SagaInstance> findByStatusInAndClaimUntilIsNullOrderByCreatedAtAsc(Collection<SagaStatus> statuses, Pageable pageable);

    Page<SagaInstance> findByTenantIdOrderByCreatedAtDesc(String tenantId, Pageable pageable);

    Page<SagaInstance> findByStatusOrderByCreatedAtDesc(SagaStatus status, Pageable pageable);

    Page<SagaInstance> findBySagaTypeOrderByCreatedAtDesc(String sagaType, Pageable pageable);

    Page<SagaInstance> findByTenantIdAndStatusOrderByCreatedAtDesc(String tenantId, SagaStatus status, Pageable pageable);

    long countByStatus(SagaStatus status);

    long countByTenantIdAndStatus(String tenantId, SagaStatus status);

    // Retention purge: Strictly deletes terminal completed/compensated records older than cutoff
    @Modifying
    @Query("DELETE FROM SagaInstance s WHERE s.status IN :terminalStatuses AND s.completedAt < :cutoff")
    int deleteByStatusInAndCompletedAtBefore(@Param("terminalStatuses") Collection<SagaStatus> terminalStatuses,
                                            @Param("cutoff") LocalDateTime cutoff);
}
