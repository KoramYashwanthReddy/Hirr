package com.hyrrapp.modules.support.integration.dto;

import com.hyrrapp.modules.support.integration.contract.EventEnvelopeDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PreviewEventResponse {
    private EventEnvelopeDto envelope;
    private String rawJsonPayload;
    private String simulatedSignatureHeader;
    private long timestampSeconds;
}

