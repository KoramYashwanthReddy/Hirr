package com.hyrrapp.common.saga;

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
public interface SagaStepExecutionRepository extends JpaRepository<SagaStepExecution, Long> {

    List<SagaStepExecution> findBySagaIdOrderByStepSequenceAsc(String sagaId);

    Optional<SagaStepExecution> findBySagaIdAndStepName(String sagaId, String stepName);

    Optional<SagaStepExecution> findBySagaIdAndStepSequence(String sagaId, Integer stepSequence);

    Optional<SagaStepExecution> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    long countByStatus(SagaStepStatus status);

    @Modifying
    @Query("DELETE FROM SagaStepExecution s WHERE s.sagaId IN (SELECT i.sagaId FROM SagaInstance i WHERE i.status IN :terminalStatuses AND i.completedAt < :cutoff)")
    int deleteBySagaCompletedBefore(@Param("terminalStatuses") Collection<SagaStatus> terminalStatuses,
                                    @Param("cutoff") LocalDateTime cutoff);
}
