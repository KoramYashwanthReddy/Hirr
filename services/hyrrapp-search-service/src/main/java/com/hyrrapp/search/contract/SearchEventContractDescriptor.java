package com.hyrrapp.search.contract;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Metadata descriptor for an inventoried HUSP search event contract.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchEventContractDescriptor {
    private String topic;
    private String dltTopic;
    private String aggregateType;
    private List<Integer> supportedSchemaVersions;
    private List<String> requiredHeaders;
    private List<String> requiredPayloadFields;
    private List<String> optionalPayloadFields;
    private String idempotencyKey;
    private String status;
}

