package com.hyrrapp.modules.support.triage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketClassificationResponse {
    private Long id;
    private Long ticketId;
    private String ticketReference;
    private String companyId;
    private Long suggestedCategoryId;
    private String suggestedCategoryCode;
    private String suggestedCategoryName;
    private Long suggestedSubcategoryId;
    private String suggestedSubcategoryCode;
    private String suggestedSubcategoryName;
    private String suggestedPriority;
    private String suggestedUrgency;
    private String suggestedImpact;
    private BigDecimal confidenceScore;
    private String classificationMethod;
    private String rationale;
    private String evidenceExtracted;
    private String status;
    private String reviewedByUserId;
    private LocalDateTime reviewedAt;
    private String reviewNotes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

