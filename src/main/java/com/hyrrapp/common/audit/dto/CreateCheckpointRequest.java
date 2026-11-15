package com.hyrrapp.common.audit.dto;

import com.hyrrapp.common.audit.entity.AuditIntegrityCheckpointEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCheckpointRequest {
    @Builder.Default
    private String partitionKey = "GLOBAL";
    private String notes;
}

