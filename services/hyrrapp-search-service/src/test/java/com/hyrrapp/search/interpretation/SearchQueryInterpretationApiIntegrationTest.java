package com.hyrrapp.search.interpretation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.SearchServiceApplication;
import com.hyrrapp.search.api.UnifiedSearchRequest;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 21 — Query Interpretation, Synonyms, and Typo Recovery API Integration Tests")
class SearchQueryInterpretationApiIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSearchProjectionRepository jobRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        jobRepository.deleteAll();
        jobRepository.save(JobSearchProjection.builder()
                .id(801L)
                .title("Senior Software Engineer")
                .companyName("Hirr Cloud Systems")
                .companyId(31L)
                .location("Bengaluru, India")
                .workMode("HYBRID")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .department("Platform Engineering")
                .skills("Java, Kubernetes, OpenSearch, PostgreSQL")
                .salaryMin(2500000)
                .salaryMax(4000000)
                .currency("INR")
                .description("Design resilient cloud-native search platforms on Kubernetes and OpenSearch.")
                .status("ACTIVE")
                .postedAt(LocalDateTime.now().minusDays(1))
                .easyApply(true)
                .applicantCount(9)
                .build());
    }

    @Test
    @DisplayName("POST /api/v1/search matches 'Senior Software Engineer' when caller searches 'Software Developer' via governed synonym expansion while preserving original query in response")
    void testPostUnifiedSearch_SynonymExpansionMatchesSoftwareEngineer() throws Exception {
        UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                .query("Software Developer")
                .entityTypes(List.of("job"))
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.query").value("Software Developer"))
                .andExpect(jsonPath("$.data.categories.jobs.total").value(1))
                .andExpect(jsonPath("$.data.categories.jobs.items[0].title").value("Senior Software Engineer"));
    }

    @Test
    @DisplayName("POST /api/v1/search recovers typo 'Kubernets' -> 'kubernetes' and matches job with Kubernetes skill while preserving original query in response")
    void testPostUnifiedSearch_TypoRecoveryMatchesKubernetesJob() throws Exception {
        UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                .query("Kubernets")
                .entityTypes(List.of("job"))
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.query").value("Kubernets"))
                .andExpect(jsonPath("$.data.categories.jobs.total").value(1))
                .andExpect(jsonPath("$.data.categories.jobs.items[0].title").value("Senior Software Engineer"));
    }
}

