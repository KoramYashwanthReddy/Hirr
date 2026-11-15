package com.hyrrapp.modules.support.omnichannel.service;

import com.hyrrapp.modules.support.omnichannel.dto.*;
import com.hyrrapp.modules.support.omnichannel.entity.OmnichannelVerifiedIdentityEntity;

import java.util.List;

public interface OmnichannelSupportContinuityService {

    OmnichannelCatalogDto getCatalog();

    List<OmnichannelChannelCapabilityDto> getChannelCapabilities();

    OmnichannelConversationViewDto getConversationContinuityView(
            String ticketReference,
            OmnichannelAuthContext auth
    );

    OmnichannelMessageDto sendOutboundMessage(
            String ticketReference,
            SendOmnichannelMessageRequest request,
            OmnichannelAuthContext auth
    );

    InboundOmnichannelWebhookResponseDto processInboundWebhook(
            InboundOmnichannelWebhookRequest request
    );

    OmnichannelMessageDto processDeliveryStatusCallback(
            OmnichannelDeliveryStatusCallbackRequest request
    );

    OmnichannelMessageDto reconcileAndRetryDelivery(
            String messageId,
            boolean providerConfirmedNotReceived,
            OmnichannelAuthContext auth
    );

    OmnichannelHandoffDto initiateChannelHandoff(
            String ticketReference,
            InitiateChannelHandoffRequest request,
            OmnichannelAuthContext auth
    );

    OmnichannelPreferenceDto getCustomerPreferences(
            Long targetUserId,
            OmnichannelAuthContext auth
    );

    OmnichannelPreferenceDto updateCustomerPreferences(
            UpdateOmnichannelPreferenceRequest request,
            OmnichannelAuthContext auth
    );

    OmnichannelVerifiedIdentityEntity registerVerifiedIdentity(
            RegisterVerifiedIdentityRequest request,
            OmnichannelAuthContext auth
    );

    OmnichannelOperationalMetricsDto getOperationalMetrics(
            OmnichannelAuthContext auth
    );

    String computeWebhookSignature(
            String providerCode,
            String webhookEventId,
            String externalMessageId,
            long timestampEpochSeconds
    );
}

