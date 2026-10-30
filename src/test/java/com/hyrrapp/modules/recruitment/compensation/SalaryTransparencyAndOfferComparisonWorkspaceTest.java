package com.hyrrapp.modules.recruitment.compensation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.recruitment.compensation.dto.*;
import com.hyrrapp.modules.recruitment.compensation.entity.CandidateSavedComparison;
import com.hyrrapp.modules.recruitment.compensation.enums.CompensationComponentCategory;
import com.hyrrapp.modules.recruitment.compensation.enums.CompensationPayPeriod;
import com.hyrrapp.modules.recruitment.compensation.enums.CompensationSourceType;
import com.hyrrapp.modules.recruitment.compensation.enums.DataCompletenessLevel;
import com.hyrrapp.modules.recruitment.compensation.repository.CandidateSavedComparisonRepository;
import com.hyrrapp.modules.recruitment.compensation.service.SalaryComparisonService;
import com.hyrrapp.modules.recruitment.compensation.service.impl.SalaryComparisonServiceImpl;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 47: Salary Transparency & Offer Comparison Workspace Verification Suite")
class SalaryTransparencyAndOfferComparisonWorkspaceTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private JobOfferRepository jobOfferRepository;

    @Mock
    private CandidateSavedComparisonRepository savedComparisonRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    private ObjectMapper objectMapper;
    private SalaryComparisonService salaryComparisonService;

    private final String CANDIDATE_EMAIL = "alex.candidate@example.com";
    private final Long CANDIDATE_ID = 501L;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        salaryComparisonService = new SalaryComparisonServiceImpl(
                jobPostingRepository,
                jobOfferRepository,
                savedComparisonRepository,
                userRepository,
                objectMapper,
                Optional.of(auditLogService)
        );

        User candidate = User.builder()
                .id(CANDIDATE_ID)
                .email(CANDIDATE_EMAIL)
                .build();
        when(userRepository.findByEmail(CANDIDATE_EMAIL)).thenReturn(Optional.of(candidate));
    }

    @Test
    @DisplayName("1. Advertised Salary: Correctly decomposes published salary band into annualized and monthly cash")
    void testAdvertisedSalaryTransparencyCompleteRange() {
        Long jobId = 101L;
        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("Staff Java Platform Engineer")
                .company("Acme Enterprise")
                .companyId(200L)
                .currency("INR")
                .payPeriod("ANNUAL")
                .salaryMin(new BigDecimal("2400000.00"))
                .salaryMax(new BigDecimal("3600000.00"))
                .isSalaryDisclosed(true)
                .isSalaryNegotiable(true)
                .benefits("Comprehensive Health Insurance, Gym Allowance, 401k/EPF match")
                .status("ACTIVE")
                .build();
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));

        AdvertisedSalaryDetailDto detail = salaryComparisonService.getAdvertisedSalary(jobId);

        assertThat(detail).isNotNull();
        assertThat(detail.getJobId()).isEqualTo(jobId);
        assertThat(detail.getCompleteness()).isEqualTo(DataCompletenessLevel.COMPLETE);
        assertThat(detail.getIsSalaryDisclosed()).isTrue();
        assertThat(detail.getSalaryMin()).isEqualByComparingTo("2400000.00");
        assertThat(detail.getSalaryMax()).isEqualByComparingTo("3600000.00");

        // Verify Normalization
        NormalizedCompensationDto norm = detail.getNormalized();
        assertThat(norm).isNotNull();
        assertThat(norm.isNormalized()).isTrue();
        assertThat(norm.getAnnualBaseMin()).isEqualByComparingTo("2400000.00");
        assertThat(norm.getAnnualBaseMax()).isEqualByComparingTo("3600000.00");
        assertThat(norm.getMonthlyEquivalentMin()).isEqualByComparingTo("200000.00");
        assertThat(norm.getMonthlyEquivalentMax()).isEqualByComparingTo("300000.00");
        assertThat(norm.getGuaranteedAnnualCashMin()).isEqualByComparingTo("2400000.00");

        // Verify Fixed Component
        assertThat(detail.getComponents()).anyMatch(c ->
                c.getCategory() == CompensationComponentCategory.FIXED &&
                c.getAmount().compareTo(new BigDecimal("2400000.00")) == 0 &&
                c.isGuaranteed());
    }

    @Test
    @DisplayName("2. Advertised Salary: Undisclosed compensation does not fabricate or hallucinate numbers")
    void testAdvertisedSalaryUndisclosed() {
        Long jobId = 102L;
        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("VP of Engineering")
                .company("Global Corp")
                .currency("USD")
                .isSalaryDisclosed(false)
                .status("ACTIVE")
                .build();
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));

        AdvertisedSalaryDetailDto detail = salaryComparisonService.getAdvertisedSalary(jobId);

        assertThat(detail).isNotNull();
        assertThat(detail.getCompleteness()).isEqualTo(DataCompletenessLevel.UNDISCLOSED);
        assertThat(detail.getSalaryMin()).isNull();
        assertThat(detail.getSalaryMax()).isNull();
        assertThat(detail.getNormalized()).isNull();
        assertThat(detail.getComponents()).anyMatch(c ->
                c.getCategory() == CompensationComponentCategory.FIXED &&
                c.getAmount() == null &&
                c.getFormattedAmount().contains("Undisclosed"));
    }

    @Test
    @DisplayName("3. Offer Compensation: Correctly categorizes base, variable, sign-on bonus, equity, and benefits")
    void testPersonalOfferCompensationBreakdown() {
        Long offerId = 201L;
        JobOffer offer = JobOffer.builder()
                .id(offerId)
                .applicationId(888L)
                .jobId(101L)
                .companyId(200L)
                .candidateId(CANDIDATE_ID)
                .status(OfferStatus.EXTENDED)
                .currency("USD")
                .payPeriod("ANNUAL")
                .baseSalary(new BigDecimal("160000.00"))
                .variableCompensation(new BigDecimal("30000.00"))
                .signOnBonus(new BigDecimal("20000.00"))
                .equityGrantDetails("10,000 RSUs over 4 years with 1-year cliff")
                .benefitsSummary("Full medical, dental, 401(k) 5% match")
                .specialConditions("Contingent on successful background verification")
                .expirationDate(LocalDateTime.now().plusDays(7))
                .build();
        when(jobOfferRepository.findById(offerId)).thenReturn(Optional.of(offer));

        OfferCompensationDetailDto detail = salaryComparisonService.getCandidateOfferCompensation(offerId, CANDIDATE_EMAIL);

        assertThat(detail).isNotNull();
        assertThat(detail.getOfferId()).isEqualTo(offerId);
        assertThat(detail.getStatus()).isEqualTo(OfferStatus.EXTENDED);
        assertThat(detail.getBaseSalary()).isEqualByComparingTo("160000.00");
        assertThat(detail.getVariableCompensation()).isEqualByComparingTo("30000.00");
        assertThat(detail.getSignOnBonus()).isEqualByComparingTo("20000.00");

        // Verify Year 1 Estimated Cash: guaranteed base (160k) + sign-on bonus (20k) = 180k min, + variable (30k) = 210k max
        NormalizedCompensationDto norm = detail.getNormalized();
        assertThat(norm).isNotNull();
        assertThat(norm.getGuaranteedAnnualCashMin()).isEqualByComparingTo("160000.00");
        assertThat(norm.getFirstYearEstimatedCashMin()).isEqualByComparingTo("180000.00");
        assertThat(norm.getFirstYearEstimatedCashMax()).isEqualByComparingTo("210000.00");
        assertThat(norm.getAssumptions()).anyMatch(a -> a.contains("one-time joining/signing bonus"));
        assertThat(norm.getAssumptions()).anyMatch(a -> a.contains("variable bonus target"));

        // Verify Equity & Benefits presence
        assertThat(detail.getComponents()).anyMatch(c -> c.getCategory() == CompensationComponentCategory.EQUITY);
        assertThat(detail.getComponents()).anyMatch(c -> c.getCategory() == CompensationComponentCategory.BENEFITS_ALLOWANCES);
    }

    @Test
    @DisplayName("4. Offer Security: Access denied when candidate attempts to retrieve another candidate's offer")
    void testCandidateOfferSecurityAccessControl() {
        Long offerId = 202L;
        JobOffer offer = JobOffer.builder()
                .id(offerId)
                .candidateId(999L) // Belongs to candidate 999, not 501
                .status(OfferStatus.EXTENDED)
                .build();
        when(jobOfferRepository.findById(offerId)).thenReturn(Optional.of(offer));

        assertThatThrownBy(() -> salaryComparisonService.getCandidateOfferCompensation(offerId, CANDIDATE_EMAIL))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("does not belong to authenticated candidate");
    }

    @Test
    @DisplayName("5. Side-by-Side Comparison: Decouples job advertisement from personal offer with truthful labels")
    void testSideBySideComparisonDecoupledSources() {
        Long jobId = 101L;
        Long offerId = 201L;

        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("Senior Backend Engineer")
                .company("Acme Corp")
                .currency("USD")
                .payPeriod("ANNUAL")
                .salaryMin(new BigDecimal("140000.00"))
                .salaryMax(new BigDecimal("170000.00"))
                .isSalaryDisclosed(true)
                .status("ACTIVE")
                .build();
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));

        JobOffer offer = JobOffer.builder()
                .id(offerId)
                .jobId(jobId)
                .candidateId(CANDIDATE_ID)
                .status(OfferStatus.EXTENDED)
                .currency("USD")
                .payPeriod("ANNUAL")
                .baseSalary(new BigDecimal("155000.00"))
                .signOnBonus(new BigDecimal("10000.00"))
                .build();
        when(jobOfferRepository.findById(offerId)).thenReturn(Optional.of(offer));

        List<ComparisonItemReference> items = List.of(
                new ComparisonItemReference(CompensationSourceType.JOB_ADVERTISEMENT, jobId),
                new ComparisonItemReference(CompensationSourceType.PERSONAL_OFFER, offerId)
        );

        CompensationComparisonMatrixDto matrix = salaryComparisonService.compareCompensation(items, "Tech Leads Q4", "Evaluating remote vs hybrid", CANDIDATE_EMAIL);

        assertThat(matrix).isNotNull();
        assertThat(matrix.getItems()).hasSize(2);
        assertThat(matrix.isCurrenciesMatch()).isTrue();
        assertThat(matrix.getCrossCurrencyWarning()).isNull();

        CompensationComparisonItemDto itemJob = matrix.getItems().get(0);
        assertThat(itemJob.getSourceType()).isEqualTo(CompensationSourceType.JOB_ADVERTISEMENT);
        assertThat(itemJob.getSourceLabel()).isEqualTo("Employer Advertised Range");

        CompensationComparisonItemDto itemOffer = matrix.getItems().get(1);
        assertThat(itemOffer.getSourceType()).isEqualTo(CompensationSourceType.PERSONAL_OFFER);
        assertThat(itemOffer.getSourceLabel()).isEqualTo("Personal Employment Offer");
    }

    @Test
    @DisplayName("6. Currency Warning: Disallows direct numerical equality claims when comparing different currencies")
    void testCrossCurrencyWarningEnforcement() {
        Long jobInrId = 101L;
        Long offerUsdId = 201L;

        JobPosting job = JobPosting.builder()
                .id(jobInrId)
                .title("Lead Developer")
                .company("Bangalore Tech")
                .currency("INR")
                .salaryMin(new BigDecimal("3000000.00"))
                .salaryMax(new BigDecimal("4000000.00"))
                .isSalaryDisclosed(true)
                .build();
        when(jobPostingRepository.findById(jobInrId)).thenReturn(Optional.of(job));

        JobOffer offer = JobOffer.builder()
                .id(offerUsdId)
                .candidateId(CANDIDATE_ID)
                .status(OfferStatus.EXTENDED)
                .currency("USD")
                .baseSalary(new BigDecimal("120000.00"))
                .build();
        when(jobOfferRepository.findById(offerUsdId)).thenReturn(Optional.of(offer));

        List<ComparisonItemReference> items = List.of(
                new ComparisonItemReference(CompensationSourceType.JOB_ADVERTISEMENT, jobInrId),
                new ComparisonItemReference(CompensationSourceType.PERSONAL_OFFER, offerUsdId)
        );

        CompensationComparisonMatrixDto matrix = salaryComparisonService.compareCompensation(items, "Cross Currency Test", null, CANDIDATE_EMAIL);

        assertThat(matrix.isCurrenciesMatch()).isFalse();
        assertThat(matrix.getCrossCurrencyWarning()).isNotNull();
        assertThat(matrix.getCrossCurrencyWarning()).contains("Notice: Selected compensation records use different currencies");
    }

    @Test
    @DisplayName("7. Pay-Period Normalization: Converts hourly wages using standard 2,080 annual working hours basis")
    void testPayPeriodHourlyNormalization() {
        Long jobId = 103L;
        JobPosting job = JobPosting.builder()
                .id(jobId)
                .title("Contract Cloud Consultant")
                .company("Apex Cloud")
                .currency("USD")
                .payPeriod("HOURLY")
                .salaryMin(new BigDecimal("75.00"))
                .salaryMax(new BigDecimal("100.00"))
                .isSalaryDisclosed(true)
                .build();
        when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(job));

        AdvertisedSalaryDetailDto detail = salaryComparisonService.getAdvertisedSalary(jobId);

        NormalizedCompensationDto norm = detail.getNormalized();
        assertThat(norm).isNotNull();
        assertThat(norm.getPayPeriod()).isEqualTo(CompensationPayPeriod.HOURLY);
        // $75 * 2,080 = $156,000; $100 * 2,080 = $208,000
        assertThat(norm.getAnnualBaseMin()).isEqualByComparingTo("156000.00");
        assertThat(norm.getAnnualBaseMax()).isEqualByComparingTo("208000.00");
        assertThat(norm.getNormalizationBasis()).contains("2,080 hours/year");
    }

    @Test
    @DisplayName("8. Saved Comparisons: Candidate can save, list, retrieve, update, and delete private workspaces")
    void testSavedComparisonLifecycleAndOwnership() {
        Long comparisonId = 1L;
        SavedComparisonRequest saveReq = SavedComparisonRequest.builder()
                .title("My Autumn Offers")
                .notes("Comparing Tier 1 offers")
                .items(List.of(new ComparisonItemReference(CompensationSourceType.JOB_ADVERTISEMENT, 101L)))
                .build();

        JobPosting job = JobPosting.builder()
                .id(101L)
                .title("Senior Architect")
                .currency("USD")
                .salaryMin(new BigDecimal("180000.00"))
                .isSalaryDisclosed(true)
                .build();
        when(jobPostingRepository.findById(101L)).thenReturn(Optional.of(job));

        when(savedComparisonRepository.save(any(CandidateSavedComparison.class)))
                .thenAnswer(inv -> {
                    CandidateSavedComparison sc = inv.getArgument(0);
                    sc.setId(comparisonId);
                    return sc;
                });

        // 1. Create saved comparison
        SavedComparisonResponseDto created = salaryComparisonService.saveComparison(saveReq, CANDIDATE_EMAIL);
        assertThat(created).isNotNull();
        assertThat(created.getId()).isEqualTo(comparisonId);
        assertThat(created.getTitle()).isEqualTo("My Autumn Offers");

        // 2. Retrieve saved comparison
        CandidateSavedComparison persisted = CandidateSavedComparison.builder()
                .id(comparisonId)
                .candidateId(CANDIDATE_ID)
                .title("My Autumn Offers")
                .itemsJson("[{\"sourceType\":\"JOB_ADVERTISEMENT\",\"sourceId\":101}]")
                .build();
        when(savedComparisonRepository.findById(comparisonId)).thenReturn(Optional.of(persisted));

        SavedComparisonResponseDto fetched = salaryComparisonService.getSavedComparison(comparisonId, CANDIDATE_EMAIL);
        assertThat(fetched).isNotNull();
        assertThat(fetched.getTitle()).isEqualTo("My Autumn Offers");
        assertThat(fetched.getMatrix()).isNotNull();

        // 3. Security check: another candidate cannot access it
        User otherUser = User.builder().id(999L).email("other@example.com").build();
        when(userRepository.findByEmail("other@example.com")).thenReturn(Optional.of(otherUser));

        assertThatThrownBy(() -> salaryComparisonService.getSavedComparison(comparisonId, "other@example.com"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("does not belong to authenticated candidate");

        // 4. Delete saved comparison
        salaryComparisonService.deleteSavedComparison(comparisonId, CANDIDATE_EMAIL);
        verify(savedComparisonRepository).delete(persisted);
    }
}

