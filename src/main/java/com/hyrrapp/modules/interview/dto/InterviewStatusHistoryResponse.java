package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewStatusHistory;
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
public class InterviewStatusHistoryResponse {

    private Long id;
    private Long interviewId;
    private InterviewStatus previousStatus;
    private InterviewStatus newStatus;
    private LocalDateTime changedAt;
    private String reason;
    private String changedByEmail;

    public static InterviewStatusHistoryResponse fromEntity(InterviewStatusHistory history) {
        if (history == null) {
            return null;
        }
        return InterviewStatusHistoryResponse.builder()
                .id(history.getId())
                .interviewId(history.getInterview() != null ? history.getInterview().getId() : null)
                .previousStatus(history.getPreviousStatus())
                .newStatus(history.getNewStatus())
                .changedAt(history.getChangedAt())
                .reason(history.getReason())
                .changedByEmail(history.getChangedBy() != null ? history.getChangedBy().getEmail() : null)
                .build();
    }
}
