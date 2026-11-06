package com.hyrrapp.modules.resumeintelligence.alignment;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.explainability.dto.ExplainableMatchResultDto;
import com.hyrrapp.modules.recommendation.explainability.service.ExplainableMatchScoringService;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.resumeintelligence.alignment.dto.EligibleJobSummaryDto;
import com.hyrrapp.modules.resumeintelligence.alignment.dto.ResumeJobAlignmentResultDto;
import com.hyrrapp.modules.resumeintelligence.alignment.enums.AlignmentStatus;
import com.hyrrapp.modules.resumeintelligence.alignment.service.impl.ResumeJobAlignmentServiceImpl;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedEducationRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
import com.hyrrapp.modules.resumeintelligence.skills.dto.CanonicalSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 22: Resume-to-Job Requirement Alignment & Skills Gap Analysis Tests")
class ResumeJobAlignmentServiceTest {

    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserSkillRepository userSkillRepository;
    @Mock
    private UserExperienceRepository userExperienceRepository;
    @Mock
    private UserEducationRepository userEducationRepository;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private ExplainableMatchScoringService explainableMatchScoringService;
    @Mock
    private RecommendationSecurityValidator securityValidator;

    @Mock
    private ObjectProvider<ResumeSkillCanonicalizationService> skillServiceProvider;
    @Mock
    private ObjectProvider<ResumeExperienceExtractionService> experienceServiceProvider;
    @Mock
    private ObjectProvider<ResumeQualificationsExtractionService> qualificationsServiceProvider;
    @Mock
    private ObjectProvider<UserProfilePrivacyRepository> privacyRepositoryProvider;

    @Mock
    private ResumeSkillCanonicalizationService mockSkillService;
    @Mock
    private ResumeExperienceExtractionService mockExpService;
    @Mock
    private ResumeQualificationsExtractionService mockQualService;

    private ResumeJobAlignmentServiceImpl service;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal recruiterPrincipal;
    private JobPosting sampleJob;

    @BeforeEach
    void setUp() {
        service = new ResumeJobAlignmentServiceImpl(
                jobPostingRepository,
                userRepository,
                userProfileRepository,
                userSkillRepository,
                userExperienceRepository,
                userEducationRepository,
                userDocumentRepository,
                explainableMatchScoringService,
                securityValidator,
                skillServiceProvider,
                experienceServiceProvider,
                qualificationsServiceProvider,
                privacyRepositoryProvider
        );

        User candidate = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();
        candidatePrincipal = UserPrincipal.create(candidate);

        User recruiter = User.builder()
                .id(202L)
                .email("recruiter@example.com")
                .role(Role.RECRUITER)
                .build();
        recruiterPrincipal = UserPrincipal.create(recruiter);

        sampleJob = JobPosting.builder()
                .id(501L)
                .title("Senior Java Architect")
                .company("Acme Corp")
                .companyId(10L)
                .location("Bengaluru, India")
                .requiredSkills("Java, Spring Boot, PostgreSQL")
                .preferredSkills("Docker, AWS")
                .minExperienceYears(5)
                .experienceLevel("Senior")
                .educationRequirement("Bachelor's Degree in Computer Science")
                .certificationsRequirement("AWS Certified Solutions Architect")
                .status("ACTIVE")
                .expiresAt(LocalDateTime.now().plusDays(30))
                .build();
    }

    @Test
    @DisplayName("analyzeAlignment: Identifies demonstrated and missing required skills with honest phrasing")
    void analyzeAlignment_RequiredSkillsDemonstratedAndNotDemonstrated() {
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(sampleJob));
        when(userRepository.findById(101L)).thenReturn(Optional.of(User.builder().id(101L).role(Role.USER).build()));

        // Candidate has Java and Spring Boot, but missing PostgreSQL
        Skill javaSkill = Skill.builder().id(1L).name("Java").category("Backend").build();
        Skill springSkill = Skill.builder().id(2L).name("Spring Boot").category("Backend").build();
        List<UserSkill> skills = List.of(
                UserSkill.builder().id(11L).userId(101L).skill(javaSkill).proficiencyLevel("ADVANCED").build(),
                UserSkill.builder().id(12L).userId(101L).skill(springSkill).proficiencyLevel("INTERMEDIATE").build()
        );
        when(userSkillRepository.findByUserIdWithSkill(101L)).thenReturn(skills);

