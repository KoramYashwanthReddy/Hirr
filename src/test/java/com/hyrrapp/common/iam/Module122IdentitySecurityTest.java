package com.hyrrapp.common.iam;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.iam.dto.*;
import com.hyrrapp.common.iam.entity.*;
import com.hyrrapp.common.iam.repository.*;
import com.hyrrapp.common.iam.service.impl.AdvancedIdentitySecurityServiceImpl;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.RefreshTokenService;
import com.hyrrapp.modules.auth.service.TokenBlacklistService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module122IdentitySecurityTest {

    @Mock
    private PrivilegedOperationPolicyRepository policyRepository;

    @Mock
    private StepUpAuthorizationRepository stepUpAuthorizationRepository;

    @Mock
    private PrivilegedAccessRequestRepository privilegedAccessRequestRepository;

    @Mock
    private IamSecurityAuditLedgerRepository auditLedgerRepository;

    @Mock
    private UserSecurityProfileRepository userSecurityProfileRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenBlacklistService tokenBlacklistService;

    @Mock
    private RefreshTokenService refreshTokenService;

    private AdvancedIdentitySecurityServiceImpl iamSecurityService;
    private SupportSecurityEvaluator securityEvaluator;

    private UserPrincipal superAdmin;
    private UserPrincipal platformAdmin;
    private UserPrincipal regularUser;
    private UserPrincipal supportAuditor;

    private User targetUserEntity;
    private User superAdminEntity;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        iamSecurityService = new AdvancedIdentitySecurityServiceImpl(
                policyRepository,
                stepUpAuthorizationRepository,
                privilegedAccessRequestRepository,
                auditLedgerRepository,
                userSecurityProfileRepository,
                userRepository,
                passwordEncoder,
                tokenBlacklistService,
                refreshTokenService,
                objectMapper
        );
        securityEvaluator = new SupportSecurityEvaluator(null);

        superAdmin = UserPrincipal.builder()
                .id(1L)
                .email("superadmin@hyrrapp.com")
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"), new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        platformAdmin = UserPrincipal.builder()
                .id(2L)
                .email("admin@hyrrapp.com")
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        regularUser = UserPrincipal.builder()
                .id(100L)
                .email("user100@example.com")
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        supportAuditor = UserPrincipal.builder()
                .id(500L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        targetUserEntity = User.builder()
                .id(100L)
                .email("user100@example.com")
                .password("$2a$10$hashedPassword")
                .role(Role.USER)
                .active(true)
                .build();

        superAdminEntity = User.builder()
                .id(1L)
                .email("superadmin@hyrrapp.com")
                .password("$2a$10$hashedAdminPassword")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(targetUserEntity));
        when(userRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(targetUserEntity));
        when(userRepository.findById(1L)).thenReturn(Optional.of(superAdminEntity));
        when(userRepository.findById(2L)).thenReturn(Optional.of(User.builder()
                .id(2L).email("security@hyrrapp.com").role(Role.SECURITY_ADMIN).active(true).build()));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);
    }

    @Test
    @DisplayName("Scenario 1: Authorized Privileged Operation — Actor with valid permissions and step-up token succeeds")
    void testScenario01_AuthorizedPrivilegedOperation() {
        StepUpAuthorizationEntity stepUp = StepUpAuthorizationEntity.builder()
                .authToken("STEPUP-VALID-001")
                .userId(1L)
                .userEmail("superadmin@hyrrapp.com")
                .operationScope("OP_ASSIGN_ADMIN_ROLE")
                .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES))
                .consumed(false)
                .build();

        when(stepUpAuthorizationRepository.findByAuthToken("STEPUP-VALID-001"))
                .thenReturn(Optional.of(stepUp));

        assertDoesNotThrow(() ->
                iamSecurityService.assertPrivilegedOperation("OP_ASSIGN_ADMIN_ROLE", superAdmin, 100L, "STEPUP-VALID-001")
        );

        assertTrue(stepUp.getConsumed());
        verify(stepUpAuthorizationRepository).save(stepUp);
    }

    @Test
    @DisplayName("Scenario 2: Unauthorized Privileged Operation Blocked — Missing actor authentication throws UnauthorizedException")
    void testScenario02_UnauthorizedPrivilegedOperation_Blocked() {
        assertThrows(UnauthorizedException.class, () ->
                iamSecurityService.assertPrivilegedOperation("OP_ASSIGN_ADMIN_ROLE", null, 100L, "TOKEN")
        );
    }

    @Test
    @DisplayName("Scenario 3: Self-Privilege Escalation Blocked — User attempting self-modification receives AccessDeniedException")
    void testScenario03_SelfPrivilegeEscalation_Blocked() {
        // Actor attempting to modify their own account (targetUserId == actor.getId())
        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                iamSecurityService.assertPrivilegedOperation("OP_ASSIGN_ADMIN_ROLE", platformAdmin, 2L, "ANY-TOKEN")
        );

        assertTrue(ex.getMessage().contains("Self-modification"));
        verify(auditLedgerRepository, atLeastOnce()).save(any(IamSecurityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 4: Self-Promotion to Super Admin Blocked — Non-SuperAdmin assigning SUPER_ADMIN is rejected")
    void testScenario04_PromotionToSuperAdmin_BlockedForNonSuperAdmin() {
        PrivilegedAccessRequestEntity approval = approvedRoleChange(2L, 1L, "SUPER_ADMIN");
        when(privilegedAccessRequestRepository.findByIdForUpdate("REQ-ROLE-001"))
                .thenReturn(Optional.of(approval));
        StepUpAuthorizationEntity stepUp = StepUpAuthorizationEntity.builder()
                .authToken("STEPUP-ADMIN-001")
                .userId(2L)
                .userEmail("admin@hyrrapp.com")
                .operationScope("OP_ASSIGN_ADMIN_ROLE")
                .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES))
                .consumed(false)
                .build();

        when(stepUpAuthorizationRepository.findByAuthToken("STEPUP-ADMIN-001"))
                .thenReturn(Optional.of(stepUp));

        PrivilegedRoleAssignmentRequest req = PrivilegedRoleAssignmentRequest.builder()
                .targetUserId(100L)
                .targetUserEmail("user100@example.com")
                .newRole("SUPER_ADMIN")
                .approvedRequestId("REQ-ROLE-001")
                .stepUpAuthToken("STEPUP-ADMIN-001")
                .reason("Elevate to highest authority")
                .build();

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                iamSecurityService.assignPrivilegedRole(req, platformAdmin)
        );

        assertTrue(ex.getMessage().contains("cannot promote users to SUPER_ADMIN"));
        verify(auditLedgerRepository, atLeastOnce()).save(any(IamSecurityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 5: Protection of Last Active Super Admin — Demoting last Super Admin throws BadRequestException")
    void testScenario05_LastActiveSuperAdmin_Protected() {
        when(userRepository.countByRoleAndActive(Role.SUPER_ADMIN, true)).thenReturn(1L);

        // Another SuperAdmin (ID 99) tries to demote the sole active SuperAdmin (ID 1)
        UserPrincipal anotherAdmin = UserPrincipal.builder()
                .id(99L)
                .email("other@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        StepUpAuthorizationEntity stepUp = StepUpAuthorizationEntity.builder()
                .authToken("STEPUP-DEMOTE-001")
                .userId(99L)
                .userEmail("other@hyrrapp.com")
                .operationScope("OP_DEMOTE_ADMIN_ROLE")
                .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES))
                .consumed(false)
                .build();

        when(stepUpAuthorizationRepository.findByAuthToken("STEPUP-DEMOTE-001"))
                .thenReturn(Optional.of(stepUp));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                iamSecurityService.assertPrivilegedOperation("OP_DEMOTE_ADMIN_ROLE", anotherAdmin, 1L, "STEPUP-DEMOTE-001")
        );

        assertTrue(ex.getMessage().contains("Cannot demote or disable the last active platform SUPER_ADMIN"));
        verify(auditLedgerRepository, atLeastOnce()).save(any(IamSecurityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 6: Dual-Control Self-Approval Blocked — Requester cannot approve their own privileged request")
    void testScenario06_DualControl_SelfApprovalBlocked() {
        PrivilegedAccessRequestEntity req = PrivilegedAccessRequestEntity.builder()
                .requestId("REQ-PAM-001")
                .requesterId(2L)
                .requesterEmail("admin@hyrrapp.com")
                .targetUserId(100L)
                .targetUserEmail("user100@example.com")
                .requestedRole("ADMIN")
                .status("PENDING")
                .expiresAt(Instant.now().plus(24, ChronoUnit.HOURS))
                .build();

        when(privilegedAccessRequestRepository.findById("REQ-PAM-001")).thenReturn(Optional.of(req));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                iamSecurityService.approvePrivilegedAccess("REQ-PAM-001", platformAdmin)
        );

        assertTrue(ex.getMessage().contains("Approver cannot be the same as requester"));
        verify(auditLedgerRepository, atLeastOnce()).save(any(IamSecurityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 7: Step-Up Reauthentication Required — Sensitive operation without token throws AccessDeniedException")
    void testScenario07_StepUpRequired_MissingToken() {
        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                iamSecurityService.assertPrivilegedOperation("OP_ASSIGN_ADMIN_ROLE", superAdmin, 100L, null)
        );

        assertTrue(ex.getMessage().contains("Step-up reauthentication is required"));
    }

    @Test
    @DisplayName("Scenario 8: Valid Step-Up Token Permits Operation — Token successfully consumed")
    void testScenario08_ValidStepUpToken_Consumed() {
        PrivilegedAccessRequestEntity approval = approvedRoleChange(1L, 2L, "ADMIN");
        when(privilegedAccessRequestRepository.findByIdForUpdate("REQ-ROLE-001"))
                .thenReturn(Optional.of(approval));
        StepUpAuthorizationEntity stepUp = StepUpAuthorizationEntity.builder()
                .authToken("STEPUP-TOKEN-888")
                .userId(1L)
                .userEmail("superadmin@hyrrapp.com")
                .operationScope("OP_ASSIGN_ADMIN_ROLE")
                .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES))
                .consumed(false)
                .build();

        when(stepUpAuthorizationRepository.findByAuthToken("STEPUP-TOKEN-888"))
                .thenReturn(Optional.of(stepUp));

        PrivilegedRoleAssignmentRequest req = PrivilegedRoleAssignmentRequest.builder()
                .targetUserId(100L)
                .targetUserEmail("user100@example.com")
                .newRole("ADMIN")
                .approvedRequestId("REQ-ROLE-001")
                .stepUpAuthToken("STEPUP-TOKEN-888")
                .reason("Promoted to support administrator")
                .build();

        assertDoesNotThrow(() ->
                iamSecurityService.assignPrivilegedRole(req, superAdmin)
        );

        assertEquals(Role.ADMIN, targetUserEntity.getRole());
        assertTrue(stepUp.getConsumed());
        assertEquals("CONSUMED", approval.getStatus());
        verify(userRepository).save(targetUserEntity);
    }

    private PrivilegedAccessRequestEntity approvedRoleChange(Long requesterId, Long approverId, String role) {
        return PrivilegedAccessRequestEntity.builder()
                .requestId("REQ-ROLE-001")
                .requesterId(requesterId)
                .approverId(approverId)
                .targetUserId(100L)
                .targetUserEmail("user100@example.com")
                .requestedRole(role)
                .status("APPROVED")
                .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES))
                .build();
    }

    @Test
    @DisplayName("Role assignment rejects an approval for a different target before consuming step-up")
    void roleAssignmentRejectsMismatchedApproval() {
        PrivilegedAccessRequestEntity approval = approvedRoleChange(1L, 2L, "ADMIN");
        approval.setTargetUserId(999L);
        when(privilegedAccessRequestRepository.findByIdForUpdate("REQ-ROLE-001"))
                .thenReturn(Optional.of(approval));
        PrivilegedRoleAssignmentRequest request = PrivilegedRoleAssignmentRequest.builder()
                .targetUserId(100L).targetUserEmail("user100@example.com")
                .newRole("ADMIN").approvedRequestId("REQ-ROLE-001")
                .stepUpAuthToken("STEPUP-TOKEN-888").reason("Approved role change").build();

        assertThrows(AccessDeniedException.class, () -> iamSecurityService.assignPrivilegedRole(request, superAdmin));
        verifyNoInteractions(stepUpAuthorizationRepository);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Role assignment rejects a consumed approval")
    void roleAssignmentRejectsApprovalReplay() {
        PrivilegedAccessRequestEntity approval = approvedRoleChange(1L, 2L, "ADMIN");
        approval.setStatus("CONSUMED");
        when(privilegedAccessRequestRepository.findByIdForUpdate("REQ-ROLE-001"))
                .thenReturn(Optional.of(approval));
        PrivilegedRoleAssignmentRequest request = PrivilegedRoleAssignmentRequest.builder()
                .targetUserId(100L).targetUserEmail("user100@example.com")
                .newRole("ADMIN").approvedRequestId("REQ-ROLE-001")
                .stepUpAuthToken("STEPUP-TOKEN-888").reason("Approved role change").build();

        assertThrows(AccessDeniedException.class, () -> iamSecurityService.assignPrivilegedRole(request, superAdmin));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Scenario 9: Expired Step-Up Token Rejected — Expired token throws AccessDeniedException")
    void testScenario09_ExpiredStepUpToken_Rejected() {
        StepUpAuthorizationEntity expiredStepUp = StepUpAuthorizationEntity.builder()
                .authToken("STEPUP-EXPIRED")
                .userId(1L)
                .userEmail("superadmin@hyrrapp.com")
                .operationScope("OP_ASSIGN_ADMIN_ROLE")
                .expiresAt(Instant.now().minus(5, ChronoUnit.MINUTES)) // EXPIRED
                .consumed(false)
                .build();

        when(stepUpAuthorizationRepository.findByAuthToken("STEPUP-EXPIRED"))
                .thenReturn(Optional.of(expiredStepUp));

        assertFalse(expiredStepUp.isValid());

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                iamSecurityService.assertPrivilegedOperation("OP_ASSIGN_ADMIN_ROLE", superAdmin, 100L, "STEPUP-EXPIRED")
        );

        assertTrue(ex.getMessage().contains("invalid, expired, or already consumed"));
    }

    @Test
    @DisplayName("Scenario 10: Consumed Step-Up Token Rejected — Replaying single-use token throws AccessDeniedException")
    void testScenario10_ConsumedStepUpToken_Rejected() {
        StepUpAuthorizationEntity consumedToken = StepUpAuthorizationEntity.builder()
                .authToken("STEPUP-ALREADY-CONSUMED")
                .userId(1L)
                .userEmail("superadmin@hyrrapp.com")
                .operationScope("OP_ASSIGN_ADMIN_ROLE")
                .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES))
                .consumed(true) // ALREADY CONSUMED
                .build();

        when(stepUpAuthorizationRepository.findByAuthToken("STEPUP-ALREADY-CONSUMED"))
                .thenReturn(Optional.of(consumedToken));

        assertFalse(consumedToken.isValid());

        assertThrows(AccessDeniedException.class, () ->
                iamSecurityService.assertPrivilegedOperation("OP_ASSIGN_ADMIN_ROLE", superAdmin, 100L, "STEPUP-ALREADY-CONSUMED")
        );
    }

    @Test
    @DisplayName("Scenario 11: Real-Time Account Lifecycle Enforcement — Suspended account immediately blocked")
    void testScenario11_AccountSuspended_ImmediateBlock() {
        targetUserEntity.setStatus("SUSPENDED");

        UnauthorizedException ex = assertThrows(UnauthorizedException.class, () ->
                iamSecurityService.assertAccountActive(100L)
        );

        assertTrue(ex.getMessage().contains("inactive, suspended, or locked"));
        verify(auditLedgerRepository, atLeastOnce()).save(any(IamSecurityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 12: Session Revocation on Credential Change — Revokes user sessions and records audit")
    void testScenario12_SessionRevocationOnCredentialChange() {
        when(userSecurityProfileRepository.findByUserId(100L))
                .thenReturn(Optional.empty());

        iamSecurityService.revokeAllUserSessionsOnCredentialChange(100L, "PASSWORD_RESET");

        verify(tokenBlacklistService).revokeAllOtherSessions(eq("user100@example.com"), any());
        verify(userRepository).incrementCredentialVersion(100L);
        verify(refreshTokenService).revokeAllUserTokens(100L, "PASSWORD_RESET");
        verify(userSecurityProfileRepository).save(any(UserSecurityProfileEntity.class));
        verify(auditLedgerRepository, atLeastOnce()).save(any(IamSecurityAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 13: Step-Up Reauthentication Challenge Verification — Generates valid token on password verification")
    void testScenario13_StepUpReauthChallengeVerification() {
        StepUpReauthVerifyRequest req = StepUpReauthVerifyRequest.builder()
                .operationScope("OP_MODIFY_SECURITY_CONFIG")
                .credential("password123")
                .build();

        StepUpAuthTokenDto token = iamSecurityService.verifyStepUpReauth(req, superAdmin, "127.0.0.1");

        assertNotNull(token);
        assertNotNull(token.getAuthToken());
        assertTrue(token.getAuthToken().startsWith("STEPUP-VERIFIED-"));
        assertEquals("OP_MODIFY_SECURITY_CONFIG", token.getOperationScope());
        assertEquals(300, token.getValiditySeconds());
    }

    @Test
    @DisplayName("Step-up verification rejects a six-digit value without verifier evidence")
    void stepUpRejectsFormerDevelopmentBypass() {
        when(passwordEncoder.matches("000000", superAdminEntity.getPassword())).thenReturn(false);
        StepUpReauthVerifyRequest request = StepUpReauthVerifyRequest.builder()
                .operationScope("OP_MODIFY_SECURITY_CONFIG")
                .credential("000000")
                .build();

        assertThrows(AccessDeniedException.class,
                () -> iamSecurityService.verifyStepUpReauth(request, superAdmin, "127.0.0.1"));
        verify(stepUpAuthorizationRepository, never()).save(any(StepUpAuthorizationEntity.class));
    }

    @Test
    @DisplayName("Step-up authorization cannot be replayed for a different protected operation")
    void stepUpTokenIsBoundToItsOperationScope() {
        StepUpAuthorizationEntity token = StepUpAuthorizationEntity.builder()
                .authToken("STEPUP-BOUND-001")
                .userId(1L)
                .userEmail("superadmin@hyrrapp.com")
                .operationScope("OP_ASSIGN_ADMIN_ROLE")
                .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES))
                .consumed(false)
                .build();
        when(stepUpAuthorizationRepository.findByAuthToken("STEPUP-BOUND-001")).thenReturn(Optional.of(token));

        assertThrows(AccessDeniedException.class,
                () -> iamSecurityService.assertPrivilegedOperation("OP_MODIFY_SECURITY_CONFIG", superAdmin, 100L, "STEPUP-BOUND-001"));
        assertFalse(token.getConsumed());
    }

    @Test
    @DisplayName("Scenario 14: Auditor Zero-Mutation Guard — Auditor can read dashboard but cannot manage or approve access")
    void testScenario14_AuditorZeroMutationGuard() {
        // Read is allowed
        assertTrue(securityEvaluator.canViewIamSecurityDashboard(supportAuditor));

        // Manage privileged access is blocked
        assertFalse(securityEvaluator.canManagePrivilegedAccess(supportAuditor));

        // Approve privileged access is blocked
        assertFalse(securityEvaluator.canApprovePrivilegedAccess(supportAuditor));
    }

    @Test
    @DisplayName("Scenario 15: Immutable Cryptographic IAM Audit Ledger — Records calculate SHA-256 digest")
    void testScenario15_CryptographicIamAuditLedger_Sha256Digest() {
        // Trigger a blocked self-modification to generate audit record
        assertThrows(AccessDeniedException.class, () ->
                iamSecurityService.assertPrivilegedOperation("OP_ASSIGN_ADMIN_ROLE", platformAdmin, 2L, "TOKEN")
        );

        ArgumentCaptor<IamSecurityAuditLedgerEntity> captor = ArgumentCaptor.forClass(IamSecurityAuditLedgerEntity.class);
        verify(auditLedgerRepository, atLeastOnce()).save(captor.capture());

        IamSecurityAuditLedgerEntity saved = captor.getValue();
        assertNotNull(saved);
        assertNotNull(saved.getEventDigestSha256());
        assertEquals(64, saved.getEventDigestSha256().length());
        assertEquals("BLOCKED", saved.getOutcome());
    }

    @Test
    @DisplayName("Scenario 16: Dual-Control Privileged Access Workflow — Different Super Admin approves pending request")
    void testScenario16_DualControlWorkflow_ApprovalSucceeds() {
        PrivilegedAccessRequestEntity req = PrivilegedAccessRequestEntity.builder()
                .requestId("REQ-PAM-002")
                .requesterId(2L)
                .requesterEmail("admin@hyrrapp.com")
                .targetUserId(100L)
                .targetUserEmail("user100@example.com")
                .requestedRole("ADMIN")
                .status("PENDING")
                .expiresAt(Instant.now().plus(24, ChronoUnit.HOURS))
                .build();

        when(privilegedAccessRequestRepository.findById("REQ-PAM-002")).thenReturn(Optional.of(req));
        when(privilegedAccessRequestRepository.save(any(PrivilegedAccessRequestEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        PrivilegedAccessRequestDto approved = iamSecurityService.approvePrivilegedAccess("REQ-PAM-002", superAdmin);

        assertEquals("APPROVED", approved.getStatus());
        assertEquals(1L, approved.getApproverId());
        assertEquals("superadmin@hyrrapp.com", approved.getApproverEmail());
        assertEquals("APPROVED", approved.getApprovalDecision());
    }

    @Test
    void initiatingStepUpDoesNotAuthorizeAnOperation() {
        var challenge = iamSecurityService.initiateStepUpReauth("OP_ASSIGN_ADMIN_ROLE", superAdmin);
        assertFalse(challenge.getAuthToken().startsWith("STEPUP-VERIFIED-"));
        verify(stepUpAuthorizationRepository, never()).save(any(StepUpAuthorizationEntity.class));
    }

    @Test
    void verifiedKeyIsBoundToTenantAndSession() {
        var servlet = org.mockito.Mockito.mock(jakarta.servlet.http.HttpServletRequest.class);
        var factors = org.mockito.Mockito.mock(com.hyrrapp.mfa.JdbcFactors.class);
        var binding = new com.hyrrapp.common.iam.service.StepUpBinding(factors, servlet);
        when(servlet.getHeader("Authorization")).thenReturn("Bearer fixture");
        when(servlet.getHeader("X-Company-ID")).thenReturn("1");
        assertThrows(AccessDeniedException.class, () -> binding.storageKey("STEPUP-challenge"));
        String token = "STEPUP-VERIFIED-fixture";
        String key = binding.storageKey(token);
        assertNotEquals(token, key);
        when(servlet.getHeader("X-Company-ID")).thenReturn("2");
        assertNotEquals(key, binding.storageKey(token));
        when(servlet.getHeader("X-Company-ID")).thenReturn("1");
        when(servlet.getHeader("Authorization")).thenReturn("Bearer other");
        assertNotEquals(key, binding.storageKey(token));
    }
}
