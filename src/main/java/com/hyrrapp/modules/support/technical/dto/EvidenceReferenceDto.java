package com.hyrrapp.modules.support.technical.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvidenceReferenceDto {

    private Long id;
    private String evidenceId;
    private String caseId;
    private String evidenceType;
    private String title;
    private String description;
    private String contentPayload;
    private String attachmentId;
    private String visibility;
    private Boolean isSensitive;
    private String authorId;
    private String authorName;
    private LocalDateTime createdAt;
}

