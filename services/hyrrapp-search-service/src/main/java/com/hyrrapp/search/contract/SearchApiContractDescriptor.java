package com.hyrrapp.search.contract;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Metadata descriptor for an inventoried HUSP search API contract.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchApiContractDescriptor {
    private String method;
    private String path;
    private String version;
    private String purpose;
    private String requestDto;
    private String responseDto;
    private String authRequirement;
    private String tenantEnforcement;
    private List<String> supportedParameters;
    private String status;
}

