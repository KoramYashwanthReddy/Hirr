package com.hyrrapp.common.sso.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoInitiateResponse {
    private String authorizationUrl;
    private String state;
    private String nonce;
    private String corporateDomain;
    private Long companyId;
    private String idpType;
}

