package com.hyrrapp.modules.recruitment.fairhiring;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.CandidateEvaluationRepository;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.recruitment.fairhiring.dto.FairHiringConfigDto;
import com.hyrrapp.modules.recruitment.fairhiring.dto.FairHiringRevealEventDto;
import com.hyrrapp.modules.recruitment.fairhiring.dto.FairHiringStatusDto;
import com.hyrrapp.modules.recruitment.fairhiring.dto.RevealCandidateRequest;
import com.hyrrapp.modules.recruitment.fairhiring.dto.UpdateFairHiringConfigRequest;
import com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringAuditLog;
import com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringConfiguration;
import com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringRevealEvent;
import com.hyrrapp.modules.recruitment.fairhiring.repository.FairHiringAuditLogRepository;
import com.hyrrapp.modules.recruitment.fairhiring.repository.FairHiringConfigurationRepository;
import com.hyrrapp.modules.recruitment.fairhiring.repository.FairHiringRevealEventRepository;
import com.hyrrapp.modules.recruitment.fairhiring.service.impl.FairHiringServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FairHiringModeAndBlindScreeningTest {

    @Mock
    private FairHiringConfigurationRepository configRepository;

    @Mock
    private FairHiringRevealEventRepository revealEventRepository;

    @Mock
    private FairHiringAuditLogRepository auditLogRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private CandidateEvaluationRepository candidateEvaluationRepository;

    @Mock
    private ApplicationRecruiterAuthorization recruiterAuthorization;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private FairHiringServiceImpl fairHiringService;

    private JobApplication testApp;
    private FairHiringConfiguration testConfig;
    private User testRecruiter;
    private User testAdmin;

    @BeforeEach
    void setUp() {
        testApp = JobApplication.builder()
                .id(101L)
                .jobId(201L)
                .companyId(10L)
                .candidateNameSnapshot("Jane Doe")
                .candidateEmailSnapshot("jane.doe@example.com")
                .location("San Francisco, CA")
                .status(ApplicationStatus.SCREENING)
                .resumeDocumentId(501L)
                .notes("Strong background in distributed systems")
                .build();

        testConfig = FairHiringConfiguration.builder()
                .id(1L)
                .jobId(201L)
                .companyId(10L)
                .enabled(true)
                .maskedStages("APPLIED,SCREENING,SHORTLISTED")
                .maskedFields("NAME,PHOTO,EMAIL,PHONE,LOCATION,RESUME_DIRECT_DOWNLOAD")
                .unmaskedRoles("ROLE_COMPANY_ADMIN,ROLE_SUPER_ADMIN")
                .evaluationRequiredBeforeReveal(true)
                .revealPermittedStages("INTERVIEW,OFFER,HIRED")
                .requireStructuredCriteria(true)
                .version(1L)
                .build();

        testRecruiter = User.builder()
                .id(20L)
                .email("recruiter@acme.com")
                .name("Alex Recruiter")
                .role(Role.RECRUITER)
                .build();

        testAdmin = User.builder()
                .id(30L)
                .email("admin@acme.com")
                .name("Sarah Admin")
                .role(Role.COMPANY_ADMIN)
                .build();
    }

    @Test
    @DisplayName("1. Masking policy masks candidate identifying fields during screening stages for recruiters")
    void testMaskingPolicy_AppliesMaskingDuringScreeningStages() {
        when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(testRecruiter));
        when(configRepository.findByJobId(201L)).thenReturn(Optional.of(testConfig));
        when(revealEventRepository.existsByApplicationId(101L)).thenReturn(false);

        JobApplicationResponse initialResponse = JobApplicationResponse.fromEntity(testApp);
        initialResponse.setResumeDownloadUrl("/api/v1/candidates/applications/101/resumes/501/download");
        Map<String, Object> answers = new LinkedHashMap<>();
        answers.put("candidate_email", "jane.doe@example.com");
        answers.put("full_name", "Jane Doe");
        answers.put("years_of_experience", "6");
        answers.put("primary_stack", "Java, Spring Boot, PostgreSQL");
        initialResponse.setFormAnswers(answers);

        JobApplicationResponse masked = fairHiringService.maskApplicationResponse(initialResponse, testApp, "recruiter@acme.com");

        assertThat(masked.getBlindScreeningActive()).isTrue();
        assertThat(masked.getCandidateRevealed()).isFalse();
        assertThat(masked.getApplicantName()).isEqualTo("Candidate #101");
        assertThat(masked.getApplicantEmail()).isEqualTo("[Masked — Fair Hiring Mode]");
        assertThat(masked.getLocation()).isEqualTo("[Masked Location]");
        assertThat(masked.getAvatarInitials()).isEqualTo("C#");
        assertThat(masked.getResumeDownloadUrl()).isNull();
        assertThat(masked.getResumeDocumentId()).isNull();

        // Non-identifying screening answers remain intact; identifying answers are masked
        assertThat(masked.getFormAnswers().get("candidate_email")).isEqualTo("[Masked — Fair Hiring Mode]");
        assertThat(masked.getFormAnswers().get("full_name")).isEqualTo("[Masked — Fair Hiring Mode]");
        assertThat(masked.getFormAnswers().get("years_of_experience")).isEqualTo("6");
        assertThat(masked.getFormAnswers().get("primary_stack")).isEqualTo("Java, Spring Boot, PostgreSQL");

        // Canonical application entity remains completely untouched
        assertThat(testApp.getCandidateNameSnapshot()).isEqualTo("Jane Doe");
        assertThat(testApp.getCandidateEmailSnapshot()).isEqualTo("jane.doe@example.com");
        assertThat(testApp.getLocation()).isEqualTo("San Francisco, CA");
    }

    @Test
    @DisplayName("2. Unmasked roles (e.g. ROLE_COMPANY_ADMIN) bypass masking policy")
    void testUnmaskedRoles_BypassMasking() {
        when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(testAdmin));
        when(configRepository.findByJobId(201L)).thenReturn(Optional.of(testConfig));
        when(revealEventRepository.existsByApplicationId(101L)).thenReturn(false);

        JobApplicationResponse initialResponse = JobApplicationResponse.fromEntity(testApp);
        JobApplicationResponse result = fairHiringService.maskApplicationResponse(initialResponse, testApp, "admin@acme.com");

        assertThat(result.getBlindScreeningActive()).isFalse();
        assertThat(result.getApplicantName()).isEqualTo("Jane Doe");
        assertThat(result.getApplicantEmail()).isEqualTo("jane.doe@example.com");
        assertThat(result.getLocation()).isEqualTo("San Francisco, CA");
    }

    @Test
    @DisplayName("3. Controlled reveal is rejected when current application stage is not permitted")
    void testControlledReveal_FailsWhenStageNotPermitted() {
        testApp.setStatus(ApplicationStatus.SCREENING); // Not in INTERVIEW, OFFER, HIRED

        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(testApp));
        when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(testRecruiter));
        when(configRepository.findByJobId(201L)).thenReturn(Optional.of(testConfig));
        when(revealEventRepository.existsByApplicationId(101L)).thenReturn(false);

        RevealCandidateRequest request = RevealCandidateRequest.builder()
                .reason("Need to contact candidate directly")
                .build();

        assertThatThrownBy(() -> fairHiringService.revealCandidateDetails(101L, request, "recruiter@acme.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Candidate reveal is not permitted in stage 'SCREENING'");
    }

    @Test
    @DisplayName("4. Controlled reveal is rejected when structured evaluation is required but incomplete")
    void testControlledReveal_FailsWhenEvaluationRequiredButMissing() {
        testApp.setStatus(ApplicationStatus.INTERVIEW); // Permitted stage, but no evaluation yet

        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(testApp));
        when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(testRecruiter));
        when(configRepository.findByJobId(201L)).thenReturn(Optional.of(testConfig));
        when(revealEventRepository.existsByApplicationId(101L)).thenReturn(false);
        when(candidateEvaluationRepository.countByApplicationId(101L)).thenReturn(0L);

        RevealCandidateRequest request = RevealCandidateRequest.builder()
                .reason("Ready to advance candidate")
                .build();

        assertThatThrownBy(() -> fairHiringService.revealCandidateDetails(101L, request, "recruiter@acme.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("A structured candidate evaluation must be completed before candidate information can be revealed");
    }

    @Test
    @DisplayName("5. Controlled reveal succeeds when preconditions are met and records auditable reveal event")
    void testControlledReveal_SucceedsWhenPreconditionsMet() {
        testApp.setStatus(ApplicationStatus.INTERVIEW);

        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(testApp));
        when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(testRecruiter));
        when(configRepository.findByJobId(201L)).thenReturn(Optional.of(testConfig));
        when(revealEventRepository.existsByApplicationId(101L)).thenReturn(false);
        when(candidateEvaluationRepository.countByApplicationId(101L)).thenReturn(1L);

        when(revealEventRepository.save(any(FairHiringRevealEvent.class))).thenAnswer(inv -> {
            FairHiringRevealEvent event = inv.getArgument(0);
            event.setId(901L);
            return event;
        });

        RevealCandidateRequest request = RevealCandidateRequest.builder()
                .reason("Candidate completed panel interview evaluation and advanced to hiring committee")
                .build();

        FairHiringRevealEventDto result = fairHiringService.revealCandidateDetails(101L, request, "recruiter@acme.com");

        assertThat(result).isNotNull();
        assertThat(result.getApplicationId()).isEqualTo(101L);
        assertThat(result.getRevealedAtStage()).isEqualTo("INTERVIEW");
        assertThat(result.getRevealedByEmail()).isEqualTo("recruiter@acme.com");
        assertThat(result.getReason()).contains("Candidate completed panel interview");

        ArgumentCaptor<FairHiringAuditLog> auditCaptor = ArgumentCaptor.forClass(FairHiringAuditLog.class);
        verify(auditLogRepository).save(auditCaptor.capture());
        FairHiringAuditLog capturedAudit = auditCaptor.getValue();
        assertThat(capturedAudit.getApplicationId()).isEqualTo(101L);
        assertThat(capturedAudit.getActorEmail()).isEqualTo("recruiter@acme.com");
        assertThat(capturedAudit.getDetails()).contains("Candidate details revealed");
    }

    @Test
    @DisplayName("6. Controlled reveal rejects duplicate reveal attempt on already revealed application")
    void testControlledReveal_RejectsDuplicateReveal() {
        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(testApp));
        when(revealEventRepository.existsByApplicationId(101L)).thenReturn(true);

        RevealCandidateRequest request = RevealCandidateRequest.builder()
                .reason("Second reveal attempt")
                .build();

        assertThatThrownBy(() -> fairHiringService.revealCandidateDetails(101L, request, "recruiter@acme.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Candidate details are already revealed");
    }

    @Test
    @DisplayName("7. Resume downloads are blocked during blind screening to prevent identity exposure")
    void testResumeDownload_BlockedDuringBlindScreening() {
        when(configRepository.findByJobId(201L)).thenReturn(Optional.of(testConfig));
        when(revealEventRepository.existsByApplicationId(101L)).thenReturn(false);

        List<SimpleGrantedAuthority> recruiterAuths = List.of(new SimpleGrantedAuthority("ROLE_RECRUITER"));
        boolean allowedForRecruiter = fairHiringService.isResumeDownloadAllowed(testApp, "recruiter@acme.com", recruiterAuths);
        assertThat(allowedForRecruiter).isFalse();

        List<SimpleGrantedAuthority> adminAuths = List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN"));
        boolean allowedForAdmin = fairHiringService.isResumeDownloadAllowed(testApp, "admin@acme.com", adminAuths);
        assertThat(allowedForAdmin).isTrue();
    }

    @Test
    @DisplayName("8. Cross-tenant access is rejected when unauthorized recruiter attempts operation on foreign job")
    void testCrossTenantIsolation_RejectsUnauthorizedRecruiter() {
        doThrow(new AccessDeniedException("Recruiter is not authorized for company 10"))
                .when(recruiterAuthorization).authorizeCompany(eq(10L), eq("hacker@othercorp.com"), anyString());
        when(recruiterAuthorization.resolveJobCompanyId(201L, null)).thenReturn(10L);

        assertThatThrownBy(() -> fairHiringService.getConfigForJob(201L, "hacker@othercorp.com"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Recruiter is not authorized");
    }

    @Test
    @DisplayName("9. Updating configuration validates stages and records audit log")
    void testConfigurationUpdate_ValidatesStagesAndAudits() {
        when(recruiterAuthorization.resolveJobCompanyId(201L, null)).thenReturn(10L);
        when(userRepository.findByEmail("admin@acme.com")).thenReturn(Optional.of(testAdmin));
        when(configRepository.findByJobId(201L)).thenReturn(Optional.of(testConfig));
        when(configRepository.save(any(FairHiringConfiguration.class))).thenAnswer(i -> i.getArgument(0));

        UpdateFairHiringConfigRequest badReq = UpdateFairHiringConfigRequest.builder()
                .enabled(true)
                .maskedStages(List.of("INVALID_STAGE_NAME"))
                .build();

        assertThatThrownBy(() -> fairHiringService.saveOrUpdateConfig(201L, badReq, "admin@acme.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid recruitment stage");

        UpdateFairHiringConfigRequest goodReq = UpdateFairHiringConfigRequest.builder()
                .enabled(true)
                .maskedStages(List.of("APPLIED", "SCREENING"))
                .evaluationRequiredBeforeReveal(false)
                .build();

        FairHiringConfigDto result = fairHiringService.saveOrUpdateConfig(201L, goodReq, "admin@acme.com");
        assertThat(result.getMaskedStages()).containsExactly("APPLIED", "SCREENING");
        assertThat(result.isEvaluationRequiredBeforeReveal()).isFalse();

        verify(auditLogRepository).save(any(FairHiringAuditLog.class));
    }

    @Test
    @DisplayName("10. Fair hiring application status accurately reflects reveal eligibility and restriction reasons")
    void testFairHiringStatus_AccuratelyReflectsEligibility() {
        testApp.setStatus(ApplicationStatus.SCREENING);

        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(testApp));
        when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(testRecruiter));
        when(configRepository.findByJobId(201L)).thenReturn(Optional.of(testConfig));
        when(revealEventRepository.existsByApplicationId(101L)).thenReturn(false);
        when(candidateEvaluationRepository.countByApplicationId(101L)).thenReturn(0L);

        FairHiringStatusDto status = fairHiringService.getFairHiringStatus(101L, "recruiter@acme.com");

        assertThat(status.isBlindScreeningActive()).isTrue();
        assertThat(status.isCandidateRevealed()).isFalse();
        assertThat(status.isEvaluationCompleted()).isFalse();
        assertThat(status.isCanReveal()).isFalse();
        assertThat(status.getRevealRestrictedReason()).contains("Reveal not allowed in stage 'SCREENING'");
    }
}
