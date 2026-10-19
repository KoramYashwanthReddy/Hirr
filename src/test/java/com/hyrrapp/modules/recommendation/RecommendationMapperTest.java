package com.hyrrapp.modules.recommendation;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.recommendation.dto.*;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.mapper.RecommendationMapper;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("RecommendationMapper Contract and Mapping Tests")
class RecommendationMapperTest {

    private final RecommendationMapper mapper = new RecommendationMapper();

    @Test
    @DisplayName("Should map JobPosting to JobRecommendationDto with score clamping")
    void shouldMapJobPostingToJobRecommendationDto() {
        JobPosting job = JobPosting.builder()
                .id(101L)
                .title("Senior Cloud Architect")
                .company("Acme Global")
                .companyId(55L)
                .location("San Francisco, CA")
                .employmentType("FULL_TIME")
                .salaryRange("$160k - $210k")
                .skills("Java, Spring Boot, AWS, Docker")
                .build();

        JobRecommendationDto dto = mapper.toJobRecommendationDto(
                job,
                115, // Score > 100 clamped to 100
                "Direct match for AWS & Kubernetes",
                List.of("Direct match for AWS & Kubernetes"),
                List.of("Java", "AWS"),
                false,
                false
        );

        assertThat(dto).isNotNull();
        assertThat(dto.getCategory()).isEqualTo(RecommendationCategory.JOBS);
        assertThat(dto.getTargetId()).isEqualTo(101L);
        assertThat(dto.getJobId()).isEqualTo(101L);
        assertThat(dto.getTitle()).isEqualTo("Senior Cloud Architect");
        assertThat(dto.getCompanyName()).isEqualTo("Acme Global");
        assertThat(dto.getCompanyId()).isEqualTo(55L);
        assertThat(dto.getLocation()).isEqualTo("San Francisco, CA");
        assertThat(dto.getEmploymentType()).isEqualTo("FULL_TIME");
        assertThat(dto.getSalaryRange()).isEqualTo("$160k - $210k");
        assertThat(dto.getRequiredSkills()).contains("Java", "Spring Boot", "AWS", "Docker");
        assertThat(dto.getMatchedSkills()).contains("Java", "AWS");
        assertThat(dto.getMatchScore()).isEqualTo(100);
        assertThat(dto.getExplanation()).isEqualTo("Direct match for AWS & Kubernetes");
        assertThat(dto.getMatchHighlights()).contains("Direct match for AWS & Kubernetes");
        assertThat(dto.getIsSaved()).isFalse();
        assertThat(dto.getHasApplied()).isFalse();
    }

    @Test
    @DisplayName("Should clamp negative match score to 0")
    void shouldClampNegativeScoreToZero() {
        JobPosting job = JobPosting.builder().id(999L).title("Test").company("Corp").build();
        JobRecommendationDto dto = mapper.toJobRecommendationDto(
                job,
                -25,
                null,
                null,
                null,
                false,
                false
        );
        assertThat(dto.getMatchScore()).isEqualTo(0);
        assertThat(dto.getExplanation()).isEqualTo("Matches your profile and career preferences");
    }

    @Test
    @DisplayName("Should map User and UserProfile to CandidateRecommendationDto respecting privacy rules")
    void shouldMapCandidateRecommendationDtoPrivacySafe() {
        User user = User.builder()
                .id(301L)
                .firstName("Alex")
                .lastName("Smith")
                .email("candidate@secret.org")
                .build();

        UserProfile profile = UserProfile.builder()
                .id(601L)
                .user(user)
                .firstName("Alex")
                .lastName("Smith")
                .headline("Lead Data Scientist")
                .aboutSummary("10+ years in machine learning and distributed systems.")
                .city("Boston")
                .state("MA")
                .country("USA")
                .currentStatus(UserStatus.LOOKING_FOR_JOB)
                .profilePhotoUrl("https://cdn.example.com/photos/alex.jpg")
                .build();

        CandidateRecommendationDto dto = mapper.toCandidateRecommendationDto(
                user,
                profile,
                List.of("Python", "PyTorch", "Kubernetes"),
                List.of("Python", "PyTorch"),
                95,
                92,
                "Strong fit for Machine Learning Lead role",
                List.of("PyTorch specialist", "10+ years experience"),
                10L,
                "Senior ML Engineer Requisition"
        );

        assertThat(dto).isNotNull();
        assertThat(dto.getCategory()).isEqualTo(RecommendationCategory.CANDIDATES);
        assertThat(dto.getTargetId()).isEqualTo(301L);
        assertThat(dto.getCandidateId()).isEqualTo(301L);
        assertThat(dto.getFullName()).isEqualTo("Alex Smith");
        assertThat(dto.getHeadline()).isEqualTo("Lead Data Scientist");
        assertThat(dto.getLocation()).isEqualTo("Boston, MA, USA");
        assertThat(dto.getExperienceSummary()).isEqualTo("10+ years in machine learning and distributed systems.");
        assertThat(dto.getSkillMatchScore()).isEqualTo(95);
        assertThat(dto.getMatchScore()).isEqualTo(92);
        assertThat(dto.getTargetRequisitionId()).isEqualTo(10L);
        assertThat(dto.getTargetRequisitionTitle()).isEqualTo("Senior ML Engineer Requisition");
        // Ensure privacy: no credentials, tokens, or emails exposed
        assertThat(dto.toString()).doesNotContain("candidate@secret.org");
    }

