package com.hyrrapp.modules.recruitment.calibration.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.recruitment.calibration.dto.*;
import com.hyrrapp.modules.recruitment.dto.HiringDecisionDto;
import com.hyrrapp.modules.recruitment.dto.HiringDecisionRequest;

import java.util.List;

public interface HiringCalibrationService {

    // 1. Workspace Lifecycle
    CalibrationWorkspaceDto getOrCreateWorkspace(Long companyId, Long applicationId, User caller);

    CalibrationWorkspaceDto getWorkspaceById(Long companyId, Long workspaceId, User caller);

    // 2. Reviewer Progress & Scorecard Comparison Matrix
    List<ReviewerProgressDto> getReviewerProgress(Long companyId, Long workspaceId, User caller);

    EvaluationComparisonMatrixDto getEvaluationComparisonMatrix(Long companyId, Long workspaceId, User caller);

    // 3. Discussion Topics & Comments
    List<DiscussionTopicDto> getDiscussionTopics(Long companyId, Long workspaceId, User caller);

    DiscussionTopicDto createDiscussionTopic(Long companyId, Long workspaceId, CreateTopicRequest request, User caller);

    DiscussionTopicDto resolveDiscussionTopic(Long companyId, Long topicId, ResolveTopicRequest request, User caller);

    DiscussionCommentDto addComment(Long companyId, Long topicId, AddCommentRequest request, User caller);

    // 4. Action Items
    List<ActionItemDto> getActionItems(Long companyId, Long workspaceId, User caller);

    ActionItemDto createActionItem(Long companyId, Long workspaceId, CreateActionItemRequest request, User caller);

    ActionItemDto resolveActionItem(Long companyId, Long actionItemId, ResolveActionItemRequest request, User caller);

    // 5. Consensus Lifecycle & Immutable History
    CalibrationWorkspaceDto recordConsensus(Long companyId, Long workspaceId, RecordConsensusRequest request, User caller);

    List<ConsensusHistoryDto> getConsensusHistory(Long companyId, Long workspaceId, User caller);

    // 6. Decision Readiness & Module 24 Integration
    DecisionReadinessDto validateDecisionReadiness(Long companyId, Long workspaceId, User caller);

    HiringDecisionDto initiateOfficialDecision(Long companyId, Long workspaceId, HiringDecisionRequest request, User caller);
}
