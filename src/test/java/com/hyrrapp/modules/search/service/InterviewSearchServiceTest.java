package com.hyrrapp.modules.search.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.search.criteria.InterviewSearchCriteria;
import com.hyrrapp.modules.search.service.impl.InterviewSearchServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InterviewSearchServiceTest {

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private InterviewSearchServiceImpl interviewSearchService;

    private User sampleUser;
    private Interview sampleInterview;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .name("Jane Doe")
                .email("jane.doe@example.com")
                .role(Role.USER)
                .active(true)
                .build();

        JobApplication app = JobApplication.builder().id(10L).companyName("Google").build();

        sampleInterview = Interview.builder()
                .id(100L)
                .application(app)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(3))
                .durationMinutes(60)
                .build();
    }

    @Test
    @DisplayName("Should execute interview search with round and status filters")
    void testSearchInterviewsWithFilters() {
        InterviewSearchCriteria criteria = InterviewSearchCriteria.builder()
                .status(InterviewStatus.SCHEDULED)
                .round(InterviewRound.TECHNICAL)
                .page(0)
                .size(10)
                .build();

        Page<Interview> page = new PageImpl<>(List.of(sampleInterview));

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(interviewRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        PageResponse<InterviewResponse> response = interviewSearchService.searchInterviews(criteria, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getRound()).isEqualTo(InterviewRound.TECHNICAL);
    }

    @Test
    @DisplayName("Should reject invalid date range on interview search")
    void testInvalidInterviewDateRange() {
        InterviewSearchCriteria criteria = InterviewSearchCriteria.builder()
                .fromDate(LocalDate.of(2026, 9, 20))
                .toDate(LocalDate.of(2026, 9, 10))
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> interviewSearchService.searchInterviews(criteria, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("fromDate");
    }

    @Test
    @DisplayName("Should reject invalid interview sort field")
    void testInvalidInterviewSortField() {
        InterviewSearchCriteria criteria = InterviewSearchCriteria.builder()
                .sortBy("invalidField")
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> interviewSearchService.searchInterviews(criteria, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid sort field");
    }
}
