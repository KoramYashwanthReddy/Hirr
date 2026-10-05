package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationAuditEventResponse {

    private Long id;
    private String actorEmail;
    private String action;
    private String stage;
    private String details;
    private LocalDateTime createdAt;
}
