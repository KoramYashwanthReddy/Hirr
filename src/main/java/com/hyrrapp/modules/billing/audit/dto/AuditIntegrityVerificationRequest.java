package com.hyrrapp.modules.billing.audit.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditIntegrityVerificationRequest {

    @Builder.Default
    private String partitionKey = "GLOBAL";

    @Builder.Default
    private Long maxRecords = 500L;
}
