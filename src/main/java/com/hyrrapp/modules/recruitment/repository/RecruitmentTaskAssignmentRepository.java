package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.RecruitmentTaskAssignment;
import com.hyrrapp.modules.recruitment.enums.TaskAssignmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface RecruitmentTaskAssignmentRepository extends JpaRepository<RecruitmentTaskAssignment, Long> {

    List<RecruitmentTaskAssignment> findByApplicationId(Long applicationId);

    List<RecruitmentTaskAssignment> findByAssigneeIdAndStatus(Long assigneeId, TaskAssignmentStatus status);

    Page<RecruitmentTaskAssignment> findByAssigneeIdAndStatus(Long assigneeId, TaskAssignmentStatus status, Pageable pageable);

    Page<RecruitmentTaskAssignment> findByAssigneeId(Long assigneeId, Pageable pageable);

    List<RecruitmentTaskAssignment> findByCompanyId(Long companyId);

    Page<RecruitmentTaskAssignment> findByCompanyId(Long companyId, Pageable pageable);

    List<RecruitmentTaskAssignment> findByCompanyIdAndStatus(Long companyId, TaskAssignmentStatus status);

    Page<RecruitmentTaskAssignment> findByCompanyIdAndStatus(Long companyId, TaskAssignmentStatus status, Pageable pageable);

    long countByAssigneeIdAndStatus(Long assigneeId, TaskAssignmentStatus status);

    long countByCompanyIdAndStatus(Long companyId, TaskAssignmentStatus status);

    long countByCompanyId(Long companyId);

    List<RecruitmentTaskAssignment> findByStatusAndDueAtBefore(TaskAssignmentStatus status, LocalDateTime now);

    List<RecruitmentTaskAssignment> findByCompanyIdAndStatusInAndDueAtBefore(Long companyId, List<TaskAssignmentStatus> statuses, LocalDateTime dueAt);
}
