package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.CandidateCreditRewardDto;
import com.hyrrapp.modules.referral.credits.enums.CreditRewardLifecycleState;
import com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateCreditsWalletControllerTest {

    @Mock
    private HirrCreditWalletService walletService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private HirrCreditWalletController controller;

    @Test
    @DisplayName("GET /me/rewards returns paginated candidate rewards with user-friendly mappings")
    void shouldReturnPaginatedCandidateRewards() {
        CandidateCreditRewardDto reward = CandidateCreditRewardDto.builder()
                .creditAwardReference("RCA-TEST-001")
                .referralSubmissionId(55L)
                .campaignId(10L)
                .campaignName("Senior Backend Engineers")
                .companyId(100L)
                .companyName("Acme Corp")
                .jobId(200L)
                .jobTitle("Lead Java Developer")
                .qualifyingMilestone(RewardMilestone.CANDIDATE_HIRED)
                .milestoneLabel("Candidate Hired")
                .creditQuantity(new BigDecimal("500.00"))
                .availableCreditQuantity(BigDecimal.ZERO)
                .lifecycleState(CreditRewardLifecycleState.PENDING)
                .displayStatusLabel("Awaiting Maturation")
                .statusExplanation("In 30-day retention period maturing on Dec 15, 2026")
                .retentionDays(30)
                .retentionStartsAt(LocalDateTime.now().minusDays(10))
                .retentionEndsAt(LocalDateTime.now().plusDays(20))
                .createdAt(LocalDateTime.now().minusDays(10))
                .availableForRedemption(false)
                .hasReferralProgress(true)
                .build();

        Page<CandidateCreditRewardDto> page = new PageImpl<>(List.of(reward), PageRequest.of(0, 10), 1);
        when(walletService.getMyCreditRewards(eq("PENDING"), any(Pageable.class), eq(authentication)))
                .thenReturn(page);

        ResponseEntity<ApiResponse<Page<CandidateCreditRewardDto>>> response = controller.getMyCreditRewards(
                "PENDING", PageRequest.of(0, 10), authentication
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().getTotalElements()).isEqualTo(1);
        assertThat(response.getBody().getData().getContent().get(0).getCreditAwardReference()).isEqualTo("RCA-TEST-001");
        assertThat(response.getBody().getData().getContent().get(0).getDisplayStatusLabel()).isEqualTo("Awaiting Maturation");
        verify(walletService).getMyCreditRewards(eq("PENDING"), any(Pageable.class), eq(authentication));
    }
}

