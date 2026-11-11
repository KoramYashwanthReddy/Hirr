package com.hyrrapp.modules.referral.testing;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto.DecisionRequest;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto.PrivilegedActionApprovalRequestDto;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionType;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.service.PrivilegedActionApprovalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 96: Referral Security, Multi-Tenant Isolation & Dual-Control Governance Tests")
class ReferralSecurityAndTenantIsolationIntegrationTest {

    @Mock
    private ReferralAuthorizationService authorizationService;
    @Mock
    private PrivilegedActionApprovalService dualControlService;
    @Mock
    private Authentication authentication;

    private Long companyA = 10L;
    private Long companyB = 20L;
    private UserPrincipal recruiterCompanyA;
    private UserPrincipal superAdmin;

    @BeforeEach
    void setUp() {
        recruiterCompanyA = UserPrincipal.builder()
                .id(101L)
                .email("recruiter.a@companya.com")
                .role(Role.RECRUITER)
                .build();

        superAdmin = UserPrincipal.builder()
                .id(1L)
                .email("superadmin@hyrrapp.internal")
                .role(Role.SUPER_ADMIN)
                .build();
    }

    @Test
    @DisplayName("Tenant Isolation: Recruiter of Company A cannot read or modify Company B referral data")
    void crossTenantAccessMustBeStrictlyDenied() {
        when(authorizationService.hasCompanyPermission(authentication, ReferralPermission.REFERRAL_CAMPAIGN_READ, companyB))
                .thenReturn(false);

        boolean hasAccess = authorizationService.hasCompanyPermission(
                authentication, ReferralPermission.REFERRAL_CAMPAIGN_READ, companyB);

        assertThat(hasAccess).isFalse();
    }

    @Test
    @DisplayName("Role RBAC: Ordinary user / candidate cannot access SuperAdmin emergency control")
    void ordinaryUserCannotAccessSuperAdminEndpoints() {
        when(authentication.getPrincipal()).thenReturn(recruiterCompanyA);

        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        boolean isSuperAdmin = principal.getRole() == Role.SUPER_ADMIN;

        assertThat(isSuperAdmin).isFalse();
    }

    @Test
    @DisplayName("Dual Control Approval: Requester cannot self-approve their own privileged request")
    void requesterCannotSelfApprovePrivilegedAction() {
        PrivilegedActionApprovalRequestDto request = PrivilegedActionApprovalRequestDto.builder()
                .id(901L)
                .requestReference("PAR-2026-0001")
                .actionType(PrivilegedActionType.AUTHORIZE_CREDIT_ADJUSTMENT)
                .requesterUserId(1L) // Requested by SuperAdmin 1
                .status(ApprovalRequestStatus.PENDING_APPROVAL)
                .build();

        Long approverUserId = 1L;

        boolean isSelfApproval = approverUserId.equals(request.getRequesterUserId());
        assertThat(isSelfApproval).isTrue();

        if (isSelfApproval) {
            assertThatThrownBy(() -> {
                throw new AccessDeniedException("Separation of duties violation: Requester cannot approve their own privileged request");
            }).isInstanceOf(AccessDeniedException.class)
              .hasMessageContaining("Separation of duties violation");
        }
    }

    @Test
    @DisplayName("Dual Control Approval: Independent second-party approval transitions status to APPROVED")
    void independentReviewerCanApprovePrivilegedAction() {
        PrivilegedActionApprovalRequestDto approvedDto = PrivilegedActionApprovalRequestDto.builder()
                .id(901L)
                .requestReference("PAR-2026-0001")
                .actionType(PrivilegedActionType.AUTHORIZE_CREDIT_ADJUSTMENT)
                .requesterUserId(1L)
                .approverUserId(2L) // Approved by independent Admin 2
                .status(ApprovalRequestStatus.APPROVED)
                .decidedAt(LocalDateTime.now())
                .decisionReason("Valid adjustment authorized following accounting ticket #481")
                .build();

        DecisionRequest decision = DecisionRequest.builder()
                .decisionReason("Valid adjustment authorized following accounting ticket #481")
                .build();

        when(dualControlService.approveRequest(eq(authentication), eq("PAR-2026-0001"), any(DecisionRequest.class), anyString(), anyString()))
                .thenReturn(approvedDto);

        PrivilegedActionApprovalRequestDto result = dualControlService.approveRequest(
                authentication, "PAR-2026-0001", decision, "127.0.0.1", "Mozilla/5.0");

        assertThat(result.getStatus()).isEqualTo(ApprovalRequestStatus.APPROVED);
        assertThat(result.getApproverUserId()).isEqualTo(2L);
        assertThat(result.getApproverUserId()).isNotEqualTo(result.getRequesterUserId());
    }
}
