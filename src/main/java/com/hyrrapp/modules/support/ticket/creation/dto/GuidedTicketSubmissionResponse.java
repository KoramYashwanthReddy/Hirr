package com.hyrrapp.modules.support.ticket.creation.dto;

import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GuidedTicketSubmissionResponse {
    private String publicReference;
    private Long ticketId;
    private String subject;
    private String status;
    private String priority;
    private String severity;
    private String categoryName;
    private String subcategoryName;
    private String companyId;
    private boolean idempotentReplay;
    private Instant createdAt;
    private String confirmationMessage;

    public static GuidedTicketSubmissionResponse fromTicketDto(TicketDto ticket, boolean idempotentReplay) {
        return GuidedTicketSubmissionResponse.builder()
                .publicReference(ticket.getPublicReference())
                .ticketId(ticket.getId())
                .subject(ticket.getSubject())
                .status(ticket.getStatus())
                .priority(ticket.getPriority())
                .severity(ticket.getSeverity())
                .categoryName(ticket.getCategoryName())
                .subcategoryName(ticket.getSubcategoryName())
                .companyId(ticket.getCompanyId())
                .idempotentReplay(idempotentReplay)
                .createdAt(ticket.getCreatedAt())
                .confirmationMessage(idempotentReplay 
                        ? "Your support request was already received and processed with reference " + ticket.getPublicReference()
                        : "Support request created successfully with reference " + ticket.getPublicReference())
                .build();
    }
}

