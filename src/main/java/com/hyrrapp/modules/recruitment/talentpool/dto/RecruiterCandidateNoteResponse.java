package com.hyrrapp.modules.recruitment.talentpool.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterCandidateNoteResponse {

    private Long id;
    private Long candidateUserId;
    private Long poolId;
    private Long authorUserId;
    private String authorName;
    private String noteContent;
    private String visibility;
    private LocalDateTime createdAt;
    private boolean canEdit;
}

