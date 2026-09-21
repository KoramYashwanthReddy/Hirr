package com.hyrrapp.modules.automation.repository;

import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AutomationExecutionRepository extends JpaRepository<AutomationExecution, Long> {

    Optional<AutomationExecution> findByEventIdAndRuleIdAndActionType(String eventId, Long ruleId, ActionType actionType);

    List<AutomationExecution> findByEventId(String eventId);

    List<AutomationExecution> findByStatusAndNextAttemptAtBeforeOrderByNextAttemptAtAsc(ExecutionStatus status, LocalDateTime nextAttemptAt, Pageable pageable);

    Page<AutomationExecution> findByStatusOrderByCreatedAtDesc(ExecutionStatus status, Pageable pageable);

    Page<AutomationExecution> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByStatus(ExecutionStatus status);
}
