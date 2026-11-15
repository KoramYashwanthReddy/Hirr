package com.hyrrapp.modules.support.verification.service;

import com.hyrrapp.modules.support.verification.dto.*;

import java.util.List;
import java.util.Optional;

public interface CustomerVerificationService {

    CustomerVerificationSummaryDto getSummary();

    List<VerificationPolicyDto> getPolicies();

    Optional<VerificationPolicyDto> getPolicyByOperationId(String operationId);

    List<VerificationChallengeDto> getChallenges(String status, String operationId, Long subjectUserId);

    Optional<VerificationChallengeDto> getChallengeById(String challengeId);

    InitiateVerificationResponse initiateChallenge(InitiateVerificationRequest request, Long requesterUserId, String requesterEmail, String clientIp);

    SubmitVerificationResponse verifyChallenge(SubmitVerificationRequest request, Long actorUserId, String actorEmail, String clientIp);

    SensitiveOperationExecutionResult executeSensitiveOperation(SensitiveOperationExecutionRequest request, Long actorUserId, String actorEmail, String clientIp);

    Optional<VerificationChallengeDto> revokeChallenge(String challengeId, Long actorUserId, String actorEmail, String reason, String clientIp);

    List<VerificationAuditLogDto> getAuditLogs(String challengeId, Long subjectUserId, String operationId);

    // Testing hook: only accessible for automated test assertions
    String getRawCodeForTesting(String challengeId);
}

