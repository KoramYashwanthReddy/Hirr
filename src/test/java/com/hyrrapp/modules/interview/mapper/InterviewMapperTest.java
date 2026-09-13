package com.hyrrapp.modules.interview.mapper;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InterviewMapperTest {

    @Test
    @DisplayName("Should map Interview entity to InterviewResponse with all fields")
    void testToResponse() {
        LocalDateTime scheduledAt = LocalDateTime.now().plusDays(2);
        LocalDateTime now = LocalDateTime.now();

        JobApplication app = JobApplication.builder().id(50L).companyName("Netflix").build();

        Interview interview = Interview.builder()
                .id(200L)
                .application(app)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(scheduledAt)
                .durationMinutes(60)
                .location("Online")
                .meetingLink("https://meet.google.com/xyz")
                .interviewerName("Alice Smith")
                .interviewerEmail("alice.smith@netflix.com")
                .notes("System Design round")
                .createdAt(now)
                .updatedAt(now)
                .build();

        InterviewResponse response = InterviewMapper.toResponse(interview);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(200L);
        assertThat(response.getApplicationId()).isEqualTo(50L);
        assertThat(response.getRound()).isEqualTo(InterviewRound.TECHNICAL);
        assertThat(response.getInterviewType()).isEqualTo(InterviewType.VIDEO);
        assertThat(response.getStatus()).isEqualTo(InterviewStatus.SCHEDULED);
        assertThat(response.getScheduledAt()).isEqualTo(scheduledAt);
        assertThat(response.getDurationMinutes()).isEqualTo(60);
        assertThat(response.getLocation()).isEqualTo("Online");
        assertThat(response.getMeetingLink()).isEqualTo("https://meet.google.com/xyz");
        assertThat(response.getInterviewerName()).isEqualTo("Alice Smith");
        assertThat(response.getInterviewerEmail()).isEqualTo("alice.smith@netflix.com");
        assertThat(response.getNotes()).isEqualTo("System Design round");
        assertThat(response.getCreatedAt()).isEqualTo(now);
        assertThat(response.getUpdatedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("Should return null when Interview entity is null")
    void testToResponse_Null() {
        assertThat(InterviewMapper.toResponse(null)).isNull();
    }

    @Test
    @DisplayName("Should map list of Interview entities to list of InterviewResponse")
    void testToResponseList() {
        Interview i1 = Interview.builder().id(1L).round(InterviewRound.HR).build();
        Interview i2 = Interview.builder().id(2L).round(InterviewRound.TECHNICAL).build();

        List<InterviewResponse> responses = InterviewMapper.toResponseList(Arrays.asList(i1, i2));

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).getId()).isEqualTo(1L);
        assertThat(responses.get(1).getId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Should return empty list for null or empty interview list")
    void testToResponseList_EmptyOrNull() {
        assertThat(InterviewMapper.toResponseList(null)).isEmpty();
        assertThat(InterviewMapper.toResponseList(Collections.emptyList())).isEmpty();
    }

    @Test
    @DisplayName("Should map Page of Interview entities to PageResponse")
    void testToPageResponse() {
        Interview i1 = Interview.builder().id(1L).round(InterviewRound.HR).build();
        Page<Interview> page = new PageImpl<>(List.of(i1), PageRequest.of(0, 10), 1);

        PageResponse<InterviewResponse> pageResponse = InterviewMapper.toPageResponse(page);

        assertThat(pageResponse).isNotNull();
        assertThat(pageResponse.getContent()).hasSize(1);
        assertThat(pageResponse.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should return empty PageResponse when page is null")
    void testToPageResponse_Null() {
        PageResponse<InterviewResponse> pageResponse = InterviewMapper.toPageResponse(null);

        assertThat(pageResponse).isNotNull();
        assertThat(pageResponse.getContent()).isEmpty();
        assertThat(pageResponse.getTotalElements()).isEqualTo(0);
    }
}