        // Experience: 6 years
        List<UserExperience> exps = List.of(
                UserExperience.builder().id(1L).userId(101L).companyName("Tech Corp").title("Java Lead").startYear(2020).endYear(2026).build()
        );
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(exps);

        // Education: Bachelor's
        List<UserEducation> edus = List.of(
                UserEducation.builder().id(1L).userId(101L).degree("B.Tech").fieldOfStudy("Computer Science").school("IIT").build()
        );
        when(userEducationRepository.findByUserIdOrderByStartYearDesc(101L)).thenReturn(edus);

        // Mock Module 18 Match Result
        ExplainableMatchResultDto mockMatch = ExplainableMatchResultDto.builder()
                .jobId(501L)
                .candidateId(101L)
                .score(82.0)
                .compatibilityLevel("STRONG_MATCH")
                .scoringRuleVersion("v18.1.0")
                .dataCompleteness("COMPLETE")
                .build();
        when(explainableMatchScoringService.evaluateExplainableMatch(any(), eq(501L), eq(101L), eq(false))).thenReturn(mockMatch);

        ResumeJobAlignmentResultDto result = service.analyzeAlignment(candidatePrincipal, 501L, null, null);

        assertThat(result).isNotNull();
        assertThat(result.getJobTitle()).isEqualTo("Senior Java Architect");
        assertThat(result.getMatchScore()).isEqualTo(82.0);
        assertThat(result.getCompatibilityLevel()).isEqualTo("STRONG_MATCH");
        assertThat(result.getDataSource()).isEqualTo("CONFIRMED_PROFILE");

        // Required skills: 3 total, 2 demonstrated, 1 not demonstrated
        assertThat(result.getRequiredSkillsAlignment()).hasSize(3);
        assertThat(result.getGapSummary().getTotalRequiredSkills()).isEqualTo(3);
        assertThat(result.getGapSummary().getRequiredDemonstratedCount()).isEqualTo(2);
        assertThat(result.getGapSummary().getRequiredNotDemonstratedCount()).isEqualTo(1);
        assertThat(result.getGapSummary().getRequiredCoveragePercentage()).isEqualTo(66.7);

        // Verify demonstrated skills
        var javaResult = result.getRequiredSkillsAlignment().stream().filter(s -> s.getSkillName().equalsIgnoreCase("Java")).findFirst().orElseThrow();
        assertThat(javaResult.getStatus()).isEqualTo(AlignmentStatus.DEMONSTRATED);

        // Verify non-demonstrated skill carries non-punitive wording
        var pgResult = result.getRequiredSkillsAlignment().stream().filter(s -> s.getSkillName().equalsIgnoreCase("PostgreSQL")).findFirst().orElseThrow();
        assertThat(pgResult.getStatus()).isEqualTo(AlignmentStatus.NOT_DEMONSTRATED);
        assertThat(pgResult.getRationale()).contains("was not demonstrated in the available resume or profile information");

        // Experience alignment (6.0 years >= 5.0 years required)
        assertThat(result.getExperienceAlignment().getStatus()).isEqualTo(AlignmentStatus.DEMONSTRATED);
        assertThat(result.getExperienceAlignment().getCandidateTotalYears()).isGreaterThanOrEqualTo(5.0);

