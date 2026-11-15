package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestigationNoteResponse {
    private Long id;
    private Long investigationId;
    private String authorId;
    private String authorName;
    private String authorRole;
    private String noteType;
    private String content;
    private boolean confidential;
    private LocalDateTime createdAt;
}

