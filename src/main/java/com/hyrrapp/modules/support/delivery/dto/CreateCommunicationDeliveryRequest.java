package com.hyrrapp.modules.support.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCommunicationDeliveryRequest {

    private String communicationId;
    private String channel;
    private String ticketReference;
    private String recipient;
    private String providerIdempotencyKey;
    private String tenantId;
    private String correlationId;
}

