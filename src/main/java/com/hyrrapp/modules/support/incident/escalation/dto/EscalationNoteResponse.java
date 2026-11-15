package com.hyrrapp.modules.support.incident.escalation.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationNoteResponse {

    private Long id;
    private Long escalationId;
    private Long complaintId;
    private String noteType;
    private Boolean isConfidential;
    private String content;
    private String authorId;
    private String authorName;
    private String authorRole;
    private LocalDateTime createdAt;
}

