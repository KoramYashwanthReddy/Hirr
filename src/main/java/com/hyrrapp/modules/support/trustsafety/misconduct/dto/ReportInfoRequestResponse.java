package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportInfoRequestResponse {

    private Long id;
    private Long reportId;
    private String reportReference;
    private String requestedById;
    private String requestedByName;
    private String questionText;
    private Boolean isResponded;
    private String responseText;
    private LocalDateTime respondedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

