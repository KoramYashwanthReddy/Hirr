package com.hyrrapp.common.api;

import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ApiDtoSerializationTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("Should serialize ApiResponse with UserResponse correctly")
    void testUserResponseSerialization() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 9, 2, 14, 30, 0);
        UserResponse user = UserResponse.builder()
                .id(1L)
                .name("Alice")
                .firstName("Alice")
                .lastName("Smith")
                .email("alice@example.com")
                .role(Role.USER)
                .active(true)
                .createdAt(now)
                .updatedAt(now)
                .build();

        ApiResponse<UserResponse> response = ApiResponse.success("User fetched", user);
        String json = objectMapper.writeValueAsString(response);
        JsonNode node = objectMapper.readTree(json);

        assertThat(node.get("success").asBoolean()).isTrue();
        assertThat(node.get("message").asText()).isEqualTo("User fetched");
        assertThat(node.get("data").get("id").asLong()).isEqualTo(1L);
        assertThat(node.get("data").get("role").asText()).isEqualTo("USER");
        assertThat(node.get("data").get("email").asText()).isEqualTo("alice@example.com");
    }

    @Test
    @DisplayName("Should serialize JobApplicationResponse with BigDecimal salary and LocalDate")
    void testJobApplicationResponseSerialization() throws Exception {
        LocalDate date = LocalDate.of(2026, 8, 15);
        JobApplicationResponse app = JobApplicationResponse.builder()
                .id(100L)
                .companyName("Microsoft")
                .jobTitle("Senior Architect")
                .salary(new BigDecimal("1850000.50"))
                .appliedDate(date)
                .employmentType(EmploymentType.FULL_TIME)
                .status(ApplicationStatus.INTERVIEW)
                .build();

        ApiResponse<JobApplicationResponse> response = ApiResponse.success(app);
        String json = objectMapper.writeValueAsString(response);
        JsonNode node = objectMapper.readTree(json);

        assertThat(node.get("data").get("salary").asDouble()).isEqualTo(1850000.50);
        assertThat(node.get("data").get("employmentType").asText()).isEqualTo("FULL_TIME");
        assertThat(node.get("data").get("status").asText()).isEqualTo("INTERVIEW");
    }

    @Test
    @DisplayName("Should serialize InterviewResponse with enums and dates")
    void testInterviewResponseSerialization() throws Exception {
        LocalDateTime scheduled = LocalDateTime.of(2026, 9, 10, 10, 0, 0);
        InterviewResponse interview = InterviewResponse.builder()
                .id(25L)
                .applicationId(100L)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(scheduled)
                .durationMinutes(45)
                .build();

        ApiResponse<InterviewResponse> response = ApiResponse.success(interview);
        String json = objectMapper.writeValueAsString(response);
        JsonNode node = objectMapper.readTree(json);

        assertThat(node.get("data").get("round").asText()).isEqualTo("TECHNICAL");
        assertThat(node.get("data").get("interviewType").asText()).isEqualTo("VIDEO");
        assertThat(node.get("data").get("status").asText()).isEqualTo("SCHEDULED");
        assertThat(node.get("data").get("durationMinutes").asInt()).isEqualTo(45);
    }

    @Test
    @DisplayName("Should serialize PageResponse with pagination metadata")
    void testPageResponseSerialization() throws Exception {
        PageResponse<String> page = PageResponse.<String>builder()
                .content(List.of("alpha", "beta"))
                .page(0)
                .size(10)
                .totalElements(2)
                .totalPages(1)
                .first(true)
                .last(true)
                .build();

        ApiResponse<PageResponse<String>> response = ApiResponse.success(page);
        String json = objectMapper.writeValueAsString(response);
        JsonNode node = objectMapper.readTree(json);

        assertThat(node.get("data").get("content").isArray()).isTrue();
        assertThat(node.get("data").get("content").size()).isEqualTo(2);
        assertThat(node.get("data").get("totalElements").asLong()).isEqualTo(2L);
        assertThat(node.get("data").get("totalPages").asInt()).isEqualTo(1);
    }
}
