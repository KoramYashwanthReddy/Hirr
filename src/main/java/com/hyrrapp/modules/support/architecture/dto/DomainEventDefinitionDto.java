package com.hyrrapp.modules.support.architecture.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DomainEventDefinitionDto {
    private String eventId;
    private String name;
    private String producerContext;
    private List<String> consumerContexts;
    private String businessMeaning;
    private Integer version;
    private String payloadSummary;
    private String sensitivity;
}

