package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingCaseResponse {
    private Long id;
    private String caseId;
    private String caseReference;
    private String ticketReference;
    private String category;
    private String title;
    private String summary;
    private Long userId;
    private String userEmail;
    private String userName;
    private Long companyId;
    private String companyName;
    private Long subscriptionId;
    private String subscriptionReference;
    private Long invoiceId;
    private String invoiceNumber;
    private Long transactionId;
    private String transactionNo;
    private String status;
    private String priority;
    private String severity;
    private String assignedSpecialistId;
    private String assignedSpecialistName;
    private String assignedTeamId;
    private String assignedTeamName;
    private String resolutionOutcome;
    private String resolutionNotes;
    private String resolvedById;
    private String resolvedByName;
    private LocalDateTime resolvedAt;
    private String escalationReason;
    private String escalatedToTeam;
    private LocalDateTime escalatedAt;
    private LocalDateTime lastActivityAt;
    private LocalDateTime slaDueAt;
    private String createdById;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Derived counts
    private long investigationCount;
    private long refundInquiryCount;
    private long escalationCount;
    private long internalNoteCount;
    private long communicationCount;
}

