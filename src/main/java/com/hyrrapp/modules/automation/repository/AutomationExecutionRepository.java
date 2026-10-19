package com.hyrrapp.modules.automation.repository;

import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AutomationExecutionRepository extends JpaRepository<AutomationExecution, Long> {

    Optional<AutomationExecution> findByEventIdAndRuleIdAndActionType(String eventId, Long ruleId, ActionType actionType);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AutomationExecution> findWithLockByEventIdAndRuleIdAndActionType(String eventId, Long ruleId, ActionType actionType);

    Optional<AutomationExecution> findByIdAndClaimToken(Long id, String claimToken);

    List<AutomationExecution> findByStatusAndClaimUntilBefore(ExecutionStatus status, LocalDateTime claimUntil);

    List<AutomationExecution> findByEventId(String eventId);

    List<AutomationExecution> findByEventIdOrderByCreatedAtDesc(String eventId);

    List<AutomationExecution> findByEventIdAndRuleIdIn(String eventId, java.util.Collection<Long> ruleIds);

    Optional<AutomationExecution> findByIdAndRuleIdIn(Long id, java.util.Collection<Long> ruleIds);

    List<AutomationExecution> findByRuleIdOrderByCreatedAtDesc(Long ruleId);

    List<AutomationExecution> findByRuleIdInOrderByCreatedAtDesc(java.util.Collection<Long> ruleIds);

    List<AutomationExecution> findByRuleIdInAndCreatedAtAfter(java.util.Collection<Long> ruleIds, LocalDateTime after);

    List<AutomationExecution> findByRuleIdInAndCreatedAtBetween(java.util.Collection<Long> ruleIds, LocalDateTime from, LocalDateTime to);

    List<AutomationExecution> findByRuleIdAndCreatedAtBetween(Long ruleId, LocalDateTime from, LocalDateTime to);

    List<AutomationExecution> findByUserIdAndCreatedAtBetween(Long userId, LocalDateTime from, LocalDateTime to);

    long countByRuleIdInAndStatus(java.util.Collection<Long> ruleIds, ExecutionStatus status);

    List<AutomationExecution> findByStatusAndNextAttemptAtBeforeOrderByNextAttemptAtAsc(ExecutionStatus status, LocalDateTime nextAttemptAt, Pageable pageable);

    Page<AutomationExecution> findByStatusOrderByCreatedAtDesc(ExecutionStatus status, Pageable pageable);

    Page<AutomationExecution> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<AutomationExecution> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    Page<AutomationExecution> findByCompanyIdAndStatusOrderByCreatedAtDesc(Long companyId, ExecutionStatus status, Pageable pageable);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndStatus(Long companyId, ExecutionStatus status);

    long countByUserId(Long userId);

    long countByUserIdAndStatus(Long userId, ExecutionStatus status);

    long countByStatus(ExecutionStatus status);
}
