package com.hyrrapp.modules.billing.dto.invoice;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceDocumentMetricsDto {

    private long totalDocuments;
    private long documentsGenerated;
    private long documentsAwaitingGeneration;
    private long generationFailures;
    private long storageFailures;
    private long deliveryQueued;
    private long deliverySent;
    private long deliveryFailures;
    private long pendingDeliveryRetries;
    private long integrityMismatches;
}
