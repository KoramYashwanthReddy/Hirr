package com.hyrrapp.modules.support.audit.platform.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TriggerIntegrityVerificationRequest {

    private String partitionKey; // Defaults to GLOBAL

    private Long maxRecords; // Default 500
}

