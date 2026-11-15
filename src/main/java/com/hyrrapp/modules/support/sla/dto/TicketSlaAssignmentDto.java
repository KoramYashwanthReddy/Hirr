package com.hyrrapp.modules.support.sla.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketSlaAssignmentDto {

    private String id;
    private String ticketReference;
    private String policyId;
    private int policyVersion;
    private String policyName;
    private Instant resolvedAt;
    private SlaResolutionOutcome outcome;
    private String resolutionRationale;

    @Builder.Default
    private List<SlaCommitmentDto> commitments = new ArrayList<>();
}

