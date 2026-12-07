package com.hyrrapp.modules.interview.controller;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.service.InterviewService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminInterviewControllerTest {
    @Mock
    private InterviewService interviewService;

    @InjectMocks
    private AdminInterviewController controller;

    @Test
    void missingInterviewDoesNotReturnAnotherInterview() {
        when(interviewService.getAllInterviewsForAdmin())
                .thenReturn(List.of(InterviewResponse.builder().id(1L).build()));

        assertThatThrownBy(() -> controller.getInterviewById(2L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
