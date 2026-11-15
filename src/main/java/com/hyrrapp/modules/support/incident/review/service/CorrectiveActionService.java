package com.hyrrapp.modules.support.incident.review.service;

import com.hyrrapp.modules.support.incident.review.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface CorrectiveActionService {

    CorrectivePreventiveActionResponse createAction(Long reviewId, CreateCorrectiveActionRequest request, String actorUserId);

    CorrectivePreventiveActionResponse updateAction(Long actionId, UpdateCorrectiveActionRequest request, String actorUserId);

    CorrectivePreventiveActionResponse getActionById(Long actionId);

    List<CorrectivePreventiveActionResponse> listActionsForReview(Long reviewId);

    Page<CorrectivePreventiveActionResponse> listActions(String status, String priority, String ownerUserId, Long reviewId, Pageable pageable);

    CorrectivePreventiveActionResponse submitForVerification(Long actionId, SubmitActionForVerificationRequest request, String actorUserId);

    CorrectivePreventiveActionResponse verifyAction(Long actionId, VerifyCorrectiveActionRequest request, String actorUserId);

    void deleteAction(Long actionId, String actorUserId);
}