    @Test
    @DisplayName("Should map Company entity to CompanyRecommendationDto")
    void shouldMapCompanyToCompanyRecommendationDto() {
        Company company = Company.builder()
                .id(88L)
                .name("Nova Robotics")
                .industry("Robotics & AI")
                .city("Austin")
                .state("TX")
                .country("USA")
                .logoUrl("https://cdn.example.com/logos/nova.png")
                .description("Pioneering autonomous warehouse robotics.")
                .build();

        CompanyRecommendationDto dto = mapper.toCompanyRecommendationDto(
                company,
                14L,
                88,
                "Leading enterprise in robotics hiring aggressively",
                List.of("14 open positions", "Top-tier robotics stack"),
                false,
                420L
        );

        assertThat(dto).isNotNull();
        assertThat(dto.getCategory()).isEqualTo(RecommendationCategory.COMPANIES);
        assertThat(dto.getTargetId()).isEqualTo(88L);
        assertThat(dto.getCompanyId()).isEqualTo(88L);
        assertThat(dto.getName()).isEqualTo("Nova Robotics");
        assertThat(dto.getIndustry()).isEqualTo("Robotics & AI");
        assertThat(dto.getLocation()).isEqualTo("Austin, TX, USA");
        assertThat(dto.getLogoUrl()).isEqualTo("https://cdn.example.com/logos/nova.png");
        assertThat(dto.getOpenRolesCount()).isEqualTo(14L);
        assertThat(dto.getMatchScore()).isEqualTo(88);
        assertThat(dto.getIsFollowing()).isFalse();
        assertThat(dto.getFollowerCount()).isEqualTo(420L);
    }

    @Test
    @DisplayName("Should map User and UserProfile to PeopleRecommendationDto")
    void shouldMapPeopleRecommendationDto() {
        User user = User.builder()
                .id(201L)
                .firstName("Jane")
                .lastName("Doe")
                .build();

        UserProfile profile = UserProfile.builder()
                .id(501L)
                .user(user)
                .firstName("Jane")
                .lastName("Doe")
                .headline("Staff Software Engineer at TechCorp")
                .city("Seattle")
                .state("WA")
                .country("USA")
                .currentStatus(UserStatus.LOOKING_FOR_JOB)
                .profilePhotoUrl("https://cdn.example.com/photos/jane.jpg")
                .build();

        PeopleRecommendationDto dto = mapper.toPeopleRecommendationDto(
                user,
                profile,
                List.of("Distributed Systems", "Go", "Kafka"),
                89,
                "Strong alignment in systems engineering and shared connections",
                List.of("3 mutual connections", "Shares Distributed Systems skill"),
                true,
                150L
        );

        assertThat(dto).isNotNull();
        assertThat(dto.getCategory()).isEqualTo(RecommendationCategory.PEOPLE);
        assertThat(dto.getTargetId()).isEqualTo(201L);
        assertThat(dto.getUserId()).isEqualTo(201L);
        assertThat(dto.getName()).isEqualTo("Jane Doe");
        assertThat(dto.getHeadline()).isEqualTo("Staff Software Engineer at TechCorp");
        assertThat(dto.getLocation()).isEqualTo("Seattle, WA, USA");
        assertThat(dto.getSharedSkills()).contains("Distributed Systems", "Go", "Kafka");
        assertThat(dto.getMatchScore()).isEqualTo(89);
        assertThat(dto.getIsFollowing()).isTrue();
        assertThat(dto.getFollowerCount()).isEqualTo(150L);
    }

    @Test
    @DisplayName("Should return null safely when input entity is null")
    void shouldHandleNullInputsGracefully() {
        assertThat(mapper.toJobRecommendationDto(null, 50, null, null, null, false, false)).isNull();
        assertThat(mapper.toCandidateRecommendationDto(null, null, null, null, 0, 0, null, null, null, null)).isNull();
        assertThat(mapper.toCompanyRecommendationDto(null, 0, 0, null, null, false, 0)).isNull();
        assertThat(mapper.toPeopleRecommendationDto(null, null, null, 0, null, null, false, 0)).isNull();
    }
}
