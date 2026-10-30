package com.hyrrapp.modules.interview.mapper;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import org.springframework.data.domain.Page;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class InterviewMapper {

    private InterviewMapper() {
        // Utility class
    }

    public static InterviewResponse toResponse(Interview interview) {
        if (interview == null) {
            return null;
        }
        return InterviewResponse.builder()
                .id(interview.getId())
                .applicationId(interview.getApplicationId())
                .round(interview.getRound())
                .interviewType(interview.getInterviewType())
                .status(interview.getStatus())
                .scheduledAt(interview.getScheduledAt())
                .durationMinutes(interview.getDurationMinutes())
                .timezone(interview.getTimezone())
                .cancellationReason(interview.getCancellationReason())
                .location(interview.getLocation())
                .meetingLink(interview.getMeetingLink())
                .meetingMode(interview.getMeetingMode())
                .meetingProvider(interview.getMeetingProvider())
                .meetingStatus(interview.getMeetingStatus())
                .conferenceId(interview.getConferenceId())
                .dialInNumber(interview.getDialInNumber())
                .dialInPin(interview.getDialInPin())
                .meetingInstructions(interview.getMeetingInstructions())
                .providerError(interview.getProviderError())
                .interviewerName(interview.getInterviewerName())
                .interviewerEmail(interview.getInterviewerEmail())
                .notes(interview.getNotes())
                .createdAt(interview.getCreatedAt())
                .updatedAt(interview.getUpdatedAt())
                .build();
    }

    public static List<InterviewResponse> toResponseList(List<Interview> interviews) {
        if (interviews == null || interviews.isEmpty()) {
            return Collections.emptyList();
        }
        return interviews.stream()
                .map(InterviewMapper::toResponse)
                .collect(Collectors.toList());
    }

    public static PageResponse<InterviewResponse> toPageResponse(Page<Interview> page) {
        if (page == null) {
            return PageResponse.<InterviewResponse>builder()
                    .content(Collections.emptyList())
                    .page(0)
                    .size(0)
                    .totalElements(0)
                    .totalPages(0)
                    .first(true)
                    .last(true)
                    .build();
        }
        return PageResponse.of(page, InterviewMapper::toResponse);
    }
}
