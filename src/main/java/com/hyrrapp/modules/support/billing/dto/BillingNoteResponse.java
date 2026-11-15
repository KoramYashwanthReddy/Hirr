package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingNoteResponse {
    private Long id;
    private Long caseId;
    private String authorId;
    private String authorName;
    private String authorRole;
    private String noteText;
    private Boolean isConfidential;
    private LocalDateTime createdAt;
}

