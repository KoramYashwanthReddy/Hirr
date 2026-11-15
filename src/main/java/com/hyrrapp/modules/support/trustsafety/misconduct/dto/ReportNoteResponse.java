package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportNoteResponse {

    private Long id;
    private Long reportId;
    private String reportReference;
    private String authorId;
    private String authorName;
    private String authorRole;
    private String noteText;
    private Boolean isConfidential;
    private LocalDateTime createdAt;
}

