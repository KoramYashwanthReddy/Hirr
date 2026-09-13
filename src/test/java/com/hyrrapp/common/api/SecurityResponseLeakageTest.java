package com.hyrrapp.common.api;

import com.hyrrapp.modules.application.dto.ApplicationStatusHistoryResponse;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.mapper.ApplicationStatusHistoryMapper;
import com.hyrrapp.modules.application.mapper.JobApplicationMapper;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.mapper.UserMapper;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.dto.InterviewStatusHistoryResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.mapper.InterviewMapper;
import com.hyrrapp.modules.interview.mapper.InterviewStatusHistoryMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityResponseLeakageTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("UserResponse JSON must NOT contain password or passwordHash")
    void testUserResponseNoPasswordLeakage() throws Exception {
        User user = User.builder()
                .id(1L)
                .name("Alice")
                .firstName("Alice")
                .lastName("Smith")
                .email("alice@example.com")
                .password("$2a$10$e8Z.0W8tW.Z.SecretHashThatMustNeverBeSerialized")
                .role(Role.USER)
                .active(true)
                .build();

        UserResponse response = UserMapper.toResponse(user);
        String json = objectMapper.writeValueAsString(response);

        assertThat(json).doesNotContain("password");
        assertThat(json).doesNotContain("SecretHash");
        assertThat(json).doesNotContain("passwordHash");
    }

    @Test
    @DisplayName("JobApplicationResponse JSON must NOT contain nested User entity or passwords")
    void testJobApplicationResponseNoEntityLeakage() throws Exception {
        User user = User.builder()
                .id(99L)
                .name("User")
                .email("user@example.com")
                .password("SECRET_PASS")
                .build();

        JobApplication app = JobApplication.builder()
                .id(1L)
                .user(user)
                .companyName("Amazon")
                .jobTitle("SDE II")
                .status(ApplicationStatus.APPLIED)
                .build();

        JobApplicationResponse response = JobApplicationMapper.toResponse(app);
        String json = objectMapper.writeValueAsString(response);

        assertThat(json).doesNotContain("SECRET_PASS");
        assertThat(json).doesNotContain("hibernateLazyInitializer");
        assertThat(json).doesNotContain("\"user\":");
    }

    @Test
    @DisplayName("InterviewResponse JSON must NOT contain nested JobApplication entity or password")
    void testInterviewResponseNoEntityLeakage() throws Exception {
        User user = User.builder().id(99L).password("SECRET_PASS").build();
        JobApplication app = JobApplication.builder().id(55L).user(user).build();

        Interview interview = Interview.builder()
                .id(300L)
                .application(app)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(1))
                .durationMinutes(45)
                .build();

        InterviewResponse response = InterviewMapper.toResponse(interview);
        String json = objectMapper.writeValueAsString(response);
        JsonNode node = objectMapper.readTree(json);

        assertThat(node.get("applicationId").asLong()).isEqualTo(55L);
        assertThat(node.has("application")).isFalse();
        assertThat(json).doesNotContain("SECRET_PASS");
        assertThat(json).doesNotContain("hibernateLazyInitializer");
    }

    @Test
    @DisplayName("Status History Responses must NOT expose password or entity internals")
    void testStatusHistoryNoEntityLeakage() throws Exception {
        User user = User.builder().id(99L).email("changer@example.com").password("SECRET_PASS").build();
        JobApplication app = JobApplication.builder().id(55L).build();
        Interview interview = Interview.builder().id(77L).build();

        ApplicationStatusHistory appHistory = ApplicationStatusHistory.builder()
                .id(1L)
                .application(app)
                .previousStatus(ApplicationStatus.APPLIED)
                .newStatus(ApplicationStatus.SCREENING)
                .changedBy(user)
                .build();

        InterviewStatusHistory intHistory = InterviewStatusHistory.builder()
                .id(2L)
                .interview(interview)
                .previousStatus(InterviewStatus.SCHEDULED)
                .newStatus(InterviewStatus.COMPLETED)
                .changedBy(user)
                .build();

        ApplicationStatusHistoryResponse appResponse = ApplicationStatusHistoryMapper.toResponse(appHistory);
        InterviewStatusHistoryResponse intResponse = InterviewStatusHistoryMapper.toResponse(intHistory);

        String appJson = objectMapper.writeValueAsString(appResponse);
        String intJson = objectMapper.writeValueAsString(intResponse);

        assertThat(appJson).doesNotContain("SECRET_PASS");
        assertThat(intJson).doesNotContain("SECRET_PASS");
        assertThat(appJson).contains("changer@example.com");
        assertThat(intJson).contains("changer@example.com");
    }
}
