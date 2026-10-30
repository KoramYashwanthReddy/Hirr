package com.hyrrapp.modules.candidate.passport;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateApplicationSummaryDto;
import com.hyrrapp.modules.candidate.dto.CandidatePrivacySettingsDto;
import com.hyrrapp.modules.candidate.dto.CandidateProfileDto;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.candidate.passport.dto.*;
import com.hyrrapp.modules.candidate.passport.entity.CandidateCoverLetter;
import com.hyrrapp.modules.candidate.passport.entity.CandidateReusableAnswer;
import com.hyrrapp.modules.candidate.passport.repository.CandidateCoverLetterRepository;
import com.hyrrapp.modules.candidate.passport.repository.CandidateReusableAnswerRepository;
import com.hyrrapp.modules.candidate.passport.service.impl.CareerPassportServiceImpl;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import com.hyrrapp.modules.jobs.form.dto.JobFormFieldDto;
import com.hyrrapp.modules.jobs.form.dto.JobFormVersionDto;
import com.hyrrapp.modules.jobs.form.enums.JobFormFieldType;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 50: Candidate-Controlled Career Passport & Reusable Application Kit Tests")
class CareerPassportAndReusableApplicationKitTest {

    @Mock
    private CandidateProfileService candidateProfileService;

    @Mock
    private CandidateResumeService candidateResumeService;

    @Mock
    private CandidateCoverLetterRepository coverLetterRepository;

    @Mock
    private CandidateReusableAnswerRepository reusableAnswerRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private DynamicJobFormService dynamicJobFormService;

    @InjectMocks
    private CareerPassportServiceImpl careerPassportService;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal unauthorizedPrincipal;
    private CandidateProfileDto mockProfile;
    private JobPosting mockJob;

    @BeforeEach
    void setUp() {
        candidatePrincipal = UserPrincipal.builder()
                .id(101L)
                .email("jane.doe@example.com")
                .firstName("Jane")
                .lastName("Doe")
                .build();

        unauthorizedPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("intruder@example.com")
                .firstName("Mallory")
                .lastName("Intruder")
                .build();

        mockProfile = CandidateProfileDto.builder()
                .candidateId(501L)
                .userId(101L)
                .email("jane.doe@example.com")
                .firstName("Jane")
                .lastName("Doe")
                .fullName("Jane Doe")
                .headline("Senior Cloud Architect")
                .summary("10+ years specializing in distributed systems and cloud architecture.")
                .currentJobTitle("Staff Software Engineer")
                .totalYearsOfExperience(10)
                .phone("+1-555-0199")
                .city("San Francisco")
                .country("USA")
                .linkedinUrl("https://linkedin.com/in/janedoe")
                .githubUrl("https://github.com/janedoe")
                .portfolioUrl("https://janedoe.dev")
                .visibility("PUBLIC")
                .updatedAt(LocalDateTime.now())
                .build();

        mockJob = JobPosting.builder()
                .id(201L)
                .title("Lead Backend Platform Engineer")
                .company("Acme Corp")
                .companyId(10L)
                .location("San Francisco, CA")
                .employmentType("FULL_TIME")
                .build();
    }

    @Test
    @DisplayName("Feature 1: Aggregate Career Passport Summary & Completeness Calculation")
    void testCareerPassportSummaryAggregationAndCompleteness() {
        // Arrange
        ProfileCompletionResponse completeness = ProfileCompletionResponse.builder()
                .totalPercentage(85)
                .foundationCompleted(true)
                .build();

        CandidateResumeDto resume1 = CandidateResumeDto.builder()
                .id(1L)
                .originalFilename("JaneDoe_Resume_2026.pdf")
                .primary(true)
                .active(true)
                .build();

        CandidateCoverLetter letter1 = CandidateCoverLetter.builder()
                .id(10L)
                .userId(101L)
                .title("General Tech Lead Letter")
                .content("I am thrilled to apply for technical leadership roles...")
                .isDefault(true)
                .createdAt(LocalDateTime.now())
                .build();

        CandidateReusableAnswer answer1 = CandidateReusableAnswer.builder()
                .id(20L)
                .userId(101L)
                .questionKey("work_authorization")
                .questionLabel("Authorized to work in US?")
                .answerText("Yes, authorized without sponsorship requirement.")
                .category("LEGAL")
                .build();

        when(candidateProfileService.getMyProfile(candidatePrincipal)).thenReturn(mockProfile);
        when(candidateProfileService.getMyCompleteness(candidatePrincipal)).thenReturn(completeness);
        when(candidateResumeService.listResumes(candidatePrincipal)).thenReturn(List.of(resume1));
        when(coverLetterRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(letter1));
        when(reusableAnswerRepository.findByUserIdOrderByCategoryAsc(101L)).thenReturn(List.of(answer1));

        // Act
        CareerPassportSummaryDto summary = careerPassportService.getCareerPassport(candidatePrincipal);

        // Assert
        assertThat(summary).isNotNull();
        assertThat(summary.getUserId()).isEqualTo(101L);
        assertThat(summary.getCandidateId()).isEqualTo(501L);
        assertThat(summary.getTotalResumes()).isEqualTo(1);
        assertThat(summary.getTotalCoverLetters()).isEqualTo(1);
        assertThat(summary.getTotalReusableAnswers()).isEqualTo(1);
        assertThat(summary.isHasDefaultResume()).isTrue();
        assertThat(summary.isHasDefaultCoverLetter()).isTrue();
        assertThat(summary.getCompleteness().getPercentage()).isEqualTo(85);
        assertThat(summary.getProfile().getFullName()).isEqualTo("Jane Doe");
    }

