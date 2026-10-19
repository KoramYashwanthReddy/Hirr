package com.hyrrapp.modules.user.dto.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivacyRequestSummaryDto {
    private String requestType; // DATA_EXPORT, ACCOUNT_DELETION, DATA_CORRECTION
    private Long requestId;
    private String status;
    private String summary;
    private String details;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}
