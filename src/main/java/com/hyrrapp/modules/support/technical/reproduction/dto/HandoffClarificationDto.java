package com.hyrrapp.modules.support.technical.reproduction.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HandoffClarificationDto {
    private String clarificationId;
    private String handoffId;
    private String question;
    private String requestedById;
    private String requestedByName;
    private LocalDateTime requestedAt;
    private String response;
    private String respondedById;
    private String respondedByName;
    private LocalDateTime respondedAt;
    private String attachedEvidenceId;
    private String status;
}

