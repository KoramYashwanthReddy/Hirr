package com.hyrrapp.modules.candidate.planner.repository;

import com.hyrrapp.modules.candidate.planner.entity.CandidatePlannerReminder;
import com.hyrrapp.modules.candidate.planner.entity.ReminderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface CandidatePlannerReminderRepository extends JpaRepository<CandidatePlannerReminder, Long> {

    Optional<CandidatePlannerReminder> findByIdAndUserId(Long id, Long userId);

    List<CandidatePlannerReminder> findByTaskIdOrderByRemindAtAsc(Long taskId);

    List<CandidatePlannerReminder> findByUserIdOrderByRemindAtAsc(Long userId);

    List<CandidatePlannerReminder> findByStatusAndRemindAtBefore(ReminderStatus status, LocalDateTime threshold);

    List<CandidatePlannerReminder> findByTaskIdAndStatus(Long taskId, ReminderStatus status);

    long countByUserIdAndStatus(Long userId, ReminderStatus status);

    void deleteByTaskId(Long taskId);
}

