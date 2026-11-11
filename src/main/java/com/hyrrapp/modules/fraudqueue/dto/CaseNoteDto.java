package com.hyrrapp.modules.fraudqueue.dto;

import com.hyrrapp.modules.fraudqueue.model.NoteType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CaseNoteDto {
    private Long id;
    private Long caseId;
    private Long authorUserId;
    private String authorEmail;
    private NoteType noteType;
    private String content;
    private String structuredFindingsJson;
    private LocalDateTime createdAt;
}

