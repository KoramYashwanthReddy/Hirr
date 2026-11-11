package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Metadata contract specification for a registered referral API endpoint (Module 04).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralEndpointContractDto {

    private String path;
    private String method;
    private String summary;
    private String description;
    private List<String> roles;
    private String requestType;
    private String responseType;
    private List<Integer> statusCodes;
    private String moduleCode;
    private boolean isPublic;
    private boolean rateLimited;
}

