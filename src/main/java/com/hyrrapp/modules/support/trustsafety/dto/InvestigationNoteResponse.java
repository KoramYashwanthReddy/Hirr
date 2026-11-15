package com.hyrrapp.modules.support.trustsafety.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvestigationNoteResponse {

    private Long id;
    private Long investigationId;
    private String investigationReference;
    private String authorId;
    private String authorName;
    private String noteType;
    private String content;
    private String confidentialityLevel;
    private Boolean isImmutable;
    private LocalDateTime createdAt;
}

