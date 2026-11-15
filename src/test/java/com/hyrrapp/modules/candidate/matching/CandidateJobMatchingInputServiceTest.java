package com.hyrrapp.modules.candidate.matching;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateCertificationDto;
import com.hyrrapp.modules.candidate.dto.CandidateEducationDto;
import com.hyrrapp.modules.candidate.dto.CandidateEmploymentDto;
import com.hyrrapp.modules.candidate.dto.CandidateProfileDto;
import com.hyrrapp.modules.candidate.dto.CandidateSkillDto;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.jobs.requirements.*;
import com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CandidateJobMatchingInputServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CandidateProfileService candidateProfileService;

    @Mock
    private JobRequirementsService jobRequirementsService;

    @Mock
    private JobTaxonomyService jobTaxonomyService;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @InjectMocks
    private CandidateJobMatchingInputServiceImpl candidateJobMatchingInputService;

    private User testUser;
    private JobPosting testJob;
    private CandidateProfileDto testProfile;
    private JobRequirementsDto testJobRequirements;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(101L);
        testUser.setEmail("candidate@example.com");

        testJob = new JobPosting();
        testJob.setId(505L);
        testJob.setTitle("Senior Java Backend Engineer");

        // Set up Profile with skills, employment, education, certifications
        testProfile = CandidateProfileDto.builder()
                .candidateId(202L)
                .userId(101L)
                .email("candidate@example.com")
                .totalYearsOfExperience(5)
                .completionPercentage(85)
                .skills(List.of(
                        CandidateSkillDto.builder().id(1L).skillName("Java").normalizedSkillName("java").build(),
                        CandidateSkillDto.builder().id(2L).skillName("Spring Boot").normalizedSkillName("spring boot").build(),
                        CandidateSkillDto.builder().id(3L).skillName("Docker").normalizedSkillName("docker").build()
                ))
                .employments(List.of(
                        // 2 years at Company A: 2021-01-01 to 2023-01-01 (~2 years)
                        CandidateEmploymentDto.builder()
                                .id(11L)
                                .companyName("Company A")
                                .jobTitle("Software Engineer")
                                .startDate(LocalDate.of(2021, 1, 1))
                                .endDate(LocalDate.of(2023, 1, 1))
                                .build(),
                        // 1 year at Company B: 2023-01-01 to 2024-01-01 (~1 year)
                        CandidateEmploymentDto.builder()
                                .id(12L)
                                .companyName("Company B")
                                .jobTitle("Senior Software Engineer")
                                .startDate(LocalDate.of(2023, 1, 1))
                                .endDate(LocalDate.of(2024, 1, 1))
                                .build()
                ))
                .educations(List.of(
                        CandidateEducationDto.builder()
                                .id(21L)
                                .degree("Bachelor of Technology in Computer Science")
                                .fieldOfStudy("Computer Science")
                                .institution("University Tech")
                                .build()
                ))
                .certifications(List.of(
                        CandidateCertificationDto.builder()
                                .id(31L)
                                .name("AWS Certified Solutions Architect")
                                .issuingOrganization("Amazon Web Services")
                                .build()
                ))
                .build();

        // Set up Job Requirements
        testJobRequirements = JobRequirementsDto.builder()
                .jobId(505L)
                .minExperienceYears(3)
                .maxExperienceYears(6)
                .experienceLevel("MID_SENIOR")
                .isFresherEligible(false)
                .requiredSkills(List.of("java", "spring boot", "postgresql"))
                .preferredSkills(List.of("docker", "kubernetes"))
                .structuredQualifications(List.of(
                        JobQualificationItemDto.builder()
                                .degree("B.Tech")
                                .level(QualificationLevel.BACHELORS)
                                .isMandatory(true)
                                .build()
                ))
                .structuredCertifications(List.of(
                        JobCertificationItemDto.builder()
                                .name("AWS Certified")
                                .isMandatory(false)
                                .build()
                ))
                .completenessStatus(RequirementCompletenessStatus.COMPLETE)
                .build();
    }

    @Test
    @DisplayName("Should build candidate matching profile correctly and calculate non-overlapping experience")
    void testBuildCandidateMatchingProfile() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(candidateProfileService.getProfileByUserId(101L)).thenReturn(testProfile);

        CandidateMatchingProfileDto profileDto = candidateJobMatchingInputService.buildCandidateMatchingProfile(101L);

        assertNotNull(profileDto);
        assertEquals(101L, profileDto.getUserId());
        assertEquals(202L, profileDto.getCandidateId());
        // 2021-01-01 to 2024-01-01 contiguous is approx 3.0 years
        assertTrue(profileDto.getTotalExperienceYears() >= 3.0 && profileDto.getTotalExperienceYears() <= 3.1);
        assertEquals("BACHELORS", profileDto.getHighestEducationLevel());
        assertTrue(profileDto.getCanonicalSkills().contains("java"));
        assertTrue(profileDto.getCanonicalSkills().contains("spring boot"));
        assertTrue(profileDto.getCanonicalSkills().contains("docker"));
        assertEquals(1, profileDto.getCertifications().size());
        assertTrue(profileDto.getCertifications().contains("AWS Certified Solutions Architect"));
        assertTrue(profileDto.getMissingProfileAttributes().isEmpty());
    }

    @Test
    @DisplayName("Should build job matching requirements correctly from canonical service")
    void testBuildJobMatchingRequirements() {
        when(jobPostingRepository.findById(505L)).thenReturn(Optional.of(testJob));
        when(jobRequirementsService.resolveRequirements(testJob)).thenReturn(testJobRequirements);
        when(jobTaxonomyService.resolveSkillAlias(anyString())).thenAnswer(inv -> inv.getArgument(0));

        JobMatchingRequirementsDto jobReqs = candidateJobMatchingInputService.buildJobMatchingRequirements(505L);

        assertNotNull(jobReqs);
        assertEquals(505L, jobReqs.getJobId());
        assertEquals(3, jobReqs.getMinExperienceYears());
        assertEquals(6, jobReqs.getMaxExperienceYears());
        assertEquals(3, jobReqs.getMandatorySkills().size());
        assertEquals(2, jobReqs.getPreferredSkills().size());
        assertEquals("BACHELORS", jobReqs.getMinimumQualificationLevel());
        assertTrue(jobReqs.getIsJobRequirementsComplete());
    }

    @Test
    @DisplayName("Should prepare matching input isolating matching vs missing mandatory and preferred skills")
    void testPrepareMatchingInput_SkillAndExperienceComparison() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(candidateProfileService.getProfileByUserId(101L)).thenReturn(testProfile);
        when(jobPostingRepository.findById(505L)).thenReturn(Optional.of(testJob));
        when(jobRequirementsService.resolveRequirements(testJob)).thenReturn(testJobRequirements);
        when(jobTaxonomyService.resolveSkillAlias(anyString())).thenAnswer(inv -> inv.getArgument(0));

        UserPrincipal principal = mock(UserPrincipal.class);
        when(principal.getId()).thenReturn(101L);

        CandidateJobMatchingInputDto inputDto = candidateJobMatchingInputService.prepareMatchingInput(principal, 505L);

        assertNotNull(inputDto);
        assertEquals(202L, inputDto.getCandidateId());
        assertEquals(505L, inputDto.getJobId());

        // Skills validation
        // Mandatory: java, spring boot (matched), postgresql (missing)
        assertTrue(inputDto.getMatchingMandatorySkills().contains("java"));
        assertTrue(inputDto.getMatchingMandatorySkills().contains("spring boot"));
        assertTrue(inputDto.getMissingMandatorySkills().contains("postgresql"));

        // Preferred: docker (matched), kubernetes (missing)
        assertTrue(inputDto.getMatchingPreferredSkills().contains("docker"));
        assertTrue(inputDto.getMissingPreferredSkills().contains("kubernetes"));

        // Experience validation: candidate has ~3.0 yrs, job min 3, max 6
        assertTrue(inputDto.getMeetsMinExperience());
        assertFalse(Boolean.TRUE.equals(inputDto.getExceedsMaxExperience()));
        assertNotNull(inputDto.getExperienceDeltaYears());

        // Education validation: candidate has Bachelors, job requires Bachelors
        assertTrue(inputDto.getMeetsEducationRequirement());

        // Certification validation
        assertTrue(inputDto.getMatchingCertifications().contains("AWS Certified"));
        assertTrue(inputDto.getMissingMandatoryCertifications().isEmpty());

        // Deterministic sufficiency
        assertTrue(inputDto.getIsSufficientForDeterministicMatching());
    }

    @Test
    @DisplayName("Should handle fresher eligible job and fresher candidate cleanly without null pointers")
    void testPrepareMatchingInput_FresherCandidateAndJob() {
        // Fresher candidate with 0 employments
        CandidateProfileDto fresherProfile = CandidateProfileDto.builder()
                .candidateId(303L)
                .userId(102L)
                .totalYearsOfExperience(0)
                .employments(Collections.emptyList())
                .skills(List.of(CandidateSkillDto.builder().skillName("python").build()))
                .educations(List.of(CandidateEducationDto.builder().degree("B.Sc").build()))
                .build();

        JobRequirementsDto fresherJobReqs = JobRequirementsDto.builder()
                .jobId(606L)
                .minExperienceYears(0)
                .isFresherEligible(true)
                .requiredSkills(List.of("python"))
                .structuredQualifications(Collections.emptyList())
                .structuredCertifications(Collections.emptyList())
                .completenessStatus(RequirementCompletenessStatus.COMPLETE)
                .build();

        User fresherUser = new User();
        fresherUser.setId(102L);

        JobPosting fresherJob = new JobPosting();
        fresherJob.setId(606L);

        when(userRepository.findById(102L)).thenReturn(Optional.of(fresherUser));
        when(candidateProfileService.getProfileByUserId(102L)).thenReturn(fresherProfile);
        when(jobPostingRepository.findById(606L)).thenReturn(Optional.of(fresherJob));
        when(jobRequirementsService.resolveRequirements(fresherJob)).thenReturn(fresherJobReqs);
        when(jobTaxonomyService.resolveSkillAlias(anyString())).thenAnswer(inv -> inv.getArgument(0));

        CandidateJobMatchingInputDto inputDto = candidateJobMatchingInputService.prepareMatchingInput(102L, 606L);

        assertNotNull(inputDto);
        assertTrue(inputDto.getCandidateProfile().getIsFresher());
        assertTrue(inputDto.getFresherEligibleMatch());
        assertTrue(inputDto.getMeetsMinExperience());
        assertEquals(0.0, inputDto.getCandidateExperienceYears());
        assertTrue(inputDto.getMatchingMandatorySkills().contains("python"));
    }

    @Test
    @DisplayName("Should detect missing critical candidate inputs and report readiness truthfully")
    void testPrepareMatchingInput_MissingCandidateInputs() {
        CandidateProfileDto sparseProfile = CandidateProfileDto.builder()
                .candidateId(404L)
                .userId(103L)
                .skills(Collections.emptyList())
                .employments(Collections.emptyList())
                .educations(Collections.emptyList())
                .build();

        User sparseUser = new User();
        sparseUser.setId(103L);

        when(userRepository.findById(103L)).thenReturn(Optional.of(sparseUser));
        when(candidateProfileService.getProfileByUserId(103L)).thenReturn(sparseProfile);
        when(jobPostingRepository.findById(505L)).thenReturn(Optional.of(testJob));
        when(jobRequirementsService.resolveRequirements(testJob)).thenReturn(testJobRequirements);
        when(jobTaxonomyService.resolveSkillAlias(anyString())).thenAnswer(inv -> inv.getArgument(0));

        CandidateJobMatchingInputDto inputDto = candidateJobMatchingInputService.prepareMatchingInput(103L, 505L);

        assertNotNull(inputDto);
        assertTrue(inputDto.getMissingInputFactors().contains("CANDIDATE_SKILLS_MISSING"));
        assertTrue(inputDto.getMissingInputFactors().contains("CANDIDATE_EXPERIENCE_MISSING"));
        assertFalse(inputDto.getIsSufficientForDeterministicMatching());
        assertTrue(inputDto.getDataReadinessSummary().contains("Missing critical input factors"));
    }

    @Test
    @DisplayName("Should enforce authentication and reject unauthenticated principal")
    void testPrepareMatchingInput_UnauthenticatedPrincipalThrows() {
        assertThrows(AccessDeniedException.class, () ->
                candidateJobMatchingInputService.prepareMatchingInput((UserPrincipal) null, 505L)
        );
    }
}
