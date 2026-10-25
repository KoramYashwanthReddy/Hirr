package com.hyrrapp.modules.search.controller;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class JobSearchControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    private Long testJobId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        JobPosting job = JobPosting.builder()
                .title("Staff Java Distributed Systems Architect")
                .company("Google")
                .location("Hyderabad, Remote")
                .employmentType("Full-time")
                .department("Engineering")
                .experienceLevel("Lead / Staff")
                .skills("Java, Distributed Systems, Microservices, Spring Boot, Redis")
                .status("ACTIVE")
                .applicationsCount(3)
                .createdAt(LocalDateTime.now())
                .build();

        JobPosting saved = jobPostingRepository.save(job);
        testJobId = saved.getId();
    }

    @Test
    @DisplayName("Should allow unauthenticated public candidate to search jobs via GET /api/v1/jobs/search")
    void testPublicSearch_Success() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/search")
                        .param("q", "Java")
                        .param("workplace", "Remote")
                        .param("sort", "RELEVANCE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", not(empty())))
                .andExpect(jsonPath("$.data.content[0].title", containsString("Java")));
    }

    @Test
    @DisplayName("Should return search filter summary via GET /api/v1/jobs/search/filters without authentication")
    void testGetFilterSummary_Public() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/search/filters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.workplaceCounts").isMap())
                .andExpect(jsonPath("$.data.experienceLevelCounts").isMap());
    }

    @Test
    @DisplayName("Should return autocomplete suggestions via GET /api/v1/jobs/search/suggestions")
    void testGetSuggestions_Public() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/search/suggestions")
                        .param("q", "Java")
                        .param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("Should return job details via GET /api/v1/jobs/{id}")
    void testGetJobById_Public() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/" + testJobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(testJobId))
                .andExpect(jsonPath("$.data.company").value("Google"))
                .andExpect(jsonPath("$.data.workplaceType").value("Remote"));
    }

    @Test
    @DisplayName("Should reject unauthenticated POST /api/v1/jobs/{id}/save with 401 or 403")
    void testSaveJob_Unauthenticated() throws Exception {
        mockMvc.perform(post("/api/v1/jobs/" + testJobId + "/save"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Should reject unauthenticated GET /api/v1/jobs/saved with 401 or 403")
    void testGetSavedJobs_Unauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/saved"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Should support legacy route GET /api/jobs/search/filters")
    void testLegacyFiltersRoute_Public() throws Exception {
        mockMvc.perform(get("/api/jobs/search/filters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