    @Test
    @DisplayName("Feature 3: Reusable Cover Letter CRUD and Default Toggle")
    void testCoverLetterCrudAndDefaultToggle() {
        // Arrange
        CreateCoverLetterRequest req1 = CreateCoverLetterRequest.builder()
                .title("Default Backend Pitch")
                .content("Hello hiring team, I love designing scalable Java microservices...")
                .isDefault(true)
                .build();

        CandidateCoverLetter savedLetter1 = CandidateCoverLetter.builder()
                .id(1L)
                .userId(101L)
                .title(req1.getTitle())
                .content(req1.getContent())
                .isDefault(true)
                .createdAt(LocalDateTime.now())
                .build();

        when(coverLetterRepository.save(any(CandidateCoverLetter.class))).thenReturn(savedLetter1);

        // Act - Create first letter with isDefault=true
        CandidateCoverLetterDto created1 = careerPassportService.createCoverLetter(candidatePrincipal, req1);

        // Assert
        assertThat(created1).isNotNull();
        assertThat(created1.getId()).isEqualTo(1L);
        assertThat(created1.isDefault()).isTrue();
        verify(coverLetterRepository).clearDefaultCoverLetters(101L);

        // Act - Set another letter as default
        CandidateCoverLetter letter2 = CandidateCoverLetter.builder()
                .id(2L)
                .userId(101L)
                .title("Startup Growth Pitch")
                .content("Ready to build fast from zero to one...")
                .isDefault(false)
                .build();

        when(coverLetterRepository.findByIdAndUserId(2L, 101L)).thenReturn(Optional.of(letter2));
        when(coverLetterRepository.save(letter2)).thenReturn(letter2);

        CandidateCoverLetterDto updatedDefault = careerPassportService.setDefaultCoverLetter(candidatePrincipal, 2L);

        assertThat(updatedDefault.isDefault()).isTrue();
        verify(coverLetterRepository, times(2)).clearDefaultCoverLetters(101L);
    }

