package com.hyrrapp.modules.support.ticket.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketSummaryDto {
    private int totalTickets;
    private int openTickets;
    private int resolvedTickets;
    private int personalTickets;
    private int companyTickets;
    private int referenceCollisionCount;
    private Map<String, Object> referenceGenerationPolicy;
    private List<String> securityInvariants;
}

