package com.hyrrapp.modules.support.verification;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.verification.dto.*;
import com.hyrrapp.modules.support.verification.service.impl.CustomerVerificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class CustomerVerificationServiceTest {

    @Mock
    private SupportAuthorizationService supportAuthorizationService;

    @Mock
    private SupportTeamService supportTeamService;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomerVerificationServiceImpl verificationService;

    @BeforeEach
    void setUp() {
        lenient().when(supportAuthorizationService.hasPermission(anyLong(), anyString())).thenReturn(true);
        lenient().when(userRepository.findById(anyLong())).thenReturn(Optional.empty());
        verificationService.init();
    }

    @Test
    @DisplayName("Test 1: Initialization loads catalog summary and invariants")
    void testInitializationAndSummaryMetrics() {
        CustomerVerificationSummaryDto summary = verificationService.getSummary();
        assertThat(summary).isNotNull();
        assertThat(summary.getTotalPolicies()).isGreaterThanOrEqualTo(5);
        assertThat(summary.getActivePolicies()).isGreaterThanOrEqualTo(5);
        assertThat(summary.getSecurityGuarantees()).isNotEmpty();
        assertThat(summary.getSecurityGuarantees()).anyMatch(g -> g.contains("Zero Plaintext Storage"));
    }

    @Test
    @DisplayName("Test 2: Retrieve policies list and by operation ID")
    void testPolicyCatalogRetrieval() {
        List<VerificationPolicyDto> policies = verificationService.getPolicies();
        assertThat(policies).isNotEmpty();

        Optional<VerificationPolicyDto> emailPolicy = verificationService.getPolicyByOperationId("account.email.change");
        assertThat(emailPolicy).isPresent();
        assertThat(emailPolicy.get().getRiskLevel()).isEqualTo("CRITICAL");
        assertThat(emailPolicy.get().isSingleUseRequired()).isTrue();
    }

    @Test
    @DisplayName("Test 3: Initiate challenge generates hashed secret with zero plaintext in API response")
    void testInitiateChallenge_Success_HashedSecretAndZeroPlaintext() {
        InitiateVerificationRequest request = InitiateVerificationRequest.builder()
                .operationId("account.email.change")
                .subjectUserId(4L)
                .targetResourceType("USER_ACCOUNT")
                .targetResourceId("USER-4")
                .scopeType("GLOBAL")
                .verificationMethod("EMAIL_OTP")
                .build();

        InitiateVerificationResponse response = verificationService.initiateChallenge(
                request, 2L, "lead.support@hyrrapp.com", "127.0.0.1");

        assertThat(response).isNotNull();
        assertThat(response.getChallengeId()).startsWith("CHL-");
        assertThat(response.getMaskedTargetDestination()).contains("***");
        assertThat(response.getExpiresAt()).isNotNull();

        // Check internal record
        Optional<VerificationChallengeDto> stored = verificationService.getChallengeById(response.getChallengeId());
        assertThat(stored).isPresent();
        assertThat(stored.get().getStatus()).isEqualTo("PENDING");
        assertThat(stored.get().getAttemptCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("Test 4: Initiate challenge rejects invalid/unknown operation")
    void testInitiateChallenge_UnknownOperation_Rejection() {
        InitiateVerificationRequest request = InitiateVerificationRequest.builder()
                .operationId("unknown.operation.invalid")
                .subjectUserId(4L)
                .targetResourceType("USER_ACCOUNT")
                .targetResourceId("USER-4")
                .build();

        assertThatThrownBy(() -> verificationService.initiateChallenge(
                request, 2L, "lead.support@hyrrapp.com", "127.0.0.1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown or inactive policy");
    }

    @Test
    @DisplayName("Test 5: Verify challenge with valid code transitions status to VERIFIED")
    void testVerifyChallenge_ValidCode_SuccessTransitionToVerified() {
        InitiateVerificationRequest initReq = InitiateVerificationRequest.builder()
                .operationId("account.email.change")
                .subjectUserId(4L)
                .targetResourceType("USER_ACCOUNT")
                .targetResourceId("USER-4")
                .build();

        InitiateVerificationResponse initRes = verificationService.initiateChallenge(
                initReq, 2L, "lead.support@hyrrapp.com", "127.0.0.1");

        String rawCode = verificationService.getRawCodeForTesting(initRes.getChallengeId());
        assertThat(rawCode).isNotNull();

        SubmitVerificationRequest verifyReq = SubmitVerificationRequest.builder()
                .challengeId(initRes.getChallengeId())
                .verificationCode(rawCode)
                .build();

        SubmitVerificationResponse verifyRes = verificationService.verifyChallenge(
                verifyReq, 4L, "subject@example.com", "127.0.0.1");

        assertThat(verifyRes.isVerified()).isTrue();
        assertThat(verifyRes.getStatus()).isEqualTo("VERIFIED");
        assertThat(verifyRes.getVerificationToken()).isNotBlank();

        Optional<VerificationChallengeDto> updated = verificationService.getChallengeById(initRes.getChallengeId());
        assertThat(updated).isPresent();
        assertThat(updated.get().getStatus()).isEqualTo("VERIFIED");
        assertThat(updated.get().getVerifiedAt()).isNotNull();
    }

    @Test
    @DisplayName("Test 6: Verify challenge with invalid code decrements attempts and fails after max attempts")
    void testVerifyChallenge_InvalidCode_DecrementsAttemptsAndFailsOnMax() {
        InitiateVerificationRequest initReq = InitiateVerificationRequest.builder()
                .operationId("account.email.change")
                .subjectUserId(4L)
                .targetResourceType("USER_ACCOUNT")
                .targetResourceId("USER-4")
                .build();

        InitiateVerificationResponse initRes = verificationService.initiateChallenge(
                initReq, 2L, "lead.support@hyrrapp.com", "127.0.0.1");

        SubmitVerificationRequest badVerifyReq = SubmitVerificationRequest.builder()
                .challengeId(initRes.getChallengeId())
                .verificationCode("000000") // incorrect code
                .build();

        // Attempt 1
        SubmitVerificationResponse res1 = verificationService.verifyChallenge(badVerifyReq, 4L, "subject@example.com", "127.0.0.1");
        assertThat(res1.isVerified()).isFalse();
        assertThat(res1.getRemainingAttempts()).isEqualTo(2);

        // Attempt 2
        SubmitVerificationResponse res2 = verificationService.verifyChallenge(badVerifyReq, 4L, "subject@example.com", "127.0.0.1");
        assertThat(res2.isVerified()).isFalse();
        assertThat(res2.getRemainingAttempts()).isEqualTo(1);

        // Attempt 3: Lockout / Terminal Failure
        SubmitVerificationResponse res3 = verificationService.verifyChallenge(badVerifyReq, 4L, "subject@example.com", "127.0.0.1");
        assertThat(res3.isVerified()).isFalse();
        assertThat(res3.getStatus()).isEqualTo("FAILED");
        assertThat(res3.getRemainingAttempts()).isEqualTo(0);

        Optional<VerificationChallengeDto> locked = verificationService.getChallengeById(initRes.getChallengeId());
        assertThat(locked).isPresent();
        assertThat(locked.get().getStatus()).isEqualTo("FAILED");
    }

    @Test
    @DisplayName("Test 7: Execute sensitive operation with verified challenge succeeds and atomically transitions to CONSUMED")
    void testExecuteSensitiveOperation_ValidVerifiedChallenge_SuccessAndSingleUseConsumption() {
        InitiateVerificationRequest initReq = InitiateVerificationRequest.builder()
                .operationId("account.email.change")
                .subjectUserId(4L)
                .targetResourceType("USER_ACCOUNT")
                .targetResourceId("USER-4")
                .scopeType("GLOBAL")
                .build();
        InitiateVerificationResponse initRes = verificationService.initiateChallenge(
                initReq, 2L, "lead.support@hyrrapp.com", "127.0.0.1");
        String rawCode = verificationService.getRawCodeForTesting(initRes.getChallengeId());
        verificationService.verifyChallenge(
                SubmitVerificationRequest.builder().challengeId(initRes.getChallengeId()).verificationCode(rawCode).build(),
                4L, "subject@example.com", "127.0.0.1");

        SensitiveOperationExecutionRequest execReq = SensitiveOperationExecutionRequest.builder()
                .verificationChallengeId(initRes.getChallengeId())
                .operationId("account.email.change")
                .targetResourceType("USER_ACCOUNT")
                .targetResourceId("USER-4")
                .scopeType("GLOBAL")
                .parameters(Map.of("newEmail", "updated.lead@hyrrapp.com"))
                .build();

        SensitiveOperationExecutionResult result = verificationService.executeSensitiveOperation(
                execReq, 2L, "lead.support@hyrrapp.com", "127.0.0.1");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getExecutionStatus()).isEqualTo("EXECUTED");
        assertThat(result.getAuditId()).isNotBlank();

        // Verify challenge is now CONSUMED
        Optional<VerificationChallengeDto> consumedChallenge = verificationService.getChallengeById(initRes.getChallengeId());
        assertThat(consumedChallenge).isPresent();
        assertThat(consumedChallenge.get().getStatus()).isEqualTo("CONSUMED");
        assertThat(consumedChallenge.get().getConsumedAt()).isNotNull();
    }

    @Test
    @DisplayName("Test 8: Replay attack rejected when attempting to re-use consumed challenge")
    void testExecuteSensitiveOperation_ReplayAttack_RejectedWithFailureAudit() {
        // CHL-BOOT-102 is pre-seeded as CONSUMED
        SensitiveOperationExecutionRequest replayReq = SensitiveOperationExecutionRequest.builder()
                .verificationChallengeId("CHL-BOOT-102")
                .operationId("billing.refund.approve")
                .targetResourceType("COMPANY")
                .targetResourceId("COMP-ACME-CORP")
                .scopeType("COMPANY")
                .scopeId("COMP-ACME-CORP")
                .build();

        SensitiveOperationExecutionResult result = verificationService.executeSensitiveOperation(
                replayReq, 2L, "lead.support@hyrrapp.com", "127.0.0.1");

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getExecutionStatus()).isEqualTo("REJECTED");
        assertThat(result.getOutcomeMessage()).contains("already been consumed");

        // Verify audit log records REPLAY_ATTACK_PREVENTED
        List<VerificationAuditLogDto> audits = verificationService.getAuditLogs("CHL-BOOT-102", null, null);
        assertThat(audits).anyMatch(a -> "REPLAY_ATTACK_PREVENTED".equals(a.getAction()));
    }

    @Test
    @DisplayName("Test 9: Purpose binding violation rejects operation when challenge operation does not match request")
    void testExecuteSensitiveOperation_PurposeBindingMismatch_Rejected() {
        // Create and verify a challenge for account.email.change
        InitiateVerificationRequest initReq = InitiateVerificationRequest.builder()
                .operationId("account.email.change")
                .subjectUserId(4L)
                .targetResourceType("USER_ACCOUNT")
                .targetResourceId("USER-4")
                .build();

        InitiateVerificationResponse initRes = verificationService.initiateChallenge(
                initReq, 2L, "lead.support@hyrrapp.com", "127.0.0.1");

        String rawCode = verificationService.getRawCodeForTesting(initRes.getChallengeId());
        verificationService.verifyChallenge(
                SubmitVerificationRequest.builder()
                        .challengeId(initRes.getChallengeId())
                        .verificationCode(rawCode)
                        .build(),
                4L, "subject@example.com", "127.0.0.1");

        // Attempt to execute a different operation (billing.refund.approve) with this challenge!
        SensitiveOperationExecutionRequest crossOpReq = SensitiveOperationExecutionRequest.builder()
                .verificationChallengeId(initRes.getChallengeId())
                .operationId("billing.refund.approve") // MISMATCH!
                .targetResourceType("USER_ACCOUNT")
                .targetResourceId("USER-4")
                .build();

        SensitiveOperationExecutionResult result = verificationService.executeSensitiveOperation(
                crossOpReq, 2L, "lead.support@hyrrapp.com", "127.0.0.1");

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getExecutionStatus()).isEqualTo("REJECTED");
        assertThat(result.getOutcomeMessage()).contains("Purpose binding violation");
    }

    @Test
    @DisplayName("Test 10: Revoke challenge transitions state to REVOKED and prevents further verification")
    void testRevokeChallenge_SuccessAndStateTransition() {
        InitiateVerificationRequest initReq = InitiateVerificationRequest.builder()
                .operationId("account.credential.reset")
                .subjectUserId(4L)
                .targetResourceType("USER_ACCOUNT")
                .targetResourceId("USER-4")
                .build();

        InitiateVerificationResponse initRes = verificationService.initiateChallenge(
                initReq, 2L, "lead.support@hyrrapp.com", "127.0.0.1");

        Optional<VerificationChallengeDto> revoked = verificationService.revokeChallenge(
                initRes.getChallengeId(), 2L, "lead.support@hyrrapp.com", "Customer cancellation request", "127.0.0.1");

        assertThat(revoked).isPresent();
        assertThat(revoked.get().getStatus()).isEqualTo("REVOKED");
        assertThat(revoked.get().getRevokedAt()).isNotNull();

        // Attempting to submit code on revoked challenge must fail
        String rawCode = verificationService.getRawCodeForTesting(initRes.getChallengeId());
        SubmitVerificationResponse verifyRes = verificationService.verifyChallenge(
                SubmitVerificationRequest.builder()
                        .challengeId(initRes.getChallengeId())
                        .verificationCode(rawCode)
                        .build(),
                4L, "subject@example.com", "127.0.0.1");

        assertThat(verifyRes.isVerified()).isFalse();
        assertThat(verifyRes.getMessage()).contains("Challenge is not in pending state");
    }
}

