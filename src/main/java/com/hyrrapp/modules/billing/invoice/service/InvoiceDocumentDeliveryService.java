package com.hyrrapp.modules.billing.invoice.service;

import com.hyrrapp.modules.billing.dto.invoice.InvoiceDeliveryResponseDto;
import com.hyrrapp.modules.billing.dto.invoice.InvoiceResendRequestDto;
import com.hyrrapp.modules.billing.entity.InvoiceDeliveryEntity;
import com.hyrrapp.modules.billing.entity.InvoiceDeliveryTriggerType;
import com.hyrrapp.modules.billing.entity.InvoiceDocumentEntity;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;

import java.util.List;
import java.util.Map;

public interface InvoiceDocumentDeliveryService {

    /**
     * Queues an invoice delivery operation with business event idempotency.
     */
    InvoiceDeliveryEntity queueInvoiceDelivery(
            InvoiceEntity invoice,
            InvoiceDocumentEntity document,
            InvoiceDeliveryTriggerType triggerType,
            String actorEmail
    );

    /**
     * Processes a single delivery attempt for the given delivery record.
     */
    InvoiceDeliveryEntity processDeliveryAttempt(Long deliveryId);

    /**
     * Handles manual resend requests with rate limiting and audit logging.
     */
    InvoiceDeliveryResponseDto resendInvoice(Long invoiceId, InvoiceResendRequestDto request, String actorEmail, boolean isSuperAdmin);

    /**
     * Sweeps and executes pending delivery retries across all invoices.
     */
    Map<String, Object> processPendingRetries();

    /**
     * Retrieves delivery history for a given invoice.
     */
    List<InvoiceDeliveryResponseDto> getDeliveryHistory(Long invoiceId);

    /**
     * Retrieves the latest delivery response for a given invoice.
     */
    InvoiceDeliveryResponseDto getLatestDelivery(Long invoiceId);
}
