package com.hyrrapp.modules.application.repository;

import com.hyrrapp.modules.application.entity.ApplicationFollowupTask;
import com.hyrrapp.modules.application.enums.FollowupTaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface ApplicationFollowupTaskRepository extends JpaRepository<ApplicationFollowupTask, Long> {

    List<ApplicationFollowupTask> findByApplicationIdOrderByDueAtAsc(Long applicationId);

    List<ApplicationFollowupTask> findByCompanyIdAndApplicationIdOrderByDueAtAsc(Long companyId, Long applicationId);

    List<ApplicationFollowupTask> findByCompanyIdAndAssignedUserIdAndStatusIn(
            Long companyId, Long assignedUserId, Collection<FollowupTaskStatus> statuses);

    List<ApplicationFollowupTask> findByCompanyIdAndDueAtBeforeAndStatusIn(
            Long companyId, LocalDateTime dueAt, Collection<FollowupTaskStatus> statuses);

    int countByApplicationIdAndStatus(Long applicationId, FollowupTaskStatus status);

    @Query("SELECT COUNT(t) FROM ApplicationFollowupTask t WHERE t.applicationId = :applicationId AND t.status IN :statuses")
    int countByApplicationIdAndStatusIn(@Param("applicationId") Long applicationId, @Param("statuses") Collection<FollowupTaskStatus> statuses);

    @Query("SELECT COUNT(t) FROM ApplicationFollowupTask t WHERE t.companyId = :companyId AND t.dueAt < :now AND t.status IN ('PENDING', 'IN_PROGRESS')")
    int countOverdueTasks(@Param("companyId") Long companyId, @Param("now") LocalDateTime now);
}

