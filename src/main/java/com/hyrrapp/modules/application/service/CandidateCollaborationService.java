package com.hyrrapp.modules.application.service;

import com.hyrrapp.modules.application.dto.*;

import java.util.List;

public interface CandidateCollaborationService {

    JobApplicationResponse assignHiringManager(Long applicationId, HiringManagerAssignmentRequest request, String userEmail);

    JobApplicationResponse unassignHiringManager(Long applicationId, String notes, String userEmail);

    ApplicationCommentDto addComment(Long applicationId, CreateApplicationCommentRequest request, String userEmail);

    List<ApplicationCommentDto> getComments(Long applicationId, String userEmail);

    void deleteComment(Long applicationId, Long commentId, String userEmail);

    ApplicationFollowupTaskDto createTask(Long applicationId, CreateFollowupTaskRequest request, String userEmail);

    List<ApplicationFollowupTaskDto> getTasks(Long applicationId, String userEmail);

    ApplicationFollowupTaskDto updateTask(Long applicationId, Long taskId, UpdateFollowupTaskRequest request, String userEmail);

    ApplicationFollowupTaskDto completeTask(Long applicationId, Long taskId, String userEmail);

    ApplicationFollowupTaskDto cancelTask(Long applicationId, Long taskId, String userEmail);

    JobApplicationResponse updateTags(Long applicationId, CandidateTagsUpdateRequest request, String userEmail);

    JobApplicationResponse updateNextAction(Long applicationId, NextActionUpdateRequest request, String userEmail);

    List<ApplicationTimelineEventDto> getTimeline(Long applicationId, String userEmail);

    AtsBulkOperationResponse executeBulkAssignment(CollaborativeBulkAssignmentRequest request, String userEmail);

    AtsBulkOperationResponse executeBulkTags(CollaborativeBulkTagsRequest request, String userEmail);

    AtsBulkOperationResponse executeBulkTasks(CollaborativeBulkTaskRequest request, String userEmail);
}

