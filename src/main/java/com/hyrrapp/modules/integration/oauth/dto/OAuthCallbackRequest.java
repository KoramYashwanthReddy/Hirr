package com.hyrrapp.modules.integration.oauth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OAuthCallbackRequest {

    private String state;
    private String code;
    private String error;
    private String errorDescription;
}
