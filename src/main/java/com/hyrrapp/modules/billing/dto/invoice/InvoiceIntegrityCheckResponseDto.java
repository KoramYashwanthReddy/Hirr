package com.hyrrapp.modules.billing.dto.invoice;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceIntegrityCheckResponseDto {

    private Long invoiceId;
    private String invoiceNumber;
    private Integer documentVersion;
    private String snapshotHash;
    private String storedDocumentHash;
    private boolean filePresent;
    private boolean integrityValid;
    private LocalDateTime checkedAt;
    private String details;
}
