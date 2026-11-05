package com.hyrrapp.modules.messaging.reliability.repository;

import com.hyrrapp.modules.messaging.reliability.entity.EventReconciliationItemEntity;
import com.hyrrapp.modules.messaging.reliability.enums.InconsistencyType;
import com.hyrrapp.modules.messaging.reliability.enums.RepairStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EventReconciliationItemRepository extends JpaRepository<EventReconciliationItemEntity, Long> {

    List<EventReconciliationItemEntity> findByRunId(String runId);

    Page<EventReconciliationItemEntity> findByRunId(String runId, Pageable pageable);

    Optional<EventReconciliationItemEntity> findByRunIdAndItemRef(String runId, String itemRef);

    long countByRunIdAndRepairStatus(String runId, RepairStatus repairStatus);

    long countByInconsistencyType(InconsistencyType inconsistencyType);
}

