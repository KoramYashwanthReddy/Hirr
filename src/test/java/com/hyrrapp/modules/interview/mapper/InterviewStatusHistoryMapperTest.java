package com.hyrrapp.modules.interview.mapper;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.interview.dto.InterviewStatusHistoryResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InterviewStatusHistoryMapperTest {

    @Test
    @DisplayName("Should map InterviewStatusHistory entity to Response DTO")
    void testToResponse() {
        LocalDateTime now = LocalDateTime.now();
        Interview interview = Interview.builder().id(20L).build();
        User user = User.builder().email("recruiter@example.com").build();

        InterviewStatusHistory history = InterviewStatusHistory.builder()
                .id(501L)
                .interview(interview)
                .previousStatus(InterviewStatus.SCHEDULED)
                .newStatus(InterviewStatus.COMPLETED)
                .changedAt(now)
                .changedBy(user)
                .build();

        InterviewStatusHistoryResponse response = InterviewStatusHistoryMapper.toResponse(history);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(501L);
        assertThat(response.getInterviewId()).isEqualTo(20L);
        assertThat(response.getPreviousStatus()).isEqualTo(InterviewStatus.SCHEDULED);
        assertThat(response.getNewStatus()).isEqualTo(InterviewStatus.COMPLETED);
        assertThat(response.getChangedAt()).isEqualTo(now);
        assertThat(response.getChangedByEmail()).isEqualTo("recruiter@example.com");
    }

    @Test
    @DisplayName("Should return null when InterviewStatusHistory is null")
    void testToResponse_Null() {
        assertThat(InterviewStatusHistoryMapper.toResponse(null)).isNull();
    }

    @Test
    @DisplayName("Should map list of InterviewStatusHistory entities")
    void testToResponseList() {
        InterviewStatusHistory h1 = InterviewStatusHistory.builder().id(1L).build();
        InterviewStatusHistory h2 = InterviewStatusHistory.builder().id(2L).build();

        List<InterviewStatusHistoryResponse> responses = InterviewStatusHistoryMapper.toResponseList(Arrays.asList(h1, h2));

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).getId()).isEqualTo(1L);
        assertThat(responses.get(1).getId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Should return empty list for null or empty history list")
    void testToResponseList_EmptyOrNull() {
        assertThat(InterviewStatusHistoryMapper.toResponseList(null)).isEmpty();
        assertThat(InterviewStatusHistoryMapper.toResponseList(Collections.emptyList())).isEmpty();
    }
}
