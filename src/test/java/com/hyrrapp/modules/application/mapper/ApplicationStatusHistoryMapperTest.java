package com.hyrrapp.modules.application.mapper;

import com.hyrrapp.modules.application.dto.ApplicationStatusHistoryResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.auth.entity.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationStatusHistoryMapperTest {

    @Test
    @DisplayName("Should map ApplicationStatusHistory entity to Response DTO")
    void testToResponse() {
        LocalDateTime now = LocalDateTime.now();
        JobApplication app = JobApplication.builder().id(10L).build();
        User user = User.builder().email("admin@example.com").build();

        ApplicationStatusHistory history = ApplicationStatusHistory.builder()
                .id(1001L)
                .application(app)
                .previousStatus(ApplicationStatus.APPLIED)
                .newStatus(ApplicationStatus.INTERVIEW)
                .changedAt(now)
                .changedBy(user)
                .build();

        ApplicationStatusHistoryResponse response = ApplicationStatusHistoryMapper.toResponse(history);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1001L);
        assertThat(response.getApplicationId()).isEqualTo(10L);
        assertThat(response.getPreviousStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(response.getNewStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
        assertThat(response.getChangedAt()).isEqualTo(now);
        assertThat(response.getChangedByEmail()).isEqualTo("admin@example.com");
    }

    @Test
    @DisplayName("Should return null when ApplicationStatusHistory is null")
    void testToResponse_Null() {
        assertThat(ApplicationStatusHistoryMapper.toResponse(null)).isNull();
    }

    @Test
    @DisplayName("Should map list of ApplicationStatusHistory entities")
    void testToResponseList() {
        ApplicationStatusHistory h1 = ApplicationStatusHistory.builder().id(1L).build();
        ApplicationStatusHistory h2 = ApplicationStatusHistory.builder().id(2L).build();

        List<ApplicationStatusHistoryResponse> responses = ApplicationStatusHistoryMapper.toResponseList(Arrays.asList(h1, h2));

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).getId()).isEqualTo(1L);
        assertThat(responses.get(1).getId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Should return empty list for null or empty history list")
    void testToResponseList_EmptyOrNull() {
        assertThat(ApplicationStatusHistoryMapper.toResponseList(null)).isEmpty();
        assertThat(ApplicationStatusHistoryMapper.toResponseList(Collections.emptyList())).isEmpty();
    }
}
