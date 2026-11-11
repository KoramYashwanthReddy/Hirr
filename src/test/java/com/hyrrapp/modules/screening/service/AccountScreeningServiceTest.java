package com.hyrrapp.modules.screening.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.duplicate.entity.DuplicateMatchEntity;
import com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory;
import com.hyrrapp.modules.duplicate.model.DuplicateSubjectType;
import com.hyrrapp.modules.duplicate.repository.DuplicateMatchRepository;
import com.hyrrapp.modules.referral.entity.ReferralIdentityEvaluationEntity;
import com.hyrrapp.modules.referral.repository.ReferralIdentityEvaluationRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import com.hyrrapp.modules.screening.dto.*;
import com.hyrrapp.modules.screening.entity.AccountScreeningCaseEntity;
import com.hyrrapp.modules.screening.entity.EmailDomainClassificationEntity;
import com.hyrrapp.modules.screening.entity.ScreeningFindingEntity;
import com.hyrrapp.modules.screening.model.DomainClassification;
import com.hyrrapp.modules.screening.model.DomainIntelligenceSourceType;
import com.hyrrapp.modules.screening.model.ScreeningClassification;
import com.hyrrapp.modules.screening.repository.AccountScreeningCaseRepository;
import com.hyrrapp.modules.screening.repository.EmailDomainClassificationRepository;
import com.hyrrapp.modules.screening.repository.ScreeningFindingRepository;
import com.hyrrapp.modules.screening.service.impl.AccountScreeningServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 22: Account Screening Service Tests")
class AccountScreeningServiceTest {

    @Mock
    private EmailDomainClassificationRepository domainClassificationRepository;

    @Mock
    private AccountScreeningCaseRepository screeningCaseRepository;

    @Mock
    private ScreeningFindingRepository screeningFindingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @Mock
    private ReferralIdentityEvaluationRepository identityEvaluationRepository;

    @Mock
    private DuplicateMatchRepository duplicateMatchRepository;

    @SuppressWarnings("unchecked")
    private final ObjectProvider<ReferralIdentityEvaluationRepository> identityEvaluationRepoProvider = mock(ObjectProvider.class);

    @SuppressWarnings("unchecked")
    private final ObjectProvider<DuplicateMatchRepository> duplicateMatchRepoProvider = mock(ObjectProvider.class);

    private AccountScreeningServiceImpl accountScreeningService;

    private UserPrincipal adminPrincipal;
    private User testUser;

