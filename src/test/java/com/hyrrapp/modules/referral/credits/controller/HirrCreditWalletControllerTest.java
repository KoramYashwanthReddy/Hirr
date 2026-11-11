package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HirrCreditWalletControllerTest {

    @Mock
    private HirrCreditWalletService walletService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private HirrCreditWalletController controller;

    @Test
    @DisplayName("GET /me, /users/{userId}, /companies/{companyId}, and /{walletReference} return wallet summaries")
    void shouldRetrieveIndividualCompanyAndReferencedWallets() {
        HirrCreditWalletSummaryDto userWallet = HirrCreditWalletSummaryDto.builder()
                .walletId(1L)
                .walletReference("HCA-USR-77-ABC123")
                .ownerType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .availableCredits(new BigDecimal("250.00"))
                .build();

        HirrCreditWalletSummaryDto companyWallet = HirrCreditWalletSummaryDto.builder()
                .walletId(2L)
                .walletReference("HCA-CMP-100-DEF456")
                .ownerType(HirrCreditAccountType.COMPANY_CREDIT_ACCOUNT)
                .companyId(100L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .availableCredits(new BigDecimal("1000.00"))
                .build();

        when(walletService.getMyIndividualWallet(authentication)).thenReturn(userWallet);
        when(walletService.getIndividualWallet(77L, authentication)).thenReturn(userWallet);
        when(walletService.getCompanyWallet(100L, authentication)).thenReturn(companyWallet);
        when(walletService.getWalletByReference("HCA-CMP-100-DEF456", authentication)).thenReturn(companyWallet);

        assertThat(controller.getMyIndividualWallet(authentication).getBody().getData().getWalletReference())
                .isEqualTo("HCA-USR-77-ABC123");
        assertThat(controller.getIndividualWallet(77L, authentication).getBody().getData().getOwnerUserId())
                .isEqualTo(77L);
        assertThat(controller.getCompanyWallet(100L, authentication).getBody().getData().getCompanyId())
                .isEqualTo(100L);
        assertThat(controller.getWalletByReference("HCA-CMP-100-DEF456", authentication).getBody().getData().getWalletReference())
                .isEqualTo("HCA-CMP-100-DEF456");
    }

    @Test
    @DisplayName("POST /provision, POST /{ref}/status, GET /platform, and POST /backfill delegate and return expected HTTP status codes")
    void shouldProvisionTransitionListPlatformAndBackfillWallets() {
        ProvisionCreditWalletRequest provisionReq = ProvisionCreditWalletRequest.builder()
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .build();

        HirrCreditWalletSummaryDto createdDto = HirrCreditWalletSummaryDto.builder()
                .walletReference("HCA-USR-77-NEW")
                .ownerType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(77L)
                .walletStatus(HirrCreditWalletStatus.ACTIVE)
                .idempotentReplay(false)
                .build();

        when(walletService.provisionWallet(provisionReq, authentication)).thenReturn(createdDto);

        ResponseEntity<ApiResponse<HirrCreditWalletSummaryDto>> provisionRes =
                controller.provisionWallet(provisionReq, authentication);
        assertThat(provisionRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(provisionRes.getBody().getData().getWalletReference()).isEqualTo("HCA-USR-77-NEW");

        TransitionCreditWalletStatusRequest statusReq = TransitionCreditWalletStatusRequest.builder()
                .targetStatus(HirrCreditWalletStatus.SUSPENDED)
                .reason("Security hold")
                .build();
        HirrCreditWalletSummaryDto suspendedDto = HirrCreditWalletSummaryDto.builder()
                .walletReference("HCA-USR-77-NEW")
                .walletStatus(HirrCreditWalletStatus.SUSPENDED)
                .build();
        when(walletService.transitionWalletStatus("HCA-USR-77-NEW", statusReq, authentication)).thenReturn(suspendedDto);

        assertThat(controller.transitionWalletStatus("HCA-USR-77-NEW", statusReq, authentication)
                .getBody().getData().getWalletStatus()).isEqualTo(HirrCreditWalletStatus.SUSPENDED);

        HirrCreditWalletSummaryDto platformDto = HirrCreditWalletSummaryDto.builder()
                .walletReference("HCA-PLT-PROMO-01")
                .ownerType(HirrCreditAccountType.PLATFORM_PROMOTIONAL_SOURCE)
                .platformWalletCode("PLATFORM_PROMO_PRIMARY")
                .build();
        when(walletService.listPlatformWallets(authentication)).thenReturn(List.of(platformDto));
        when(walletService.getPlatformWallet("PLATFORM_PROMO_PRIMARY", authentication)).thenReturn(platformDto);

        assertThat(controller.listPlatformWallets(authentication).getBody().getData()).hasSize(1);
        assertThat(controller.getPlatformWallet("PLATFORM_PROMO_PRIMARY", authentication).getBody().getData().getPlatformWalletCode())
                .isEqualTo("PLATFORM_PROMO_PRIMARY");

        BackfillCreditWalletsRequest backfillReq = BackfillCreditWalletsRequest.builder().batchSize(50).build();
        WalletBackfillResultDto backfillResult = WalletBackfillResultDto.builder()
                .backfillReference("WBF-001")
                .individualWalletsCreatedCount(3)
                .companyWalletsCreatedCount(1)
                .build();
        when(walletService.backfillEligibleWallets(backfillReq, authentication)).thenReturn(backfillResult);

        assertThat(controller.backfillEligibleWallets(backfillReq, authentication).getBody().getData().getIndividualWalletsCreatedCount())
                .isEqualTo(3);
    }
}

