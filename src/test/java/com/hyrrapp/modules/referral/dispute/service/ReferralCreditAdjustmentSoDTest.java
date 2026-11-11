package com.hyrrapp.modules.referral.dispute.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.dispute.dto.AuthorizeAdjustmentRequest;
import com.hyrrapp.modules.referral.dispute.dto.CreditAdjustmentDto;
import com.hyrrapp.modules.referral.dispute.entity.ReferralCreditAdjustmentEntity;
import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentStatus;
import com.hyrrapp.modules.referral.dispute.repository.ReferralCreditAdjustmentRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeAuditRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeRepository;
import com.hyrrapp.modules.referral.dispute.service.impl.ReferralCreditAdjustmentServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 90: Referral Credit Adjustment Separation of Duties (SoD) Tests")
class ReferralCreditAdjustmentSoDTest {

    @Mock
    private ReferralCreditAdjustmentRepository creditAdjustmentRepository;
    @Mock
    private ReferralDisputeRepository disputeRepository;
    @Mock
    private ReferralDisputeAuditRepository disputeAuditRepository;
    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;
    @Mock
    private HirrCreditLedgerService creditLedgerService;

    private ReferralCreditAdjustmentServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ReferralCreditAdjustmentServiceImpl(
                creditAdjustmentRepository,
                disputeRepository,
                disputeAuditRepository,
                accountPositionRepository,
                creditLedgerService
        );
    }

    @Test
    @DisplayName("authorizeAdjustment throws ReferralDomainException when requester attempts to authorize their own adjustment (SoD Violation)")
    void authorizeAdjustment_sameUserAsRequester_throwsDomainException() {
        Long requesterUserId = 100L;
        ReferralCreditAdjustmentEntity adj = ReferralCreditAdjustmentEntity.builder()
                .id(1L)
                .adjustmentReference("ADJ-2026-0001")
                .disputeId(10L)
                .disputeReference("DISP-10")
                .status(CreditAdjustmentStatus.REQUESTED)
                .requestedByUserId(requesterUserId)
                .creditDelta(BigDecimal.valueOf(500))
                .build();

        when(creditAdjustmentRepository.findByAdjustmentReference("ADJ-2026-0001")).thenReturn(Optional.of(adj));

        UserPrincipal principal = UserPrincipal.builder()
                .id(requesterUserId) // SAME USER
                .email("requester@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .authorities(java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        AuthorizeAdjustmentRequest req = AuthorizeAdjustmentRequest.builder()
                .authorizationNotes("Self-approving my own adjustment")
                .build();

        assertThatThrownBy(() -> service.authorizeAdjustment("ADJ-2026-0001", req, auth))
                .isInstanceOf(ReferralDomainException.class)
                .hasMessageContaining("Separation of duties violation: Adjuster cannot authorize their own credit adjustment request.");
    }

    @Test
    @DisplayName("authorizeAdjustment succeeds when authorizing actor is different from the requesting user")
    void authorizeAdjustment_distinctActor_succeeds() {
        Long requesterUserId = 100L;
        Long approverUserId = 200L;

        ReferralCreditAdjustmentEntity adj = ReferralCreditAdjustmentEntity.builder()
                .id(1L)
                .adjustmentReference("ADJ-2026-0002")
                .disputeId(10L)
                .disputeReference("DISP-10")
                .status(CreditAdjustmentStatus.REQUESTED)
                .requestedByUserId(requesterUserId)
                .creditDelta(BigDecimal.valueOf(500))
                .build();

        when(creditAdjustmentRepository.findByAdjustmentReference("ADJ-2026-0002")).thenReturn(Optional.of(adj));
        when(creditAdjustmentRepository.save(any(ReferralCreditAdjustmentEntity.class))).thenAnswer(i -> i.getArgument(0));

        UserPrincipal principal = UserPrincipal.builder()
                .id(approverUserId) // DISTINCT USER
                .email("approver@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .authorities(java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        AuthorizeAdjustmentRequest req = AuthorizeAdjustmentRequest.builder()
                .authorizationNotes("Authorized by second administrator")
                .build();

        CreditAdjustmentDto result = service.authorizeAdjustment("ADJ-2026-0002", req, auth);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(CreditAdjustmentStatus.AUTHORIZED);
        assertThat(result.getAuthorizedByUserId()).isEqualTo(approverUserId);
    }
}

