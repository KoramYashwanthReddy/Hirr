package com.hyrrapp.modules.candidate.interviewprep.dto;

import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivateNoteDto {
    private Long id;
    private Long planId;
    private Long interviewId;
    private Long applicationId;
    private String title;
    private String content;
    private Instant createdAt;
    private Instant updatedAt;
}

