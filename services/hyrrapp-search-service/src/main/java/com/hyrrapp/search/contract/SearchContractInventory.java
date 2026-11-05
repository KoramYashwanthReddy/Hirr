package com.hyrrapp.search.contract;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Aggregated inventory of all search API and event contracts across HUSP.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchContractInventory {
    private List<SearchApiContractDescriptor> apiContracts;
    private List<SearchEventContractDescriptor> eventContracts;
    private List<String> supportedApiVersions;
    private List<Integer> supportedEventSchemaVersions;
    private Instant generatedAt;
}

