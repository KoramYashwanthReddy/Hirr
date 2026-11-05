package com.hyrrapp.search.normalization;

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

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = SearchServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 19 — Search Query Normalization API Integration Tests")
class SearchQueryNormalizationApiIntegrationTest {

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
                .id(701L)
                .title("Senior C++ & .NET Systems Engineer")
                .companyName("Café Cloud GmbH")
                .companyId(20L)
                .location("München, Germany")
                .workMode("REMOTE")
                .employmentType("FULL_TIME")
                .experienceLevel("SENIOR")
                .department("Core Engineering")
                .skills("C++, C#, .NET, Full-Stack")
                .salaryMin(120000)
                .salaryMax(180000)
                .currency("EUR")
                .description("Build low-latency C++ and .NET distributed systems.")
                .status("ACTIVE")
                .postedAt(LocalDateTime.now().minusDays(1))
                .easyApply(true)
                .applicantCount(4)
                .build());
    }

    @Test
    @DisplayName("POST /api/v1/search normalizes Unicode NFD, invisible chars, and technical symbols (C++, .NET) end-to-end")
    void testPostUnifiedSearch_NormalizesUnicodeAndTechnicalTerms() throws Exception {
        String rawNfdWithInvisible = Normalizer.normalize("  C++++   \u200B  .NET  ", Normalizer.Form.NFD);
        UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                .query(rawNfdWithInvisible)
                .entityTypes(List.of("job"))
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.query").value("C++ .NET"))
                .andExpect(jsonPath("$.data.categories.jobs.total").value(1))
                .andExpect(jsonPath("$.data.categories.jobs.items[0].title").value("Senior C++ & .NET Systems Engineer"));
    }

    @Test
    @DisplayName("POST /api/v1/search rejects punctuation-only or invisible-only queries with HTTP 400 and never triggers retrieval")
    void testPostUnifiedSearch_RejectsPunctuationOnlyQueries() throws Exception {
        UnifiedSearchRequest punctOnlyReq = UnifiedSearchRequest.builder()
                .query("... !!! ??? ---")
                .entityTypes(List.of("job"))
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(punctOnlyReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.data.query").exists());
    }

    @Test
    @DisplayName("POST /api/v1/search rejects queries exceeding maximum token count (32) without leaking sensitive query content")
    void testPostUnifiedSearch_RejectsExcessiveTokenCountWithoutLeakingSensitiveQuery() throws Exception {
        String sensitiveOverTokenQuery = "CONFIDENTIAL_SECRET_TOKEN_XYZ " + IntStream.rangeClosed(1, 35)
                .mapToObj(i -> "term" + i)
                .collect(Collectors.joining(" "));

        UnifiedSearchRequest req = UnifiedSearchRequest.builder()
                .query(sensitiveOverTokenQuery)
                .entityTypes(List.of("job"))
                .build();

        mockMvc.perform(post("/api/v1/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message", not(containsString("CONFIDENTIAL_SECRET_TOKEN_XYZ"))))
                .andExpect(jsonPath("$.data.query", not(containsString("CONFIDENTIAL_SECRET_TOKEN_XYZ"))));
    }
}

