package com.hyrrapp.modules.featureflag.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FeatureAuditVerifyIntegrityResponse {

    private String status; // VALID, TAMPERED, BROKEN_CHAIN, EMPTY
    private boolean valid;
    private long totalRecordsChecked;
    private Long firstCorruptedSequenceNumber;
    private String firstCorruptedEventId;
    private String details;
    private LocalDateTime verifiedAt;
    private List<String> errorMessages;
}
