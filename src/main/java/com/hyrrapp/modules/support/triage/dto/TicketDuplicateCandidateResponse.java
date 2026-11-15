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
public class TicketDuplicateCandidateResponse {
    private Long id;
    private Long sourceTicketId;
    private String sourceTicketReference;
    private Long candidateTicketId;
    private String candidateTicketReference;
    private String candidateSubject;
    private String candidateStatus;
    private String companyId;
    private BigDecimal similarityScore;
    private String matchType; // STRONG_DUPLICATE, POSSIBLE_RELATED, WEAK_MATCH
    private String similarityFactors;
    private String matchRationale;
    private String status; // DETECTED, CONFIRMED_DUPLICATE, NOT_DUPLICATE, DISMISSED
    private String reviewedByUserId;
    private LocalDateTime reviewedAt;
    private String reviewNotes;
    private LocalDateTime createdAt;
}

