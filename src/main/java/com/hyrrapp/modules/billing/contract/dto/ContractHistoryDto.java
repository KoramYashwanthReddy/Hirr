package com.hyrrapp.modules.billing.contract.dto;

import com.hyrrapp.modules.billing.contract.domain.ContractAction;
import com.hyrrapp.modules.billing.contract.domain.ContractStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContractHistoryDto {
    private Long id;
    private Long contractId;
    private Long versionId;
    private ContractAction action;
    private Long actorId;
    private String actorEmail;
    private ContractStatus previousStatus;
    private ContractStatus newStatus;
    private String reason;
    private String details;
    private LocalDateTime createdAt;
}
