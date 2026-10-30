package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.enums.TaskAssignmentStatus;
import org.springframework.data.domain.Pageable;

public interface RecruitmentTaskService {

    RecruitmentTaskAssignmentDto assignTask(Long companyId, AssignTaskRequest request, String username);

    RecruitmentTaskAssignmentDto reassignTask(Long companyId, Long taskId, ReassignTaskRequest request, String username);

    RecruitmentTaskAssignmentDto cancelTask(Long companyId, Long taskId, CancelTaskRequest request, String username);

    RecruitmentTaskAssignmentDto updateTaskStatus(Long companyId, Long taskId, TaskAssignmentStatus status, String notes, String username);

    int scanAndMarkOverdueTasks(Long companyId, String username);

    PageResponse<RecruitmentTaskAssignmentDto> getMyTasks(String username, TaskAssignmentStatus status, Pageable pageable);

    PageResponse<RecruitmentTaskAssignmentDto> getCompanyTasks(Long companyId, TaskAssignmentStatus status, Pageable pageable);

    RecruitmentWorkflowSummaryDto getWorkflowSummary(Long companyId);

    RecruitmentSlaMetricsDto getSlaMetrics(Long companyId);
}
