package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.ProposalStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProposalAuditDto {

    private Long id;
    private ProposalStatus fromStatus;
    private ProposalStatus toStatus;
    private String actorEmail;
    private String decisionRationale;
    private LocalDateTime createdAt;
}

