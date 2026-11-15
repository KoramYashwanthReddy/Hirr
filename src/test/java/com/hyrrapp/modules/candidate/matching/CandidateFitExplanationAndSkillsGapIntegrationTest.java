package com.hyrrapp.modules.candidate.matching;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.SkillRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class CandidateFitExplanationAndSkillsGapIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    private User candidateUser;
    private User secondCandidateUser;
    private Company company;
    private JobPosting testJob;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        company = new Company();
        company.setName("FinTech Cloud Solutions");
        company.setDomain("fintechcloud.io");
        company = companyRepository.save(company);

        // Candidate 1
        candidateUser = new User();
        candidateUser.setEmail("alex.candidate@example.com");
        candidateUser.setPassword("$2a$10$abcdefghijklmnopqrstuvwxyzABCDEF");
        candidateUser.setFirstName("Alex");
        candidateUser.setLastName("Mercer");
        candidateUser.setRole(Role.USER);
        candidateUser.setActive(true);
        candidateUser = userRepository.save(candidateUser);

        UserProfile profile = new UserProfile();
        profile.setUser(candidateUser);
        profile.setFirstName("Alex");
        profile.setLastName("Mercer");
        profile.setCountry("India");
        profile.setState("Karnataka");
        profile.setCity("Bangalore");
        profile.setCurrentStatus(com.hyrrapp.modules.user.entity.UserStatus.WORKING_PROFESSIONAL);
        profile.setHeadline("Senior Backend Engineer");
        userProfileRepository.save(profile);

        // Candidate 2
        secondCandidateUser = new User();
        secondCandidateUser.setEmail("jordan.candidate@example.com");
        secondCandidateUser.setPassword("$2a$10$abcdefghijklmnopqrstuvwxyzABCDEF");
        secondCandidateUser.setFirstName("Jordan");
        secondCandidateUser.setLastName("Lee");
        secondCandidateUser.setRole(Role.USER);
        secondCandidateUser.setActive(true);
        secondCandidateUser = userRepository.save(secondCandidateUser);

        // Add Skills for Candidate 1: Java, Spring Boot
        Skill javaSkill = skillRepository.findByNameIgnoreCase("Java")
                .orElseGet(() -> skillRepository.save(Skill.builder().name("Java").build()));
        Skill springSkill = skillRepository.findByNameIgnoreCase("Spring Boot")
                .orElseGet(() -> skillRepository.save(Skill.builder().name("Spring Boot").build()));

        UserSkill us1 = new UserSkill();
        us1.setUser(candidateUser);
        us1.setSkill(javaSkill);
        us1.setProficiencyLevel("EXPERT");
        us1.setVerifiedStatus("VERIFIED");
        userSkillRepository.save(us1);

        UserSkill us2 = new UserSkill();
        us2.setUser(candidateUser);
        us2.setSkill(springSkill);
        us2.setProficiencyLevel("PROFICIENT");
        us2.setVerifiedStatus("CANDIDATE_PROVIDED");
        userSkillRepository.save(us2);

        // Job Posting requiring Java & Docker, with AWS preferred
        testJob = jobPostingRepository.save(JobPosting.builder()
                .companyId(company.getId())
                .title("Lead Cloud Engineer")
                .location("Bangalore")
                .workMode("Hybrid")
                .employmentType("Full-time")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .requiredSkills("Java, Docker")
                .preferredSkills("AWS")
                .minExperienceYears(4)
                .maxExperienceYears(8)
                .description("Build resilient financial services.")
                .publishedAt(LocalDateTime.now().minusDays(2))
                .build());
    }

    @Test
    @DisplayName("Scenario 1: Authenticated candidate retrieves canonical job match with evidence breakdown")
    @WithMockUser(username = "alex.candidate@example.com", roles = {"USER"})
    void testCandidateJobMatchWithMatchingSkills() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/match/jobs/" + testJob.getId() + "/canonical")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.jobId").value(testJob.getId()))
                .andExpect(jsonPath("$.data.scoreAvailable").value(true))
                .andExpect(jsonPath("$.data.matchedRequiredSkills", hasItem(org.hamcrest.Matchers.equalToIgnoringCase("java"))))
                .andExpect(jsonPath("$.data.missingRequiredSkills", hasItem(org.hamcrest.Matchers.equalToIgnoringCase("docker"))))
                .andExpect(jsonPath("$.data.missingPreferredSkills", hasItem(org.hamcrest.Matchers.equalToIgnoringCase("aws"))))
                .andExpect(jsonPath("$.data.scoreInterpretation", notNullValue()))
                .andExpect(jsonPath("$.data.ruleVersion").value("v23.1.0"));
    }

    @Test
    @DisplayName("Scenario 2: Required skill not found is classified as not demonstrated without false deficiency claims")
    @WithMockUser(username = "alex.candidate@example.com", roles = {"USER"})
    void testRequiredSkillNotFoundStatedNonDeficiently() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/match/jobs/" + testJob.getId() + "/explanation")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.jobId").value(testJob.getId()))
                .andExpect(jsonPath("$.data.requirements", not(empty())))
                .andExpect(jsonPath("$.data.requirements[?(@.canonicalName == 'Docker')].status").value(hasItem("NOT_DEMONSTRATED")))
                .andExpect(jsonPath("$.data.requirements[?(@.canonicalName == 'Docker')].rationale").value(hasItem(containsString("not listed in your profile"))));
    }

    @Test
    @DisplayName("Scenario 4: Incomplete candidate profile returns honest unavailable state without fabricating scores")
    @WithMockUser(username = "jordan.candidate@example.com", roles = {"USER"})
    void testIncompleteCandidateProfileReturnsHonestUnavailable() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/match/jobs/" + testJob.getId() + "/canonical")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.scoreAvailable").value(false))
                .andExpect(jsonPath("$.data.matchScore").doesNotExist())
                .andExpect(jsonPath("$.data.compatibilityTier").value("INSUFFICIENT_DATA"))
                .andExpect(jsonPath("$.data.unavailableReason").value("PROFILE_INCOMPLETE"));
    }

    @Test
    @DisplayName("Scenario 10: Candidate cannot access another candidate's private matching explanation")
    @WithMockUser(username = "alex.candidate@example.com", roles = {"USER"})
    void testCandidateCannotAccessAnotherCandidatesExplanation() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/match/jobs/" + testJob.getId() + "/candidates/" + secondCandidateUser.getId() + "/explanation")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Scenario 12: Public unauthenticated job details does not leak candidate private match data")
    void testPublicJobDetailsPreservesCandidatePrivacy() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/" + testJob.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(testJob.getId()))
                .andExpect(jsonPath("$.data.matchResult").doesNotExist());
    }
}

