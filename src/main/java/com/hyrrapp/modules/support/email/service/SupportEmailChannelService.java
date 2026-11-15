package com.hyrrapp.modules.support.email.service;

import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.email.dto.*;

import java.util.List;

public interface SupportEmailChannelService {

    /**
     * Ingest and process an inbound email, correlating with an existing ticket thread
     * or initializing a new support ticket. Enforces strict idempotency.
     */
    InboundEmailResultDto processInboundEmail(InboundEmailRequest request);

    /**
     * Dispatch an outbound email for a customer-visible public reply.
     * Enforces strict guard against internal staff notes (Module 34).
     */
    EmailDeliveryRecordDto dispatchOutboundTicketReply(String ticketReference, SupportMessageDto message);

    /**
     * Retrieve all email delivery attempts and statuses for a ticket.
     */
    List<EmailDeliveryRecordDto> getDeliveriesForTicket(String ticketReference);

    /**
     * Retry an eligible failed email delivery attempt.
     * Enforces role-based permissions (Quality Auditor is prohibited).
     */
    EmailDeliveryRecordDto retryEmailDelivery(String ticketReference, String deliveryId, Long callerUserId, String callerRole);

    /**
     * Process asynchronous delivery receipt or failure callback from email provider.
     */
    EmailDeliveryRecordDto updateDeliveryStatus(EmailDeliveryStatusWebhookRequest request);

    /**
     * Retrieve thread correlation details for a ticket.
     */
    EmailThreadCorrelationDto getThreadCorrelation(String ticketReference);

    /**
     * Multi-strategy thread correlation: resolves ticket reference from address tokens,
     * In-Reply-To/References headers, or subject patterns.
     */
    String correlateTicketReference(InboundEmailRequest request);

    /**
     * Check if an email has already been processed based on Message-ID or provider event ID.
     */
    boolean isDuplicate(String messageId, String providerEventId);
}

