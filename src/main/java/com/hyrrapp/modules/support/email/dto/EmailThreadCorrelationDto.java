package com.hyrrapp.modules.support.email.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailThreadCorrelationDto {

    private String ticketReference;
    private String rootMessageId;
    private String lastInboundMessageId;
    private String lastOutboundMessageId;
    private String tokenizedAddress;
    private List<String> messageIdHistory;
}

