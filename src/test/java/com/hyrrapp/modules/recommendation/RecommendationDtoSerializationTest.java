package com.hyrrapp.modules.recommendation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.recommendation.dto.*;
import com.hyrrapp.modules.recommendation.enums.ExplanationType;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.model.MatchExplanation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RecommendationDtoSerializationTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("Should serialize and deserialize JobRecommendationDto cleanly")
    void shouldSerializeAndDeserializeJobRecommendationDto() throws Exception {
        JobRecommendationDto dto = JobRecommendationDto.builder()
                .id(UUID.randomUUID().toString())
                .category(RecommendationCategory.JOBS)
                .targetId(101L)
                .jobId(101L)
                .title("Senior Backend Engineer")
                .companyId(10L)
                .companyName("Stripe")
                .location("Bengaluru, India")
                .workMode("HYBRID")
                .employmentType("FULL_TIME")
                .salaryRange("30 - 45 LPA")
                .requiredSkills(List.of("Java", "Spring Boot", "PostgreSQL", "Redis"))
                .matchedSkills(List.of("Java", "Spring Boot", "PostgreSQL"))
                .matchScore(92)
                .explanation("Matches 3/4 primary skills and your target hybrid location")
                .matchHighlights(List.of("Top 5% skill match", "High hiring velocity"))
                .isSaved(false)
                .hasApplied(false)
                .openingsCount(3)
                .recommendedAt(LocalDateTime.now())
                .trackingId(UUID.randomUUID().toString())
                .build();

        String json = objectMapper.writeValueAsString(dto);
        assertThat(json).contains("\"title\":\"Senior Backend Engineer\"");
        assertThat(json).contains("\"companyName\":\"Stripe\"");
        assertThat(json).contains("\"matchScore\":92");
        assertThat(json).contains("\"category\":\"JOBS\"");

        JobRecommendationDto read = objectMapper.readValue(json, JobRecommendationDto.class);
        assertThat(read.getJobId()).isEqualTo(101L);
        assertThat(read.getTitle()).isEqualTo("Senior Backend Engineer");
        assertThat(read.getMatchedSkills()).contains("Java", "Spring Boot");
        assertThat(read.getMatchScore()).isEqualTo(92);
    }

    @Test
    @DisplayName("CandidateRecommendationDto must respect privacy boundaries and never expose credential or security fields")
    void candidateDtoMustNotExposeCredentialsOrSensitiveFields() throws Exception {
        // Reflection check: Verify CandidateRecommendationDto does not declare password, token, or secret fields
        Field[] declaredFields = CandidateRecommendationDto.class.getDeclaredFields();
        for (Field f : declaredFields) {
            String name = f.getName().toLowerCase();
            assertThat(name).doesNotContain("password");
            assertThat(name).doesNotContain("secret");
            assertThat(name).doesNotContain("token");
            assertThat(name).doesNotContain("credential");
        }

        CandidateRecommendationDto candidate = CandidateRecommendationDto.builder()
                .id(UUID.randomUUID().toString())
                .category(RecommendationCategory.CANDIDATES)
                .targetId(501L)
                .candidateId(501L)
                .fullName("Priya Sharma")
                .headline("Cloud Architect & Distributed Systems Engineer")
                .location("Hyderabad, Telangana, India")
                .yearsOfExperience(6.5)
                .verifiedSkills(List.of("Java", "Kubernetes", "AWS", "Kafka"))
                .matchedSkills(List.of("Java", "Kubernetes", "Kafka"))
                .skillMatchScore(95)
                .matchScore(93)
                .explanation("95% skill alignment for Senior Cloud Architect requisition")
                .matchHighlights(List.of("Verified Kubernetes specialist", "Immediate availability"))
                .availabilityStatus("Immediate")
                .targetRequisitionId(202L)
                .targetRequisitionTitle("Senior Cloud Architect")
                .recommendedAt(LocalDateTime.now())
                .build();

        String json = objectMapper.writeValueAsString(candidate);
        assertThat(json).contains("\"fullName\":\"Priya Sharma\"");
        assertThat(json).contains("\"skillMatchScore\":95");
        assertThat(json).doesNotContain("password");
        assertThat(json).doesNotContain("email"); // Private contact info excluded from general recommendation card

        CandidateRecommendationDto read = objectMapper.readValue(json, CandidateRecommendationDto.class);
        assertThat(read.getCandidateId()).isEqualTo(501L);
        assertThat(read.getVerifiedSkills()).contains("Kubernetes");
    }

    @Test
    @DisplayName("Should serialize and deserialize MatchExplanation model")
    void shouldSerializeMatchExplanation() throws Exception {
        MatchExplanation explanation = MatchExplanation.builder()
                .type(ExplanationType.SKILL_MATCH)
                .summary("Candidate possesses 4 required competencies")
                .highlights(List.of("Java", "Spring Boot", "Redis", "Docker"))
                .weightPercentage(45)
                .build();

        String json = objectMapper.writeValueAsString(explanation);
        assertThat(json).contains("\"type\":\"SKILL_MATCH\"");
        assertThat(json).contains("\"weightPercentage\":45");

        MatchExplanation read = objectMapper.readValue(json, MatchExplanation.class);
        assertThat(read.getType()).isEqualTo(ExplanationType.SKILL_MATCH);
        assertThat(read.getHighlights()).hasSize(4);
    }
}
