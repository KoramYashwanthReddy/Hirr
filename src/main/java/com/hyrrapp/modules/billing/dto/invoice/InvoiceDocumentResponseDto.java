package com.hyrrapp.modules.billing.dto.invoice;

import com.hyrrapp.modules.billing.entity.InvoiceDocumentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceDocumentResponseDto {

    private Long id;
    private Long invoiceId;
    private String invoiceNumber;
    private String documentType;
    private Integer documentVersion;
    private InvoiceDocumentStatus status;
    private String storageProvider;
    private String storageReference;
    private String mimeType;
    private Long fileSize;
    private String checksumSha256;
    private LocalDateTime generatedAt;
    private String generatedBy;
    private String templateVersion;
    private String errorMessage;
    private String errorCategory;
    private String downloadUrl;
}