    @BeforeEach
    void setUp() {
        when(identityEvaluationRepoProvider.getIfAvailable()).thenReturn(identityEvaluationRepository);
        when(duplicateMatchRepoProvider.getIfAvailable()).thenReturn(duplicateMatchRepository);

        accountScreeningService = new AccountScreeningServiceImpl(
                domainClassificationRepository,
                screeningCaseRepository,
                screeningFindingRepository,
                userRepository,
                referralSubmissionRepository,
                authorizationService,
                tenantIsolationService,
                identityEvaluationRepoProvider,
                duplicateMatchRepoProvider
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .build();

        testUser = User.builder()
                .id(101L)
                .name("Alex Mercer")
                .firstName("Alex")
                .lastName("Mercer")
                .email("alex.mercer@legitcorp.com")
                .status("APPROVED")
                .active(true)
                .deleted(false)
                .role(Role.USER)
                .build();
    }

    @Test
    @DisplayName("1. checkEmailDomain with known disposable domain returns KNOWN_DISPOSABLE")
    void checkEmailDomain_knownDisposable() {
        EmailDomainClassificationEntity entity = EmailDomainClassificationEntity.builder()
                .id(1L)
                .domain("mailinator.com")
                .classification(DomainClassification.KNOWN_DISPOSABLE)
                .sourceType(DomainIntelligenceSourceType.APPROVED_LOCAL_LIST)
                .active(true)
                .build();

        when(domainClassificationRepository.findByDomainIgnoreCase("mailinator.com"))
                .thenReturn(Optional.of(entity));

        EmailDomainCheckRequest request = EmailDomainCheckRequest.builder()
                .email("fake.candidate@mailinator.com")
                .build();

        EmailDomainClassificationDto dto = accountScreeningService.checkEmailDomain(request);

        assertNotNull(dto);
        assertEquals("mailinator.com", dto.getDomain());
        assertEquals(DomainClassification.KNOWN_DISPOSABLE, dto.getClassification());
    }

    @Test
    @DisplayName("2. checkEmailDomain with unlisted domain returns UNKNOWN (never defaults to disposable)")
    void checkEmailDomain_unlistedDomain_returnsUnknown() {
        when(domainClassificationRepository.findByDomainIgnoreCase("regular-university.edu"))
                .thenReturn(Optional.empty());

        EmailDomainCheckRequest request = EmailDomainCheckRequest.builder()
                .domain("regular-university.edu")
                .build();

        EmailDomainClassificationDto dto = accountScreeningService.checkEmailDomain(request);

        assertNotNull(dto);
        assertEquals("regular-university.edu", dto.getDomain());
        assertEquals(DomainClassification.UNKNOWN, dto.getClassification());
        assertTrue(dto.getExplanation().contains("not listed"));
    }

    @Test
    @DisplayName("3. screenAccount with clean, verified user returns CLEAR")
    void screenAccount_cleanAccount_returnsClear() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(domainClassificationRepository.findByDomainIgnoreCase("legitcorp.com"))
                .thenReturn(Optional.empty());

        when(screeningCaseRepository.save(any(AccountScreeningCaseEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AccountScreeningCaseDto result = accountScreeningService.screenAccount(
                adminPrincipal, 101L, AccountScreeningRequest.builder().companyId(10L).build());

        assertNotNull(result);
        assertEquals(ScreeningClassification.CLEAR, result.getOverallClassification());
        assertEquals(0, result.getTotalFindingsCount());
    }

    @Test
    @DisplayName("4. screenAccount with disposable email domain generates finding and ELEVATED_CONCERN")
    void screenAccount_disposableDomain_elevatedConcern() {
        testUser.setEmail("alex.disposable@tempmail.com");
        testUser.setStatus("PENDING");

        EmailDomainClassificationEntity disposableEntity = EmailDomainClassificationEntity.builder()
                .domain("tempmail.com")
                .classification(DomainClassification.KNOWN_DISPOSABLE)
                .active(true)
                .build();

        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(domainClassificationRepository.findByDomainIgnoreCase("tempmail.com"))
                .thenReturn(Optional.of(disposableEntity));

        when(screeningCaseRepository.save(any(AccountScreeningCaseEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AccountScreeningCaseDto result = accountScreeningService.screenAccount(
                adminPrincipal, 101L, AccountScreeningRequest.builder().companyId(10L).build());

        assertNotNull(result);
        assertEquals(ScreeningClassification.ELEVATED_CONCERN, result.getOverallClassification());
        assertTrue(result.getFindings().stream().anyMatch(f -> "DISPOSABLE_EMAIL_DOMAIN".equals(f.getReasonCode())));
    }

    @Test
    @DisplayName("5. screenAccount with suspended/disabled account generates SUSPENDED_ACCOUNT finding")
    void screenAccount_suspendedAccount_detected() {
        testUser.setActive(false);

        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(domainClassificationRepository.findByDomainIgnoreCase("legitcorp.com"))
                .thenReturn(Optional.empty());

        when(screeningCaseRepository.save(any(AccountScreeningCaseEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AccountScreeningCaseDto result = accountScreeningService.screenAccount(
                adminPrincipal, 101L, AccountScreeningRequest.builder().companyId(10L).build());

        assertNotNull(result);
        assertEquals(ScreeningClassification.ELEVATED_CONCERN, result.getOverallClassification());
        assertTrue(result.getFindings().stream().anyMatch(f -> "SUSPENDED_ACCOUNT".equals(f.getReasonCode())));
    }

    @Test
    @DisplayName("6. screenCandidate integrates Module 20 self-referral identity flags")
    void screenCandidate_module20IdentitySignals_integrated() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));

        ReferralIdentityEvaluationEntity eval = ReferralIdentityEvaluationEntity.builder()
                .candidateUserId(101L)
                .isSelfReferral(true)
                .build();
        when(identityEvaluationRepository.findByCompanyIdAndCandidateUserId(10L, 101L)).thenReturn(List.of(eval));

        when(screeningCaseRepository.save(any(AccountScreeningCaseEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AccountScreeningCaseDto result = accountScreeningService.screenCandidate(
                adminPrincipal, 101L, 10L, "corr-123");

        assertNotNull(result);
        assertTrue(result.getFindings().stream().anyMatch(f -> "IDENTITY_RELATIONSHIP_FLAG".equals(f.getReasonCode())));
    }

    @Test
    @DisplayName("7. screenCandidate integrates Module 21 duplicate matches")
    void screenCandidate_module21DuplicateSignals_integrated() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));

        DuplicateMatchEntity match = DuplicateMatchEntity.builder()
                .sourceRecordType(DuplicateSubjectType.CANDIDATE)
                .sourceRecordId(101L)
                .matchCategory(DuplicateMatchCategory.EXACT_ACCOUNT_MATCH)
                .build();
        when(duplicateMatchRepository.findBySourceRecordTypeAndSourceRecordId(DuplicateSubjectType.CANDIDATE, 101L))
                .thenReturn(List.of(match));

        when(screeningCaseRepository.save(any(AccountScreeningCaseEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AccountScreeningCaseDto result = accountScreeningService.screenCandidate(
                adminPrincipal, 101L, 10L, "corr-456");

        assertNotNull(result);
        assertTrue(result.getFindings().stream().anyMatch(f -> "DUPLICATE_CANDIDATE_FLAG".equals(f.getReasonCode())));
    }

    @Test
    @DisplayName("8. getCompanyOverview calculates aggregated metrics accurately")
    void getCompanyOverview_aggregatesAccurately() {
        when(screeningCaseRepository.countByCompanyId(10L)).thenReturn(50L);
        when(screeningCaseRepository.countByCompanyIdAndOverallClassification(10L, ScreeningClassification.CLEAR)).thenReturn(40L);
        when(screeningCaseRepository.countByCompanyIdAndOverallClassification(10L, ScreeningClassification.REVIEW_RECOMMENDED)).thenReturn(7L);
        when(screeningCaseRepository.countByCompanyIdAndOverallClassification(10L, ScreeningClassification.ELEVATED_CONCERN)).thenReturn(3L);

        ScreeningFindingEntity f = ScreeningFindingEntity.builder()
                .reasonCode("DISPOSABLE_EMAIL_DOMAIN")
                .build();
        when(screeningFindingRepository.findByCompanyIdAndReasonCode(10L, "DISPOSABLE_EMAIL_DOMAIN"))
                .thenReturn(List.of(f, f));
        when(screeningFindingRepository.findByCompanyIdAndReasonCode(10L, "UNVERIFIED_EMAIL_ADDRESS"))
                .thenReturn(List.of(f));

        CompanyScreeningOverviewDto overview = accountScreeningService.getCompanyOverview(adminPrincipal, 10L);

        assertNotNull(overview);
        assertEquals(50L, overview.getTotalScreeningsCount());
        assertEquals(40L, overview.getClearScreeningsCount());
        assertEquals(7L, overview.getReviewRecommendedCount());
        assertEquals(3L, overview.getElevatedConcernCount());
        assertEquals(2L, overview.getDisposableEmailCount());
        assertEquals(1L, overview.getUnverifiedAccountCount());
    }
}
