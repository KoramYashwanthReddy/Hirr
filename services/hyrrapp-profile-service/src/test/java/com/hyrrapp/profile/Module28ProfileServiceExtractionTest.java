package com.hyrrapp.profile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.profile.controller.InternalProfileController;
import com.hyrrapp.profile.dto.*;
import com.hyrrapp.profile.entity.CandidateProfile;
import com.hyrrapp.profile.repository.*;
import com.hyrrapp.profile.security.ProfileJwtTokenProvider;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = ProfileServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 28 — Profile Service Extraction & Verification")
class Module28ProfileServiceExtractionTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private Environment environment;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CandidateProfileRepository profileRepository;

    @Autowired
    private ProfileExperienceRepository experienceRepository;

    @Autowired
    private ProfileEducationRepository educationRepository;

    @Autowired
    private ProfileSkillRepository skillRepository;

    @Autowired
    private ProfileJobPreferenceRepository jobPreferenceRepository;

    @Autowired
    private ProfileAuditEventRepository auditEventRepository;

    private MockMvc mockMvc;
    private SecretKey signingKey;

    private static final String TEST_SECRET = "HIRRAPP_IDENTITY_SUPER_SECRET_SIGNING_KEY_MINIMUM_256_BITS_LONG_VALUE";

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        byte[] keyBytes = TEST_SECRET.getBytes(StandardCharsets.UTF_8);
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);

        auditEventRepository.deleteAll();
        experienceRepository.deleteAll();
        educationRepository.deleteAll();
        skillRepository.deleteAll();
        jobPreferenceRepository.deleteAll();
        profileRepository.deleteAll();
    }

    private String generateToken(Long userId, String username, String role) {
        return Jwts.builder()
                .subject(username)
                .claim("userId", userId)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(signingKey)
                .compact();
    }

    // =========================================================================
    // 1. Database Safety & Configuration (AC-24, AC-06)
    // =========================================================================

    @Test
    @DisplayName("AC-24: Database host and port confirmed NOT contacting PostgreSQL port 5432")
    void testDatabaseSafetyAndPort5432NotAccessed() {
        String datasourceUrl = environment.getProperty("spring.datasource.url");
        assertThat(datasourceUrl)
                .as("Datasource URL must be configured")
                .isNotBlank();

        assertThat(datasourceUrl)
                .as("PostgreSQL port 5432 must NEVER be accessed")
                .doesNotContain("5432")
                .doesNotContain("localhost:5432");

        assertThat(datasourceUrl)
                .as("Test profile must use isolated in-memory H2 database")
                .startsWith("jdbc:h2:mem:");
    }

    @Test
    @DisplayName("AC-05: Actuator health endpoints are accessible and UP")
    void testActuatorHealthUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    // =========================================================================
    // 2. Profile Creation & Retrieval (AC-10, AC-11)
    // =========================================================================

    @Test
    @DisplayName("AC-10 & AC-11: Authenticated user can retrieve their profile with valid JWT")
    void testGetMyProfile() throws Exception {
        String token = generateToken(101L, "candidate@hirrapp.com", "ROLE_USER");

        mockMvc.perform(get("/api/profile")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value(101));
    }

    @Test
    @DisplayName("AC-10: Update header intro successfully persists and returns full profile")
    void testUpdateHeaderIntro() throws Exception {
        String token = generateToken(102L, "alex@hirrapp.com", "ROLE_USER");

        ProfileRequests.HeaderIntroRequest req = ProfileRequests.HeaderIntroRequest.builder()
                .firstName("Alex")
                .lastName("Taylor")
                .headline("Principal Distributed Systems Engineer")
                .country("India")
                .state("Karnataka")
                .city("Bengaluru")
                .build();

        mockMvc.perform(put("/api/profile/header-intro")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.firstName").value("Alex"))
                .andExpect(jsonPath("$.data.lastName").value("Taylor"))
                .andExpect(jsonPath("$.data.headline").value("Principal Distributed Systems Engineer"))
                .andExpect(jsonPath("$.data.city").value("Bengaluru"));

        CandidateProfile profile = profileRepository.findByUserId(102L).orElseThrow();
        assertThat(profile.getFirstName()).isEqualTo("Alex");
        assertThat(profile.getCity()).isEqualTo("Bengaluru");
    }

    @Test
    @DisplayName("AC-10: Update about summary and contact information")
    void testUpdateAboutAndContactInfo() throws Exception {
        String token = generateToken(103L, "dev@hirrapp.com", "ROLE_USER");

        // Init profile
        ProfileRequests.HeaderIntroRequest intro = ProfileRequests.HeaderIntroRequest.builder()
                .firstName("Dev")
                .lastName("Patel")
                .country("India")
                .state("Telangana")
                .city("Hyderabad")
                .build();
        mockMvc.perform(put("/api/profile/header-intro")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(intro)));

        // Update about
        ProfileRequests.AboutRequest about = ProfileRequests.AboutRequest.builder()
                .aboutSummary("Seasoned software architect with 10+ years experience in JVM microservices.")
                .build();

        mockMvc.perform(put("/api/profile/about")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(about)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aboutSummary").value(about.getAboutSummary()));

        // Update contact info
        ProfileRequests.ContactInfoRequest contact = ProfileRequests.ContactInfoRequest.builder()
                .phone("+919876543210")
                .address("Hitech City, Hyderabad")
                .websiteUrl("https://devpatel.io")
                .build();

        mockMvc.perform(put("/api/profile/contact-info")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(contact)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.phone").value("+919876543210"))
                .andExpect(jsonPath("$.data.websiteUrl").value("https://devpatel.io"));
    }

    // =========================================================================
    // 3. Section CRUD & Data Ownership (AC-07, AC-08, AC-10)
    // =========================================================================

    @Test
    @DisplayName("AC-07 & AC-10: Work experience CRUD operates under single-writer authority")
    void testExperienceCrud() throws Exception {
        String token = generateToken(201L, "engineer@hirrapp.com", "ROLE_USER");

        ExperienceDto exp = ExperienceDto.builder()
                .title("Senior Cloud Architect")
                .companyName("TechCorp Solutions")
                .employmentType("FULL_TIME")
                .location("Hyderabad")
                .startMonth("January")
                .startYear(2022)
                .currentlyWorking(true)
                .skills("Java, Spring Boot, Kubernetes")
                .build();

        // Create
        String responseJson = mockMvc.perform(post("/api/profile/experiences")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(exp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Senior Cloud Architect"))
                .andReturn().getResponse().getContentAsString();

        Long expId = objectMapper.readTree(responseJson).get("data").get("id").asLong();

        // Update
        exp.setTitle("Lead Cloud Architect");
        mockMvc.perform(put("/api/profile/experiences/" + expId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(exp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Lead Cloud Architect"));

        // Delete
        mockMvc.perform(delete("/api/profile/experiences/" + expId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        assertThat(experienceRepository.findById(expId)).isEmpty();
    }

    @Test
    @DisplayName("AC-12 & AC-13: Cross-user experience modification is blocked (404/403)")
    void testCrossUserExperienceModificationBlocked() throws Exception {
        String user1Token = generateToken(301L, "user1@hirrapp.com", "ROLE_USER");
        String user2Token = generateToken(302L, "user2@hirrapp.com", "ROLE_USER");

        ExperienceDto exp = ExperienceDto.builder()
                .title("Software Engineer")
                .companyName("Alpha Inc")
                .startYear(2020)
                .build();

        String responseJson = mockMvc.perform(post("/api/profile/experiences")
                        .header("Authorization", "Bearer " + user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(exp)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Long expId = objectMapper.readTree(responseJson).get("data").get("id").asLong();

        // User2 attempts to delete User1's experience
        mockMvc.perform(delete("/api/profile/experiences/" + expId)
                        .header("Authorization", "Bearer " + user2Token))
                .andExpect(status().isNotFound());

        assertThat(experienceRepository.findById(expId)).isPresent();
    }

    // =========================================================================
    // 4. Privacy & Visibility Rules (AC-12, AC-13)
    // =========================================================================

    @Test
    @DisplayName("AC-12: Private profiles cannot be viewed by other users")
    void testPrivateProfileEnforcement() throws Exception {
        String ownerToken = generateToken(401L, "private_owner@hirrapp.com", "ROLE_USER");
        String otherUserToken = generateToken(402L, "other_user@hirrapp.com", "ROLE_USER");

        // Owner creates profile with publicVisibility = false
        CandidateProfile profile = CandidateProfile.builder()
                .userId(401L)
                .firstName("Private")
                .lastName("Candidate")
                .country("India")
                .state("MH")
                .city("Mumbai")
                .publicVisibility(false)
                .build();
        profileRepository.save(profile);

        // Owner can view own profile
        mockMvc.perform(get("/api/profile/view/401")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());

        // Other user is rejected with 401 UnauthorizedException
        mockMvc.perform(get("/api/profile/view/401")
                        .header("Authorization", "Bearer " + otherUserToken))
                .andExpect(status().isUnauthorized());
    }

    // =========================================================================
    // 5. Profile Completion Calculation (AC-10)
    // =========================================================================

    @Test
    @DisplayName("AC-10: Profile completion score calculates accurately based on sections")
    void testProfileCompletionCalculation() throws Exception {
        String token = generateToken(501L, "scorer@hirrapp.com", "ROLE_USER");

        // Initial default completion
        mockMvc.perform(get("/api/profile/completion")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completionPercentage").isNumber());

        // Add intro details
        ProfileRequests.HeaderIntroRequest intro = ProfileRequests.HeaderIntroRequest.builder()
                .firstName("Score")
                .lastName("Tester")
                .country("India")
                .state("Delhi")
                .city("New Delhi")
                .build();
        mockMvc.perform(put("/api/profile/header-intro")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(intro)));

        // Add skills
        SkillDto skill = SkillDto.builder().skillName("Spring Boot").primary(true).build();
        mockMvc.perform(post("/api/profile/skills")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(skill)));

        mockMvc.perform(get("/api/profile/completion")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completionPercentage").value(35))
                .andExpect(jsonPath("$.data.completedSections").isArray());
    }

    // =========================================================================
    // 6. Internal Service Communication (AC-06, AC-11)
    // =========================================================================

    @Test
    @DisplayName("AC-06 & AC-11: S2S /internal endpoints require valid service key and approved caller")
    void testInternalServiceAccessControl() throws Exception {
        // Init profile internally
        InternalProfileController.InitProfileRequest req = new InternalProfileController.InitProfileRequest();
        req.setFirstName("Internal");
        req.setLastName("Init");
        req.setCity("Pune");

        // Missing key rejected with 403
        mockMvc.perform(post("/internal/v1/profile/users/601/init")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        // Invalid caller rejected with 403
        mockMvc.perform(post("/internal/v1/profile/users/601/init")
                        .header("X-Internal-Service-Key", "internal-service-secret-key-min-32-chars-long")
                        .header("X-Caller-Service", "evil-untrusted-service")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        // Approved caller succeeds
        mockMvc.perform(post("/internal/v1/profile/users/601/init")
                        .header("X-Internal-Service-Key", "internal-service-secret-key-min-32-chars-long")
                        .header("X-Caller-Service", "hirrapp-identity-service")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.firstName").value("Internal"));

        // Internal query succeeds
        mockMvc.perform(get("/internal/v1/profile/users/601")
                        .header("X-Internal-Service-Key", "internal-service-secret-key-min-32-chars-long")
                        .header("X-Caller-Service", "hyrrapp-jobs")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(601));
    }
}