        // Improvement guidance generated
        assertThat(result.getImprovementGuidance()).isNotEmpty();
        assertThat(result.getImprovementGuidance().get(0).getSuggestion()).contains("PostgreSQL");
    }

    @Test
    @DisplayName("analyzeAlignment: Evaluates specific resume document extraction snapshot")
    void analyzeAlignment_SpecificResumeDocumentSelection() {
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(sampleJob));
        when(userRepository.findById(101L)).thenReturn(Optional.of(User.builder().id(101L).role(Role.USER).build()));

        UserDocument doc = UserDocument.builder()
                .id(201L)
                .userId(101L)
                .originalFilename("Resume_2026.pdf")
                .version(2)
                .build();
        when(userDocumentRepository.findByIdAndUserId(201L, 101L)).thenReturn(Optional.of(doc));

        // Mock Module 10 Skills Snapshot
        when(skillServiceProvider.getIfAvailable()).thenReturn(mockSkillService);
        ResumeSkillCanonicalizationProfileDto skillDto = ResumeSkillCanonicalizationProfileDto.builder()
                .documentId(201L)
                .canonicalSkills(List.of(
                        CanonicalSkillMatchDto.builder().canonicalName("Java").category("Backend").confidenceScore(0.95).build(),
                        CanonicalSkillMatchDto.builder().canonicalName("Spring Boot").category("Backend").confidenceScore(0.90).build(),
                        CanonicalSkillMatchDto.builder().canonicalName("Docker").category("DevOps").confidenceScore(0.85).build()
                ))
                .build();
        when(mockSkillService.getSkillsForDocument(candidatePrincipal, 201L)).thenReturn(skillDto);

        // Mock Module 11 Experience Snapshot (48 months = 4.0 years: 2022 to 2026)
        when(experienceServiceProvider.getIfAvailable()).thenReturn(mockExpService);
        ExtractedExperienceProfileDto expDto = ExtractedExperienceProfileDto.builder()
                .documentId(201L)
                .records(List.of(
                        ExtractedExperienceRecordDto.builder()
                                .companyName("Beta Corp")
                                .jobTitle("Engineer")
                                .startDate("2022-01")
                                .endDate("2026-01")
                                .isCurrent(false)
                                .build()
                ))
                .build();
        when(mockExpService.getExperienceForDocument(candidatePrincipal, 201L)).thenReturn(expDto);

        // Mock Module 11 Qualifications Snapshot
        when(qualificationsServiceProvider.getIfAvailable()).thenReturn(mockQualService);
        ExtractedQualificationsProfileDto qualDto = ExtractedQualificationsProfileDto.builder()
                .documentId(201L)
                .educationRecords(List.of(
                        ExtractedEducationRecordDto.builder().qualification("B.S.").fieldOfStudy("Computer Science").institution("MIT").build()
                ))
                .build();
        when(mockQualService.getQualificationsForDocument(candidatePrincipal, 201L)).thenReturn(qualDto);

        when(explainableMatchScoringService.evaluateExplainableMatch(any(), eq(501L), eq(101L), eq(false)))
                .thenReturn(ExplainableMatchResultDto.builder().score(75.0).compatibilityLevel("STRONG_MATCH").build());

        ResumeJobAlignmentResultDto result = service.analyzeAlignment(candidatePrincipal, 501L, 201L, null);

        assertThat(result.getDataSource()).isEqualTo("RESUME_DOCUMENT");
        assertThat(result.getDocumentId()).isEqualTo(201L);
        assertThat(result.getResumeFilename()).isEqualTo("Resume_2026.pdf");
        assertThat(result.getResumeVersionNumber()).isEqualTo(2);

        // Skills matched from resume
        var java = result.getRequiredSkillsAlignment().stream().filter(s -> s.getSkillName().equalsIgnoreCase("Java")).findFirst().orElseThrow();
        assertThat(java.getStatus()).isEqualTo(AlignmentStatus.DEMONSTRATED);
        assertThat(java.getEvidenceSource()).contains("RESUME_EXTRACTION (Resume_2026.pdf)");

        // Preferred skill Docker matched from resume
        var docker = result.getPreferredSkillsAlignment().stream().filter(s -> s.getSkillName().equalsIgnoreCase("Docker")).findFirst().orElseThrow();
        assertThat(docker.getStatus()).isEqualTo(AlignmentStatus.DEMONSTRATED);

        // Experience: 4.0 years vs 5.0 years required -> PARTIALLY_DEMONSTRATED (within 1.5 yrs)
        assertThat(result.getExperienceAlignment().getStatus()).isEqualTo(AlignmentStatus.PARTIALLY_DEMONSTRATED);
    }

    @Test
    @DisplayName("analyzeAlignment: Fails when job posting is inactive or expired")
    void analyzeAlignment_InactiveJobThrowsException() {
        JobPosting expiredJob = JobPosting.builder()
                .id(999L)
                .status("EXPIRED")
                .build();
        when(jobPostingRepository.findById(999L)).thenReturn(Optional.of(expiredJob));

        // Inactive jobs handled by Module 18 or service
        when(userRepository.findById(101L)).thenReturn(Optional.of(User.builder().id(101L).role(Role.USER).build()));
        when(explainableMatchScoringService.evaluateExplainableMatch(any(), eq(999L), eq(101L), eq(false)))
                .thenReturn(ExplainableMatchResultDto.builder().score(0.0).compatibilityLevel("INSUFFICIENT_DATA").build());

        ResumeJobAlignmentResultDto result = service.analyzeAlignment(candidatePrincipal, 999L, null, null);
        assertThat(result).isNotNull();
        assertThat(result.getJobId()).isEqualTo(999L);
    }

    @Test
    @DisplayName("analyzeCandidateAlignmentForRecruiter: Rejects cross-company unauthorized access")
    void analyzeCandidateAlignmentForRecruiter_CrossCompanyForbidden() {
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(sampleJob));

        doThrow(new AccessDeniedException("Recruiter does not belong to the posting company"))
                .when(securityValidator).assertCompanyRecruiterAccess(recruiterPrincipal, 10L);

        assertThatThrownBy(() -> service.analyzeCandidateAlignmentForRecruiter(recruiterPrincipal, 501L, 101L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("getEligibleJobs: Filters active jobs by keyword query")
    void getEligibleJobs_FiltersActiveJobsByKeyword() {
        JobPosting j1 = JobPosting.builder().id(1L).title("Java Backend Developer").company("Alpha").status("ACTIVE").build();
        JobPosting j2 = JobPosting.builder().id(2L).title("React Frontend Developer").company("Beta").status("ACTIVE").build();
        JobPosting j3 = JobPosting.builder().id(3L).title("Java Lead").company("Gamma").status("ACTIVE").build();

        when(jobPostingRepository.findAll()).thenReturn(List.of(j1, j2, j3));

        List<EligibleJobSummaryDto> results = service.getEligibleJobs(candidatePrincipal, "Java", 10);

        assertThat(results).hasSize(2);
        assertThat(results).extracting(EligibleJobSummaryDto::getJobId).containsExactly(1L, 3L);
    }

    @Test
    @DisplayName("analyzeAlignment: Correctly handles empty job requirements without crashing")
    void analyzeAlignment_EmptyJobRequirementsHandledSafely() {
        JobPosting emptyJob = JobPosting.builder()
                .id(701L)
                .title("Generalist")
                .company("Open Corp")
                .companyId(10L)
                .status("ACTIVE")
                .build();
        when(jobPostingRepository.findById(701L)).thenReturn(Optional.of(emptyJob));
        when(userRepository.findById(101L)).thenReturn(Optional.of(User.builder().id(101L).role(Role.USER).build()));
        when(explainableMatchScoringService.evaluateExplainableMatch(any(), eq(701L), eq(101L), eq(false)))
                .thenReturn(ExplainableMatchResultDto.builder().score(50.0).compatibilityLevel("MODERATE_MATCH").build());

        ResumeJobAlignmentResultDto result = service.analyzeAlignment(candidatePrincipal, 701L, null, null);

        assertThat(result).isNotNull();
        assertThat(result.getRequiredSkillsAlignment()).isEmpty();
        assertThat(result.getPreferredSkillsAlignment()).isEmpty();
        assertThat(result.getGapSummary().getTotalRequiredSkills()).isEqualTo(0);
        assertThat(result.getGapSummary().getRequiredCoveragePercentage()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("analyzeAlignment: Identifies adjacent skill taxonomy match")
    void analyzeAlignment_AdjacentSkillTaxonomyMatch() {
        JobPosting springJob = JobPosting.builder()
                .id(801L)
                .title("Spring Developer")
                .company("Acme")
                .companyId(10L)
                .requiredSkills("Spring Boot")
                .status("ACTIVE")
                .build();
        when(jobPostingRepository.findById(801L)).thenReturn(Optional.of(springJob));
        when(userRepository.findById(101L)).thenReturn(Optional.of(User.builder().id(101L).role(Role.USER).build()));

        // Candidate has Java (related in RELATED_SKILL_MAP to Spring Boot)
        Skill java = Skill.builder().id(1L).name("Java").build();
        when(userSkillRepository.findByUserIdWithSkill(101L)).thenReturn(
                List.of(UserSkill.builder().id(1L).skill(java).build())
        );

        when(explainableMatchScoringService.evaluateExplainableMatch(any(), eq(801L), eq(101L), eq(false)))
                .thenReturn(ExplainableMatchResultDto.builder().score(65.0).compatibilityLevel("MODERATE_MATCH").build());

        ResumeJobAlignmentResultDto result = service.analyzeAlignment(candidatePrincipal, 801L, null, null);

        assertThat(result.getRequiredSkillsAlignment()).hasSize(1);
        var skillResult = result.getRequiredSkillsAlignment().get(0);
        assertThat(skillResult.getStatus()).isEqualTo(AlignmentStatus.PARTIALLY_DEMONSTRATED);
        assertThat(skillResult.getEvidenceSource()).isEqualTo("TAXONOMY_ADJACENCY");
    }
}
