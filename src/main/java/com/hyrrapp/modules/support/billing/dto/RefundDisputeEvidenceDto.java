package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundDisputeEvidenceDto {
    private Long id;
    private Long disputeId;
    private Long refundRequestId;
    private String evidenceType;
    private String fileName;
    private Long fileSizeBytes;
    private String contentType;
    private String storagePath;
    private String sanitizedDescription;
    private String uploadedById;
    private String uploadedByName;
    private LocalDateTime uploadedAt;
}
