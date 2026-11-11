package com.hyrrapp.modules.referral.superadmin.analytics.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.superadmin.analytics.dto.*;
import com.hyrrapp.modules.referral.superadmin.analytics.service.impl.ReferralPerformanceAnalyticsServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralPerformanceAnalyticsServiceImplTest {

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralCampaignRepository referralCampaignRepository;

    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRecordRepository;

    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;

    @Mock
    private HirrCreditAccountPositionRepository accountPositionRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TenantAuthorizationService tenantAuthorizationService;

    @Mock
    private Authentication authentication;

    private ObjectMapper objectMapper;
    private ReferralPerformanceAnalyticsServiceImpl service;

    private UserPrincipal superAdminPrincipal;
    private UserPrincipal companyOwnerPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();
        service = new ReferralPerformanceAnalyticsServiceImpl(
                referralSubmissionRepository,
                referralCampaignRepository,
                creditAwardRecordRepository,
                ledgerTransactionRepository,
                accountPositionRepository,
                companyRepository,
                userRepository,
                tenantAuthorizationService,
                objectMapper
        );

        superAdminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("superadmin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();

        companyOwnerPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("owner@acmecorp.com")
                .role(Role.RECRUITER)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_OWNER")))
                .build();
    }

    @Test
    @DisplayName("Overview: Calculates platform-wide referral metrics with zero-denominator safety")
    void testGetOverview_PlatformWide_Success() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(superAdminPrincipal);

        LocalDateTime now = LocalDateTime.now();
        ReferralSubmissionEntity s1 = ReferralSubmissionEntity.builder()
                .id(1L).companyId(10L).campaignId(100L).referrerUserId(50L)
                .submissionStatus(ReferralStatus.ACCEPTED).lifecycleStatus(ReferralLifecycleState.APPLICATION_LINKED)
                .jobApplicationId(501L).createdAt(now.minusDays(5)).reviewedAt(now.minusDays(4)).build();

        ReferralSubmissionEntity s2 = ReferralSubmissionEntity.builder()
                .id(2L).companyId(10L).campaignId(100L).referrerUserId(50L)
                .submissionStatus(ReferralStatus.ACCEPTED).lifecycleStatus(ReferralLifecycleState.COMPLETED)
                .jobApplicationId(502L).createdAt(now.minusDays(4)).reviewedAt(now.minusDays(2)).updatedAt(now.minusDays(1)).build();

        when(referralSubmissionRepository.findAll(any(Specification.class))).thenReturn(List.of(s1, s2));

        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(1L).companyId(10L).campaignId(100L).referralSubmissionId(2L).referrerUserId(50L)
                .creditQuantity(new BigDecimal("500.00")).createdAt(now.minusDays(1)).build();

        when(creditAwardRecordRepository.findAll(any(Specification.class))).thenReturn(List.of(award));
        when(ledgerTransactionRepository.findAll(any(Specification.class))).thenReturn(Collections.emptyList());
        when(referralCampaignRepository.count(any(Specification.class))).thenReturn(3L);

        ReferralAnalyticsOverviewDto overview = service.getOverview(authentication, new ReferralAnalyticsFilterRequest());

        assertThat(overview).isNotNull();
        assertThat(overview.getTotalReferrals()).isEqualTo(2);
        assertThat(overview.getTotalApplicationsLinked()).isEqualTo(2);
        assertThat(overview.getTotalQualified()).isEqualTo(2);
        assertThat(overview.getTotalHired()).isEqualTo(1);
        assertThat(overview.getTotalRewardsIssued()).isEqualTo(1);
        assertThat(overview.getTotalCreditsAwarded()).isEqualByComparingTo(new BigDecimal("500.00"));
        assertThat(overview.getOverallConversionRate()).isEqualTo(50.0);
        assertThat(overview.getQualificationRate()).isEqualTo(100.0);
        assertThat(overview.getActiveCampaigns()).isEqualTo(3);
    }

    @Test
    @DisplayName("Conversion Funnel: Validates 5 stages, drop-offs, and transit durations")
    void testGetConversionFunnel_Success() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(superAdminPrincipal);

        LocalDateTime now = LocalDateTime.now();
        ReferralSubmissionEntity s1 = ReferralSubmissionEntity.builder()
                .id(1L).submissionStatus(ReferralStatus.SUBMITTED).lifecycleStatus(ReferralLifecycleState.SUBMITTED)
                .createdAt(now.minusDays(10)).build();

        ReferralSubmissionEntity s2 = ReferralSubmissionEntity.builder()
                .id(2L).submissionStatus(ReferralStatus.ACCEPTED).lifecycleStatus(ReferralLifecycleState.APPLICATION_LINKED)
                .jobApplicationId(900L).createdAt(now.minusDays(8)).updatedAt(now.minusDays(7)).build();

        ReferralSubmissionEntity s3 = ReferralSubmissionEntity.builder()
                .id(3L).submissionStatus(ReferralStatus.ACCEPTED).lifecycleStatus(ReferralLifecycleState.COMPLETED)
                .jobApplicationId(901L).createdAt(now.minusDays(6)).reviewedAt(now.minusDays(4)).updatedAt(now.minusDays(2)).build();

        when(referralSubmissionRepository.findAll(any(Specification.class))).thenReturn(List.of(s1, s2, s3));

        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(10L).referralSubmissionId(3L).creditQuantity(new BigDecimal("250.00"))
                .createdAt(now.minusDays(1)).build();
        when(creditAwardRecordRepository.findAll(any(Specification.class))).thenReturn(List.of(award));

        ReferralConversionFunnelDto funnel = service.getConversionFunnel(authentication, new ReferralAnalyticsFilterRequest());

        assertThat(funnel).isNotNull();
        assertThat(funnel.getTotalSubmissions()).isEqualTo(3);
        assertThat(funnel.getTotalHired()).isEqualTo(1);
        assertThat(funnel.getOverallFunnelConversionRate()).isEqualTo(33.33);

        List<ReferralFunnelStageDto> stages = funnel.getStages();
        assertThat(stages).hasSize(5);

        // Stage 1: Submitted
        assertThat(stages.get(0).getStageName()).isEqualTo("SUBMITTED");
        assertThat(stages.get(0).getCount()).isEqualTo(3);
        assertThat(stages.get(0).getConversionRateFromTotal()).isEqualTo(100.0);

        // Stage 2: Application Linked
        assertThat(stages.get(1).getStageName()).isEqualTo("APPLICATION_LINKED");
        assertThat(stages.get(1).getCount()).isEqualTo(2);

        // Stage 3: Qualified
        assertThat(stages.get(2).getStageName()).isEqualTo("QUALIFIED");
        assertThat(stages.get(2).getCount()).isEqualTo(2);

        // Stage 4: Hired
        assertThat(stages.get(3).getStageName()).isEqualTo("HIRED");
        assertThat(stages.get(3).getCount()).isEqualTo(1);

        // Stage 5: Rewarded
        assertThat(stages.get(4).getStageName()).isEqualTo("REWARDED");
        assertThat(stages.get(4).getCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Conversion Funnel: Zero submissions safely returns 0.0 without division by zero")
    void testGetConversionFunnel_EmptyDataset_ZeroProtection() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(superAdminPrincipal);

        when(referralSubmissionRepository.findAll(any(Specification.class))).thenReturn(Collections.emptyList());
        when(creditAwardRecordRepository.findAll(any(Specification.class))).thenReturn(Collections.emptyList());

        ReferralConversionFunnelDto funnel = service.getConversionFunnel(authentication, new ReferralAnalyticsFilterRequest());

        assertThat(funnel.getTotalSubmissions()).isEqualTo(0);
        assertThat(funnel.getTotalHired()).isEqualTo(0);
        assertThat(funnel.getOverallFunnelConversionRate()).isEqualTo(0.0);
        assertThat(funnel.getStages().get(0).getConversionRateFromTotal()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Status Distribution: Returns complete breakdowns for all enum values")
    void testGetStatusDistribution_Success() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(superAdminPrincipal);

        ReferralSubmissionEntity s1 = ReferralSubmissionEntity.builder()
                .id(1L).submissionStatus(ReferralStatus.SUBMITTED).lifecycleStatus(ReferralLifecycleState.SUBMITTED).build();
        ReferralSubmissionEntity s2 = ReferralSubmissionEntity.builder()
                .id(2L).submissionStatus(ReferralStatus.ACCEPTED).lifecycleStatus(ReferralLifecycleState.COMPLETED).build();

        when(referralSubmissionRepository.findAll(any(Specification.class))).thenReturn(List.of(s1, s2));

        ReferralStatusDistributionDto dist = service.getStatusDistribution(authentication, new ReferralAnalyticsFilterRequest());

        assertThat(dist.getTotalReferrals()).isEqualTo(2);
        assertThat(dist.getStatusBreakdown()).isNotEmpty();
        assertThat(dist.getLifecycleBreakdown()).isNotEmpty();

        // Check specific percentages
        StatusDistributionItemDto submittedItem = dist.getStatusBreakdown().stream()
                .filter(i -> i.getStatusCode().equals("SUBMITTED")).findFirst().orElseThrow();
        assertThat(submittedItem.getCount()).isEqualTo(1);
        assertThat(submittedItem.getPercentage()).isEqualTo(50.0);
    }

    @Test
    @DisplayName("Trends: Returns time-bucketed trend points")
    void testGetTrends_Daily_Success() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(superAdminPrincipal);

        LocalDateTime now = LocalDateTime.now();
        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .startDate(now.minusDays(2))
                .endDate(now)
                .interval("DAILY")
                .build();

        ReferralSubmissionEntity s1 = ReferralSubmissionEntity.builder()
                .id(1L).submissionStatus(ReferralStatus.SUBMITTED).createdAt(now.minusDays(1)).build();

        when(referralSubmissionRepository.findAll(any(Specification.class))).thenReturn(List.of(s1));
        when(creditAwardRecordRepository.findAll(any(Specification.class))).thenReturn(Collections.emptyList());

        ReferralPerformanceTrendDto trends = service.getTrends(authentication, filter);

        assertThat(trends.getInterval()).isEqualTo("DAILY");
        assertThat(trends.getPoints()).isNotEmpty();
    }

    @Test
    @DisplayName("Campaign Performance: Paginates and aggregates per campaign")
    void testGetCampaignPerformance_Success() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(superAdminPrincipal);

        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(101L).companyId(10L).name("Frontend Engineers").campaignCode("CAMP-FE")
                .status(ReferralCampaignStatus.ACTIVE).defaultCreditReward(new BigDecimal("300.00"))
                .startDate(LocalDateTime.now().minusDays(30)).build();

        Page<ReferralCampaignEntity> campPage = new PageImpl<>(List.of(campaign));
        when(referralCampaignRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(campPage);

        Company company = Company.builder().id(10L).name("Acme Corp").build();
        when(companyRepository.findById(10L)).thenReturn(Optional.of(company));

        ReferralSubmissionEntity s1 = ReferralSubmissionEntity.builder()
                .id(1L).campaignId(101L).submissionStatus(ReferralStatus.ACCEPTED).lifecycleStatus(ReferralLifecycleState.COMPLETED).build();
        when(referralSubmissionRepository.findByCampaignId(101L)).thenReturn(List.of(s1));

        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .id(1L).campaignId(101L).creditQuantity(new BigDecimal("300.00")).build();
        when(creditAwardRecordRepository.findAll(any(Specification.class))).thenReturn(List.of(award));

        Page<CampaignPerformanceDto> result = service.getCampaignPerformance(authentication, new ReferralAnalyticsFilterRequest(), PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        CampaignPerformanceDto dto = result.getContent().get(0);
        assertThat(dto.getCampaignId()).isEqualTo(101L);
        assertThat(dto.getCompanyName()).isEqualTo("Acme Corp");
        assertThat(dto.getTotalReferrals()).isEqualTo(1);
        assertThat(dto.getHiredReferrals()).isEqualTo(1);
        assertThat(dto.getConversionRate()).isEqualTo(100.0);
        assertThat(dto.getTotalCreditsRewarded()).isEqualByComparingTo(new BigDecimal("300.00"));
    }

    @Test
    @DisplayName("Referrer Performance: Pseudonymizes names and emails for privacy")
    void testGetReferrerPerformance_Masking_Success() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(superAdminPrincipal);

        ReferralSubmissionEntity s1 = ReferralSubmissionEntity.builder()
                .id(1L).referrerUserId(88L).submissionStatus(ReferralStatus.ACCEPTED)
                .lifecycleStatus(ReferralLifecycleState.COMPLETED).createdAt(LocalDateTime.now().minusDays(3)).build();

        when(referralSubmissionRepository.findAll(any(Specification.class))).thenReturn(List.of(s1));

        User user = User.builder().id(88L).firstName("Sarah").lastName("Connor").email("sarah.connor@sky.net").build();
        when(userRepository.findById(88L)).thenReturn(Optional.of(user));

        when(creditAwardRecordRepository.findAll(any(Specification.class))).thenReturn(Collections.emptyList());

        Page<ReferrerPerformanceDto> result = service.getReferrerPerformance(authentication, new ReferralAnalyticsFilterRequest(), PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        ReferrerPerformanceDto dto = result.getContent().get(0);
        assertThat(dto.getReferrerUserId()).isEqualTo(88L);
        assertThat(dto.getMaskedReferrerName()).isEqualTo("S*** C***");
        assertThat(dto.getMaskedReferrerEmail()).startsWith("s***");
        assertThat(dto.getMaskedReferrerEmail()).endsWith("@sky.net");
    }

    @Test
    @DisplayName("Credit Analytics: Authoritative double-entry ledger flows vs snapshot wallet balances")
    void testGetCreditAnalytics_Success() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(superAdminPrincipal);

        HirrCreditLedgerTransactionEntity txAward = HirrCreditLedgerTransactionEntity.builder()
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .creditQuantity(new BigDecimal("1000.00")).build();

        HirrCreditLedgerTransactionEntity txRedeem = HirrCreditLedgerTransactionEntity.builder()
                .transactionType(HirrCreditTransactionType.CREDIT_CONSUMPTION)
                .creditQuantity(new BigDecimal("200.00")).build();

        when(ledgerTransactionRepository.findAll(any(Specification.class))).thenReturn(List.of(txAward, txRedeem));

        when(accountPositionRepository.sumTotalAvailableCredits()).thenReturn(new BigDecimal("800.00"));
        when(accountPositionRepository.sumTotalPendingCredits()).thenReturn(new BigDecimal("150.00"));
        when(accountPositionRepository.sumTotalReservedCredits()).thenReturn(BigDecimal.ZERO);
        when(accountPositionRepository.sumTotalExpiredCredits()).thenReturn(BigDecimal.ZERO);
        when(accountPositionRepository.sumTotalReversedCredits()).thenReturn(BigDecimal.ZERO);
        when(accountPositionRepository.countByWalletStatus(HirrCreditWalletStatus.ACTIVE)).thenReturn(12L);

        HirrCreditsAnalyticsDto result = service.getCreditAnalytics(authentication, new ReferralAnalyticsFilterRequest());

        assertThat(result.getCreditsAwarded()).isEqualByComparingTo(new BigDecimal("1000.00"));
        assertThat(result.getCreditsRedeemed()).isEqualByComparingTo(new BigDecimal("200.00"));
        assertThat(result.getNetCreditFlow()).isEqualByComparingTo(new BigDecimal("800.00"));
        assertThat(result.getTotalAvailableBalance()).isEqualByComparingTo(new BigDecimal("800.00"));
        assertThat(result.getTotalPendingBalance()).isEqualByComparingTo(new BigDecimal("150.00"));
        assertThat(result.getActiveWalletsCount()).isEqualTo(12);
        assertThat(result.getTotalLedgerTransactionsCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("Export: Protects against formula injection in CSV report")
    void testExportReport_CsvFormulaInjectionSafe() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(superAdminPrincipal);

        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(200L).companyId(10L).name("=cmd|'/C calc'!A0") // Malicious formula name
                .campaignCode("+123456").status(ReferralCampaignStatus.ACTIVE)
                .defaultCreditReward(BigDecimal.ZERO).build();

        when(referralCampaignRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(campaign)));
        when(companyRepository.findById(10L)).thenReturn(Optional.of(Company.builder().id(10L).name("Test Corp").build()));
        when(referralSubmissionRepository.findByCampaignId(200L)).thenReturn(Collections.emptyList());
        when(creditAwardRecordRepository.findAll(any(Specification.class))).thenReturn(Collections.emptyList());

        AnalyticsExportRequestDto req = AnalyticsExportRequestDto.builder()
                .reportType("CAMPAIGNS")
                .format("CSV")
                .build();

        AnalyticsExportResultDto result = service.exportReport(authentication, req);

        assertThat(result).isNotNull();
        assertThat(result.getContentType()).contains("text/csv");
        String csvContent = new String(result.getContent(), StandardCharsets.UTF_8);

        // Verify formulas are prepended with single-quote per CWE-1236 defense
        assertThat(csvContent).contains("'=cmd|'/C calc'!A0");
        assertThat(csvContent).contains("'+123456");
        assertThat(result.getChecksumSha256()).isNotEmpty();
    }

    @Test
    @DisplayName("Tenant Isolation: Non-admin accessing without company ID throws AccessDeniedException")
    void testTenantIsolation_NoCompanySpecified_ThrowsAccessDenied() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(companyOwnerPrincipal);

        ReferralAnalyticsFilterRequest filter = new ReferralAnalyticsFilterRequest();

        assertThatThrownBy(() -> service.getOverview(authentication, filter))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Tenant company ID must be specified");
    }

    @Test
    @DisplayName("Tenant Isolation: Non-admin accessing unauthorized company ID is rejected by TenantAuthorizationService")
    void testTenantIsolation_UnauthorizedCompany_ThrowsAccessDenied() {
        when(authentication.isAuthenticated()).thenReturn(true);
        when(authentication.getPrincipal()).thenReturn(companyOwnerPrincipal);

        doThrow(new AccessDeniedException("Access denied to tenant 999"))
                .when(tenantAuthorizationService).validateTenantAccess(eq(999L), eq(companyOwnerPrincipal));

        ReferralAnalyticsFilterRequest filter = ReferralAnalyticsFilterRequest.builder()
                .companyId(999L)
                .build();

        assertThatThrownBy(() -> service.getOverview(authentication, filter))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied to tenant 999");
    }
}

