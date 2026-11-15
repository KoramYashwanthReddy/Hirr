package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundDisputeNoteDto {
    private Long id;
    private Long disputeId;
    private Long refundRequestId;
    private String authorId;
    private String authorName;
    private String authorRole;
    private String noteType;
    private String content;
    private Boolean customerVisible;
    private LocalDateTime createdAt;
}
