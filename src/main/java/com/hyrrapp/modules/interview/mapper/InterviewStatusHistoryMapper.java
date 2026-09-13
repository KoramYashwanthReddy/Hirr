package com.hyrrapp.modules.interview.mapper;

import com.hyrrapp.modules.interview.dto.InterviewStatusHistoryResponse;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class InterviewStatusHistoryMapper {

    private InterviewStatusHistoryMapper() {
        // Utility class
    }

    public static InterviewStatusHistoryResponse toResponse(InterviewStatusHistory history) {
        if (history == null) {
            return null;
        }
        return InterviewStatusHistoryResponse.builder()
                .id(history.getId())
                .interviewId(history.getInterview() != null ? history.getInterview().getId() : null)
                .previousStatus(history.getPreviousStatus())
                .newStatus(history.getNewStatus())
                .changedAt(history.getChangedAt())
                .changedByEmail(history.getChangedBy() != null ? history.getChangedBy().getEmail() : null)
                .build();
    }

    public static List<InterviewStatusHistoryResponse> toResponseList(List<InterviewStatusHistory> histories) {
        if (histories == null || histories.isEmpty()) {
            return Collections.emptyList();
        }
        return histories.stream()
                .map(InterviewStatusHistoryMapper::toResponse)
                .collect(Collectors.toList());
    }
}
