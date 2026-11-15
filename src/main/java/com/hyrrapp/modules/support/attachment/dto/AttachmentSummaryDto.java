package com.hyrrapp.modules.support.attachment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AttachmentSummaryDto {
    private String ticketReference;
    private int totalCount;
    private int publicCount;
    private int internalCount;
    private long totalSizeBytes;
}

