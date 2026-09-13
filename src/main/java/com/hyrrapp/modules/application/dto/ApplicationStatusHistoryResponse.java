package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.ApplicationStatusHistory;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApplicationStatusHistoryResponse {

    private Long id;
    private Long applicationId;
    private ApplicationStatus previousStatus;
    private ApplicationStatus newStatus;
    private LocalDateTime changedAt;
    private String changedByEmail;

    public static ApplicationStatusHistoryResponse fromEntity(ApplicationStatusHistory history) {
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
}
