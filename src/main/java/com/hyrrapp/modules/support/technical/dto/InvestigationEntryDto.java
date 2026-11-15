package com.hyrrapp.modules.support.technical.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestigationEntryDto {

    private Long id;
    private String entryId;
    private String caseId;
    private String entryType;
    private String summary;
    private String details;
    private String visibility;
    private String authorId;
    private String authorName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