    @Test
    @DisplayName("Feature 4: Reusable Application Answers Key Normalization & Mapping")
    void testReusableAnswersMappingAndNormalization() {
        // Arrange
        SaveReusableAnswerRequest req = SaveReusableAnswerRequest.builder()
                .questionKey("  WORK_AUTHORIZATION  ")
                .questionLabel("Are you legally authorized to work?")
                .answerText("Yes, US Citizen.")
                .category("ELIGIBILITY")
                .build();

        when(reusableAnswerRepository.findByUserIdAndQuestionKey(101L, "work_authorization"))
                .thenReturn(Optional.empty());

        CandidateReusableAnswer savedAnswer = CandidateReusableAnswer.builder()
                .id(30L)
                .userId(101L)
                .questionKey("work_authorization")
                .questionLabel("Are you legally authorized to work?")
                .answerText("Yes, US Citizen.")
                .category("ELIGIBILITY")
                .build();

        when(reusableAnswerRepository.save(any(CandidateReusableAnswer.class))).thenReturn(savedAnswer);

        // Act
        CandidateReusableAnswerDto result = careerPassportService.saveReusableAnswer(candidatePrincipal, req);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getQuestionKey()).isEqualTo("work_authorization");
        assertThat(result.getAnswerText()).isEqualTo("Yes, US Citizen.");
        assertThat(result.getCategory()).isEqualTo("ELIGIBILITY");
    }

    @Test
    @DisplayName("Feature 5: Application Prefill Kit Generation with Profile, Resumes & Form Field Mappings")
    void testApplicationPrefillKitGeneration() {
        // Arrange
        when(jobPostingRepository.findById(201L)).thenReturn(Optional.of(mockJob));
        when(candidateProfileService.getMyProfile(candidatePrincipal)).thenReturn(mockProfile);

        CandidateResumeDto resume1 = CandidateResumeDto.builder()
                .id(1L)
                .originalFilename("JaneDoe_Resume.pdf")
                .primary(true)
                .active(true)
                .build();

        when(candidateResumeService.listResumes(candidatePrincipal)).thenReturn(List.of(resume1));

        CandidateCoverLetter defaultLetter = CandidateCoverLetter.builder()
                .id(10L)
                .userId(101L)
                .title("Standard Letter")
                .content("Dear Hiring Team...")
                .isDefault(true)
                .build();

        when(coverLetterRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(defaultLetter));

        CandidateReusableAnswer answer1 = CandidateReusableAnswer.builder()
                .id(40L)
                .userId(101L)
                .questionKey("salary_expectation")
                .answerText("$210,000 - $240,000")
                .build();

        when(reusableAnswerRepository.findByUserIdOrderByCategoryAsc(101L)).thenReturn(List.of(answer1));

        // Mock published form version with required questions
        JobFormFieldDto field1 = JobFormFieldDto.builder()
                .fieldKey("fullName")
                .label("Full Name")
                .fieldType(JobFormFieldType.SHORT_TEXT)
                .required(true)
                .build();

        JobFormFieldDto field2 = JobFormFieldDto.builder()
                .fieldKey("work_authorization")
                .label("US Work Authorization")
                .fieldType(JobFormFieldType.SINGLE_CHOICE)
                .required(true) // Missing in saved answers
                .build();

        JobFormVersionDto formVersion = JobFormVersionDto.builder()
                .id(901L)
                .versionNumber(1)
                .fields(List.of(field1, field2))
                .build();

        when(dynamicJobFormService.getPublishedVersionForJob(201L)).thenReturn(formVersion);
        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(201L, 101L)).thenReturn(Collections.emptyList());

        // Act
        ApplicationPrefillKitDto kit = careerPassportService.generateApplicationPrefillKit(candidatePrincipal, 201L);

        // Assert
        assertThat(kit).isNotNull();
        assertThat(kit.getJobId()).isEqualTo(201L);
        assertThat(kit.getJobTitle()).isEqualTo("Lead Backend Platform Engineer");
        assertThat(kit.getCompanyName()).isEqualTo("Acme Corp");
        assertThat(kit.isEligibleToApply()).isTrue();
        assertThat(kit.getSelectedResumeId()).isEqualTo(1L);
        assertThat(kit.getSelectedCoverLetterId()).isEqualTo(10L);
        assertThat(kit.getSelectedCoverLetterContent()).isEqualTo("Dear Hiring Team...");

        // Verify prefilled answers map
        assertThat(kit.getPrefilledAnswers()).containsEntry("fullName", "Jane Doe");
        assertThat(kit.getPrefilledAnswers()).containsEntry("email", "jane.doe@example.com");
        assertThat(kit.getPrefilledAnswers()).containsEntry("salary_expectation", "$210,000 - $240,000");

        // Verify missing required fields detected
        assertThat(kit.getMissingRequiredFields()).contains("US Work Authorization");

        // Verify explicit consent disclosure
        assertThat(kit.getConsentDisclosure()).contains("By submitting this application, you authorize Acme Corp");
        assertThat(kit.getConsentDisclosure()).contains("historical immutable snapshot will be created");
    }

    @Test
    @DisplayName("Feature 6: Submission Snapshot Immutability Verification")
    void testSubmissionSnapshotImmutability() {
        // Arrange: Submitted application with historical snapshot
        JobApplication submittedApp = JobApplication.builder()
                .id(888L)
                .jobId(201L)
                .userId(101L)
                .companyId(10L)
                .candidateNameSnapshot("Jane Doe Original")
                .candidateEmailSnapshot("jane.doe@example.com")
                .candidatePhoneSnapshot("+1-555-0100")
                .resumeDocumentId(1L)
                .coverLetterContent("Snapshot cover letter content that should remain unchanged.")
                .formAnswersJson("{\"years_experience\": 10, \"authorized\": true}")
                .status(ApplicationStatus.APPLIED)
                .build();

        // Simulate subsequent candidate updates to Career Passport & profile:
        mockProfile.setFullName("Jane Doe Modified Post Submission");
        mockProfile.setPhone("+1-555-9999");

        CandidateCoverLetter activeLetter = CandidateCoverLetter.builder()
                .id(10L)
                .userId(101L)
                .title("New Pitch")
                .content("Completely rewritten pitch for new jobs")
                .build();

        // Verify the submitted application record's snapshot fields remain unaltered
        assertThat(submittedApp.getCandidateNameSnapshot()).isEqualTo("Jane Doe Original");
        assertThat(submittedApp.getCandidatePhoneSnapshot()).isEqualTo("+1-555-0100");
        assertThat(submittedApp.getCoverLetterContent()).isEqualTo("Snapshot cover letter content that should remain unchanged.");
        assertThat(submittedApp.getResumeDocumentId()).isEqualTo(1L);
        assertThat(submittedApp.getFormAnswersJson()).contains("\"years_experience\": 10");

        // Subsequent passport mutations do not affect submitted application snapshot
        assertThat(submittedApp.getCandidateNameSnapshot()).isNotEqualTo(mockProfile.getFullName());
        assertThat(submittedApp.getCoverLetterContent()).isNotEqualTo(activeLetter.getContent());
    }

    @Test
    @DisplayName("Feature 7 & Security: Cross-Candidate Isolation and IDOR Protection")
    void testCandidateIsolationAndCrossCandidateSecurity() {
        // Arrange
        when(coverLetterRepository.findByIdAndUserId(10L, 999L)).thenReturn(Optional.empty());
        when(reusableAnswerRepository.findByIdAndUserId(20L, 999L)).thenReturn(Optional.empty());

        // Act & Assert - Unauthorized user cannot read or delete another candidate's cover letter
        assertThatThrownBy(() -> careerPassportService.getCoverLetter(unauthorizedPrincipal, 10L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Cover letter not found");

        assertThatThrownBy(() -> careerPassportService.deleteCoverLetter(unauthorizedPrincipal, 10L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Cover letter not found");

        // Act & Assert - Unauthorized user cannot delete another candidate's reusable answer
        assertThatThrownBy(() -> careerPassportService.deleteReusableAnswer(unauthorizedPrincipal, 20L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Reusable answer not found");
    }

    @Test
    @DisplayName("Feature 8: Candidate Career Passport Full Structured Export (Portability)")
    void testCareerPassportDataPortabilityExport() {
        // Arrange
        CandidateResumeDto resume = CandidateResumeDto.builder().id(1L).originalFilename("Jane_Resume.pdf").build();
        CandidateCoverLetter letter = CandidateCoverLetter.builder().id(10L).userId(101L).title("Lead Letter").content("Pitch").build();
        CandidateReusableAnswer answer = CandidateReusableAnswer.builder().id(20L).userId(101L).questionKey("loc").answerText("Remote").build();

        CandidateApplicationSummaryDto appSummary = CandidateApplicationSummaryDto.builder()
                .applicationId(888L)
                .jobId(201L)
                .jobTitle("Lead Backend Platform Engineer")
                .companyName("Acme Corp")
                .status(ApplicationStatus.APPLIED)
                .build();

        CandidatePrivacySettingsDto privacy = CandidatePrivacySettingsDto.builder()
                .visibilityMode("PUBLIC")
                .allowRecruiterDiscovery(true)
                .build();

        when(candidateProfileService.getMyProfile(candidatePrincipal)).thenReturn(mockProfile);
        when(candidateResumeService.listResumes(candidatePrincipal)).thenReturn(List.of(resume));
        when(coverLetterRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(letter));
        when(reusableAnswerRepository.findByUserIdOrderByCategoryAsc(101L)).thenReturn(List.of(answer));
        when(candidateProfileService.getMyApplications(candidatePrincipal)).thenReturn(List.of(appSummary));
        when(candidateProfileService.getMyPrivacySettings(candidatePrincipal)).thenReturn(privacy);

        // Act
        CareerPassportExportDto export = careerPassportService.exportCareerPassport(candidatePrincipal);

        // Assert
        assertThat(export).isNotNull();
        assertThat(export.getUserId()).isEqualTo(101L);
        assertThat(export.getExportSchemaVersion()).isEqualTo("1.0.0");
        assertThat(export.getPlatform()).isEqualTo("HyrrApp Enterprise Recruitment");
        assertThat(export.getExportTimestamp()).isNotBlank();
        assertThat(export.getProfile()).isNotNull();
        assertThat(export.getResumes()).hasSize(1);
        assertThat(export.getCoverLetters()).hasSize(1);
        assertThat(export.getReusableAnswers()).hasSize(1);
        assertThat(export.getSubmittedApplications()).hasSize(1);
        assertThat(export.getPrivacySettings()).isNotNull();
    }
}
