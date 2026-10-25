package com.hyrrapp.modules.user.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.repository.RefreshTokenRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.onboarding.*;
import com.hyrrapp.modules.user.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class OnboardingControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private UserExperienceProfileRepository experienceProfileRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private UserJobPreferenceRepository jobPreferenceRepository;

    @Autowired
    private UserCareerGoalRepository careerGoalRepository;

    @Autowired
    private UserOnboardingProgressRepository onboardingProgressRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        onboardingProgressRepository.deleteAll();
        careerGoalRepository.deleteAll();
        jobPreferenceRepository.deleteAll();
        userSkillRepository.deleteAll();
        experienceProfileRepository.deleteAll();
        userProfileRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    private String createAndAuthenticateUser(String name, String email, String password, Role role, boolean active) {
        User user = User.builder()
                .name(name)
                .firstName("Test")
                .lastName("Candidate")
                .email(email)
                .password(passwordEncoder.encode(password))
                .role(role)
                .active(active)
                .build();
        user = userRepository.save(user);

        UserPrincipal principal = UserPrincipal.create(user);
        return jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    @Test
    @DisplayName("Should return 401 Unauthorized for onboarding endpoints when not authenticated")
    void testUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/api/users/me/onboarding"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/users/me/onboarding/about")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Complete end-to-end 5-step onboarding lifecycle and profile completion calculation")
    void testCompleteOnboardingJourney() throws Exception {
        String token = createAndAuthenticateUser("Sarah Connor", "sarah@example.com", "Secret123!", Role.USER, true);

        // 1. Initial status -> NOT_STARTED, currentStep 1
        mockMvc.perform(get("/api/users/me/onboarding")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("NOT_STARTED"))
                .andExpect(jsonPath("$.data.currentStep").value(1))
                .andExpect(jsonPath("$.data.completed").value(false));

        // 2. Save Step 1 (About You)
        SaveAboutYouRequest aboutRequest = SaveAboutYouRequest.builder()
                .firstName("Sarah")
                .lastName("Connor")
                .country("India")
                .state("Telangana")
                .city("Hyderabad")
                .currentStatus("WORKING_PROFESSIONAL")
                .headline("Cloud Security & Backend Engineer")
                .build();

        mockMvc.perform(put("/api/users/me/onboarding/about")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(aboutRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.currentStep").value(2))
                .andExpect(jsonPath("$.data.completedSteps[0]").value("ABOUT_YOU"));

        // 3. Save Step 2 (Experience)
        SaveExperienceRequest expRequest = SaveExperienceRequest.builder()
                .experienceLevel("THREE_TO_FIVE_YEARS")
                .currentJobTitle("Security Engineer")
                .currentCompany("CyberGuard Systems")
                .yearsOfExperience(new BigDecimal("4.0"))
                .build();

        mockMvc.perform(put("/api/users/me/onboarding/experience")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(expRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.currentStep").value(3))
                .andExpect(jsonPath("$.data.completedSteps").isArray());

        // 4. Save Step 3 (Primary Skills)
        SaveSkillsRequest skillsRequest = SaveSkillsRequest.builder()
                .skills(List.of("Java", "Spring Boot", "Docker", "Kubernetes", "AWS"))
                .build();

        mockMvc.perform(put("/api/users/me/onboarding/skills")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(skillsRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.currentStep").value(4));

        // 5. Save Step 4 (Job Preferences)
        SaveJobPreferencesRequest jobRequest = SaveJobPreferencesRequest.builder()
                .desiredJobTitles(List.of("Cloud Engineer", "Backend Developer"))
                .jobCategory("Software Development")
                .workModes(List.of("HYBRID", "REMOTE"))
                .preferredLocations(List.of("Hyderabad", "Bangalore"))
                .employmentTypes(List.of("FULL_TIME"))
                .preferNotToSpecifySalary(true)
                .build();

        mockMvc.perform(put("/api/users/me/onboarding/job-preferences")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(jobRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.currentStep").value(5));

        // 6. Save Step 5 (Career Goals)
        SaveCareerGoalsRequest goalRequest = SaveCareerGoalsRequest.builder()
                .goals(List.of("FIND_A_BETTER_JOB", "GROW_MY_CAREER"))
                .build();

        mockMvc.perform(put("/api/users/me/onboarding/career-goals")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(goalRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.completedSteps").isArray());

        // 7. Complete Onboarding
        mockMvc.perform(post("/api/users/me/onboarding/complete")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.completed").value(true));

        // 8. Dynamic Profile Completion Calculation
        mockMvc.perform(get("/api/users/me/profile-completion")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.percentage").isNumber())
                .andExpect(jsonPath("$.data.foundationComplete").value(true))
                .andExpect(jsonPath("$.data.missingSections").isArray());
    }

    @Test
    @DisplayName("Public skills search endpoint returns matching skills")
    void testSkillsSearch() throws Exception {
        mockMvc.perform(get("/api/skills/search?query=jav"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());
    }
}
