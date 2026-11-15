package com.hyrrapp.modules.customersuccess;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.*;
import com.hyrrapp.modules.customersuccess.entity.*;
import com.hyrrapp.modules.customersuccess.repository.*;
import com.hyrrapp.modules.customersuccess.service.CompanyAdoptionService;
import com.hyrrapp.modules.customersuccess.service.CustomerFollowUpService;
import com.hyrrapp.modules.customersuccess.service.impl.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class CompanyOnboardingServiceTest {

    @Mock
    private OnboardingTemplateRepository templateRepository;
    @Mock
    private OnboardingTemplateMilestoneRepository templateMilestoneRepository;
    @Mock
    private CompanyOnboardingRepository onboardingRepository;
    @Mock
    private CompanyOnboardingMilestoneRepository milestoneRepository;
    @Mock
    private OnboardingBlockerRepository blockerRepository;
    @Mock
    private AdoptionSignalRepository signalRepository;
    @Mock
    private AdoptionMetricSnapshotRepository snapshotRepository;
    @Mock
    private ProactiveRuleRepository ruleRepository;
    @Mock
    private ProactiveRecommendationRepository recommendationRepository;
    @Mock
    private AdoptionEvaluationRunRepository evaluationRunRepository;
    @Mock
    private CompanyRelationshipRepository relationshipRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CustomerFollowUpService followUpService;
    @Mock
    private CompanyAdoptionService mockAdoptionService;
    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private OnboardingTemplateServiceImpl templateService;

    private CompanyOnboardingServiceImpl onboardingService;
    private OnboardingBlockerServiceImpl blockerService;
    private CompanyAdoptionServiceImpl adoptionService;
    private ProactiveSupportEngineServiceImpl proactiveService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        adminPrincipal = new UserPrincipal(
                1L, "Admin", "User", "admin@hyrrapp.com", "password",
                Role.ADMIN, true, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );

        auditorPrincipal = new UserPrincipal(
                2L, "Auditor", "User", "auditor@hyrrapp.com", "password",
                Role.SUPPORT_AUDITOR, true, List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR"))
        );

        onboardingService = new CompanyOnboardingServiceImpl(
                onboardingRepository,
                milestoneRepository,
                blockerRepository,
                templateService,
                relationshipRepository,
                companyRepository,
                userRepository
        );

        blockerService = new OnboardingBlockerServiceImpl(
                blockerRepository,
                onboardingRepository,
                milestoneRepository
        );

        adoptionService = new CompanyAdoptionServiceImpl(
                signalRepository,
                snapshotRepository,
                onboardingRepository,
                blockerRepository,
                companyRepository,
                entityManager
        );

        proactiveService = new ProactiveSupportEngineServiceImpl(
                ruleRepository,
                recommendationRepository,
                evaluationRunRepository,
                onboardingRepository,
                milestoneRepository,
                blockerRepository,
                relationshipRepository,
                companyRepository,
                mockAdoptionService,
                followUpService
        );
    }

    @Test
    @DisplayName("ONB-01: Template Lifecycle - Creation and Published Version Immutability")
    void testTemplateLifecycle() {
        CreateOnboardingTemplateRequest request = CreateOnboardingTemplateRequest.builder()
                .name("Enterprise Standard Onboarding")
                .description("Standard 30-day onboarding workflow")
                .applicableSegment("ENTERPRISE")
                .applicableCategory("GENERAL")
                .milestones(List.of(
                        CreateOnboardingTemplateRequest.CreateTemplateMilestoneRequest.builder()
                                .title("Initial Kickoff")
                                .displayOrder(1)
                                .requiredFlag(true)
                                .offsetDays(3)
                                .build()
                ))
                .build();

        when(templateRepository.save(any(OnboardingTemplateEntity.class))).thenAnswer(i -> {
            OnboardingTemplateEntity e = i.getArgument(0);
            e.setId(10L);
            return e;
        });

        OnboardingTemplateDto created = templateService.createTemplate(request, adminPrincipal);
        assertNotNull(created);
        assertEquals("Enterprise Standard Onboarding", created.getName());
        assertEquals("DRAFT", created.getStatus());
        assertEquals(1, created.getVersion());

        // Test immutability once published
        OnboardingTemplateEntity publishedEntity = OnboardingTemplateEntity.builder()
                .id(10L)
                .templateId("TPL-ENT-001")
                .name("Enterprise Standard Onboarding")
                .status("PUBLISHED")
                .version(1)
                .build();

        when(templateRepository.findByTemplateId("TPL-ENT-001")).thenReturn(Optional.of(publishedEntity));

        UpdateOnboardingTemplateRequest updateReq = UpdateOnboardingTemplateRequest.builder()
                .name("Attempted Name Change")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                templateService.updateTemplate("TPL-ENT-001", updateReq, adminPrincipal)
        );
        assertTrue(ex.getMessage().contains("Published templates cannot be modified directly"));
    }

    @Test
    @DisplayName("ONB-02: Start Onboarding - Canonical Company Grounding and Duplicate Active Prevention")
    void testStartOnboarding_CanonicalCompanyValidation() {
        StartOnboardingRequest request = StartOnboardingRequest.builder()
                .companyId(50L)
                .templateId("TPL-ENT-001")
                .build();

        // 1. Company not found in canonical table
        when(companyRepository.findById(50L)).thenReturn(Optional.empty());
        IllegalArgumentException notFoundEx = assertThrows(IllegalArgumentException.class, () ->
                onboardingService.startOnboarding(request, adminPrincipal)
        );
        assertTrue(notFoundEx.getMessage().contains("Company not found with id: 50"));

        // 2. Company found, but active onboarding already exists
        Company company = Company.builder().id(50L).name("Acme Corp").build();
        when(companyRepository.findById(50L)).thenReturn(Optional.of(company));
        when(onboardingRepository.existsByCompanyIdAndStatusIn(eq(50L), anyList())).thenReturn(true);

        IllegalStateException duplicateEx = assertThrows(IllegalStateException.class, () ->
                onboardingService.startOnboarding(request, adminPrincipal)
        );
        assertTrue(duplicateEx.getMessage().contains("Active onboarding already exists"));
    }

    @Test
    @DisplayName("ONB-03: Start Onboarding - Successful Initial Workflow and Milestones Setup")
    void testStartOnboarding_Success() {
        StartOnboardingRequest request = StartOnboardingRequest.builder()
                .companyId(50L)
                .templateId("TPL-ENT-001")
                .build();

        Company company = Company.builder().id(50L).name("Acme Corp").build();
        when(companyRepository.findById(50L)).thenReturn(Optional.of(company));
        when(onboardingRepository.existsByCompanyIdAndStatusIn(eq(50L), anyList())).thenReturn(false);

        OnboardingTemplateEntity template = OnboardingTemplateEntity.builder()
                .templateId("TPL-ENT-001")
                .name("Enterprise Onboarding")
                .status("PUBLISHED")
                .version(1)
                .milestones(List.of(
                        OnboardingTemplateMilestoneEntity.builder()
                                .milestoneDefId("MSD-01")
                                .title("Kickoff Call")
                                .displayOrder(1)
                                .requiredFlag(true)
                                .offsetDays(3)
                                .build()
                ))
                .build();

        when(templateRepository.findByTemplateId("TPL-ENT-001")).thenReturn(Optional.of(template));
        when(relationshipRepository.findByCompanyId(50L)).thenReturn(Optional.empty());
        when(onboardingRepository.save(any(CompanyOnboardingEntity.class))).thenAnswer(i -> {
            CompanyOnboardingEntity e = i.getArgument(0);
            e.setId(100L);
            return e;
        });

        CompanyOnboardingDto dto = onboardingService.startOnboarding(request, adminPrincipal);
        assertNotNull(dto);
        assertEquals(50L, dto.getCompanyId());
        assertEquals("IN_PROGRESS", dto.getStatus());
        assertEquals(0, dto.getProgressPercentage());
        verify(milestoneRepository, times(1)).saveAll(anyList());
    }

    @Test
    @DisplayName("ONB-04: Milestone Completion Enforcement - Incomplete Required Milestones Block Completion")
    void testMilestoneCompletionEnforcement() {
        CompanyOnboardingEntity onboarding = CompanyOnboardingEntity.builder()
                .id(100L)
                .onboardingId("ONB-1001")
                .companyId(50L)
                .status("IN_PROGRESS")
                .build();
        when(onboardingRepository.findByOnboardingId("ONB-1001")).thenReturn(Optional.of(onboarding));

        // 3 required milestones total, only 1 completed
        when(milestoneRepository.countByOnboarding_OnboardingIdAndRequiredFlagTrue("ONB-1001")).thenReturn(3L);
        when(milestoneRepository.countByOnboarding_OnboardingIdAndRequiredFlagTrueAndStatus("ONB-1001", "COMPLETED")).thenReturn(1L);
        when(milestoneRepository.countByOnboarding_OnboardingIdAndRequiredFlagTrueAndStatus("ONB-1001", "SKIPPED")).thenReturn(0L);

        UpdateOnboardingStatusRequest statusReq = UpdateOnboardingStatusRequest.builder()
                .status("COMPLETED")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                onboardingService.updateOnboardingStatus("ONB-1001", statusReq, adminPrincipal)
        );
        assertTrue(ex.getMessage().contains("Cannot complete onboarding while required milestones remain incomplete"));
    }

    @Test
    @DisplayName("ONB-05: Progress Calculation - Accurately Computed Based on Required Milestones")
    void testProgressCalculation() {
        CompanyOnboardingEntity onboarding = CompanyOnboardingEntity.builder()
                .id(100L)
                .onboardingId("ONB-1001")
                .companyId(50L)
                .status("IN_PROGRESS")
                .progressPercentage(0)
                .build();
        when(onboardingRepository.findByOnboardingId("ONB-1001")).thenReturn(Optional.of(onboarding));

        // 4 required milestones total, 2 completed -> 50%
        when(milestoneRepository.countByOnboarding_OnboardingIdAndRequiredFlagTrue("ONB-1001")).thenReturn(4L);
        when(milestoneRepository.countByOnboarding_OnboardingIdAndRequiredFlagTrueAndStatus("ONB-1001", "COMPLETED")).thenReturn(2L);
        when(milestoneRepository.countByOnboarding_OnboardingIdAndRequiredFlagTrueAndStatus("ONB-1001", "SKIPPED")).thenReturn(0L);

        int progress = onboardingService.calculateProgress("ONB-1001");
        assertEquals(50, progress);
        assertEquals(50, onboarding.getProgressPercentage());
    }

    @Test
    @DisplayName("ONB-06: Blocker Lifecycle - Setting BLOCKED on Log, Restoring IN_PROGRESS on Resolution")
    void testBlockerLifecycle() {
        CompanyOnboardingEntity onboarding = CompanyOnboardingEntity.builder()
                .id(100L)
                .onboardingId("ONB-1001")
                .companyId(50L)
                .status("IN_PROGRESS")
                .build();
        when(onboardingRepository.findByOnboardingId("ONB-1001")).thenReturn(Optional.of(onboarding));

        CreateBlockerRequest req = CreateBlockerRequest.builder()
                .category("TECHNICAL")
                .description("SSO SAML metadata rejected by customer IdP")
                .severity("HIGH")
                .build();

        when(blockerRepository.save(any(OnboardingBlockerEntity.class))).thenAnswer(i -> {
            OnboardingBlockerEntity e = i.getArgument(0);
            e.setId(301L);
            return e;
        });

        OnboardingBlockerDto blockerDto = blockerService.createBlocker("ONB-1001", req, adminPrincipal);
        assertNotNull(blockerDto);
        assertEquals("BLOCKED", onboarding.getStatus());

        // Now resolve the blocker
        OnboardingBlockerEntity blockerEntity = OnboardingBlockerEntity.builder()
                .id(301L)
                .blockerId("BLK-3001")
                .onboardingId("ONB-1001")
                .status("OPEN")
                .build();
        when(blockerRepository.findByBlockerId("BLK-3001")).thenReturn(Optional.of(blockerEntity));
        when(blockerRepository.findByOnboardingIdAndStatusIn(eq("ONB-1001"), anyList())).thenReturn(Collections.emptyList());

        ResolveBlockerRequest resolveReq = ResolveBlockerRequest.builder()
                .resolutionSummary("Updated ACS URL in Okta configuration; auth test succeeded")
                .build();

        OnboardingBlockerDto resolved = blockerService.resolveBlocker("BLK-3001", resolveReq, adminPrincipal);
        assertNotNull(resolved);
        assertEquals("RESOLVED", resolved.getStatus());
        assertEquals("IN_PROGRESS", onboarding.getStatus());
    }

    @Test
    @DisplayName("ONB-07: Adoption Signals - Idempotent Signal Ingestion")
    void testAdoptionSignalIdempotency() {
        IngestAdoptionSignalRequest req = IngestAdoptionSignalRequest.builder()
                .companyId(50L)
                .signalKey("team_invites_sent")
                .signalCategory("TEAM_ACTIVATION")
                .valueNumeric(5.0)
                .idempotencyKey("IDEMP-KEY-999")
                .build();

        AdoptionSignalEntity existing = AdoptionSignalEntity.builder()
                .id(401L)
                .signalId("SIG-401")
                .companyId(50L)
                .signalKey("team_invites_sent")
                .idempotencyKey("IDEMP-KEY-999")
                .build();
        when(signalRepository.existsByIdempotencyKey("IDEMP-KEY-999")).thenReturn(true);
        when(signalRepository.findByCompanyIdAndSignalKeyOrderByOccurredAtDesc(50L, "team_invites_sent"))
                .thenReturn(List.of(existing));

        AdoptionSignalDto result = adoptionService.ingestSignal(req);
        assertNotNull(result);
        assertEquals("SIG-401", result.getSignalId());
        verify(signalRepository, never()).save(any(AdoptionSignalEntity.class));
    }

    @Test
    @DisplayName("ONB-08: Proactive Rules - Evaluation and Deduplication")
    void testProactiveRuleEvaluation_Deduplication() {
        Company company = Company.builder().id(50L).name("Acme Corp").build();
        when(companyRepository.findById(50L)).thenReturn(Optional.of(company));

        ProactiveRuleEntity rule = ProactiveRuleEntity.builder()
                .id(501L)
                .ruleId("RUL-501")
                .ruleKey("RULE_ONBOARDING_STALLED")
                .name("Onboarding Stalled Detection")
                .signalKey("ONBOARDING_STALLED_DAYS")
                .operator("STALLED_DAYS")
                .thresholdValue(14.0)
                .recommendationType("ONBOARDING_UNBLOCK")
                .severity("HIGH")
                .enabled(true)
                .cooldownDays(7)
                .build();

        when(ruleRepository.findByEnabledTrue()).thenReturn(List.of(rule));
        when(mockAdoptionService.getCompanyAdoptionSummary(50L, "LAST_30_DAYS")).thenReturn(new CompanyAdoptionSummaryDto());
        when(onboardingRepository.findFirstByCompanyIdAndStatusIn(eq(50L), anyList())).thenReturn(Optional.empty());
        when(relationshipRepository.findByCompanyId(50L)).thenReturn(Optional.empty());

        // Mock existing active recommendation for deduplication
        ProactiveRecommendationEntity existingRec = ProactiveRecommendationEntity.builder()
                .recommendationId("REC-EXISTING")
                .companyId(50L)
                .ruleKey("RULE_ONBOARDING_STALLED")
                .status("OPEN")
                .build();

        when(recommendationRepository.findFirstByCompanyIdAndRuleKeyAndStatusIn(eq(50L), eq("RULE_ONBOARDING_STALLED"), anyList()))
                .thenReturn(Optional.of(existingRec));

        List<ProactiveRecommendationDto> generated = proactiveService.evaluateCompany(50L);
        assertEquals(0, generated.size(), "Duplicate recommendation must be skipped when open recommendation exists");
        verify(recommendationRepository, never()).save(any(ProactiveRecommendationEntity.class));
    }

    @Test
    @DisplayName("ONB-09: Auditor Zero-Mutation Guard - ROLE_SUPPORT_AUDITOR cannot perform mutations")
    void testAuditorZeroMutationGuard() {
        SupportSecurityEvaluator securityEvaluator = new SupportSecurityEvaluator(null, null, null, null);

        // Auditor must have read access
        assertTrue(securityEvaluator.canViewCompanyOnboarding(auditorPrincipal));
        assertTrue(securityEvaluator.canViewAdoptionMetrics(auditorPrincipal));
        assertTrue(securityEvaluator.canViewProactiveRecommendations(auditorPrincipal));

        // Auditor MUST NOT have mutation access
        assertFalse(securityEvaluator.canManageCompanyOnboarding(auditorPrincipal));
        assertFalse(securityEvaluator.canManageOnboardingTemplates(auditorPrincipal));
        assertFalse(securityEvaluator.canManageOnboardingBlockers(auditorPrincipal));
        assertFalse(securityEvaluator.canIngestAdoptionSignals(auditorPrincipal));
        assertFalse(securityEvaluator.canManageProactiveRules(auditorPrincipal));
        assertFalse(securityEvaluator.canManageProactiveRecommendations(auditorPrincipal));
        assertFalse(securityEvaluator.canTriggerAdoptionEvaluation(auditorPrincipal));

        // Admin must have mutation access
        assertTrue(securityEvaluator.canManageCompanyOnboarding(adminPrincipal));
        assertTrue(securityEvaluator.canManageOnboardingTemplates(adminPrincipal));
        assertTrue(securityEvaluator.canManageOnboardingBlockers(adminPrincipal));
        assertTrue(securityEvaluator.canIngestAdoptionSignals(adminPrincipal));
        assertTrue(securityEvaluator.canManageProactiveRules(adminPrincipal));
        assertTrue(securityEvaluator.canManageProactiveRecommendations(adminPrincipal));
        assertTrue(securityEvaluator.canTriggerAdoptionEvaluation(adminPrincipal));
    }
}
