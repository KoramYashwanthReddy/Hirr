package com.hyrrapp.modules.billing.contract.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContractApprovalRecordDto {
    private Long id;
    private Long contractId;
    private Long versionId;
    private String action;
    private Long actorId;
    private String actorEmail;
    private String decision;
    private String comments;
    private LocalDateTime createdAt;
}
