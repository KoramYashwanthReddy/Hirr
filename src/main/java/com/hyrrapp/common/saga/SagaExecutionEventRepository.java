package com.hyrrapp.common.saga;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface SagaExecutionEventRepository extends JpaRepository<SagaExecutionEvent, Long> {

    List<SagaExecutionEvent> findBySagaIdOrderByCreatedAtAsc(String sagaId);

    @Modifying
    @Query("DELETE FROM SagaExecutionEvent e WHERE e.sagaId IN (SELECT i.sagaId FROM SagaInstance i WHERE i.status IN :terminalStatuses AND i.completedAt < :cutoff)")
    int deleteBySagaCompletedBefore(@Param("terminalStatuses") Collection<SagaStatus> terminalStatuses,
                                    @Param("cutoff") LocalDateTime cutoff);
}
