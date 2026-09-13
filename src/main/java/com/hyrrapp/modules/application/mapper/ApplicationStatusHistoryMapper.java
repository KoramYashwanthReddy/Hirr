package com.hyrrapp.modules.application.mapper;

import com.hyrrapp.modules.application.dto.ApplicationStatusHistoryResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class ApplicationStatusHistoryMapper {

    private ApplicationStatusHistoryMapper() {
        // Utility class
    }

    public static ApplicationStatusHistoryResponse toResponse(ApplicationStatusHistory history) {
        if (history == null) {
            return null;
        }
        return ApplicationStatusHistoryResponse.builder()
                .id(history.getId())
                .applicationId(history.getApplication() != null ? history.getApplication().getId() : null)
                .previousStatus(history.getPreviousStatus())
                .newStatus(history.getNewStatus())
                .changedAt(history.getChangedAt())
                .changedByEmail(history.getChangedBy() != null ? history.getChangedBy().getEmail() : null)
                .build();
    }

    public static List<ApplicationStatusHistoryResponse> toResponseList(List<ApplicationStatusHistory> histories) {
        if (histories == null || histories.isEmpty()) {
            return Collections.emptyList();
        }
        return histories.stream()
                .map(ApplicationStatusHistoryMapper::toResponse)
                .collect(Collectors.toList());
    }
}
