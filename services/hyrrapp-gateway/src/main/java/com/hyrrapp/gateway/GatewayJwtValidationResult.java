package com.hyrrapp.gateway;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Encapsulates the outcome of JWT validation at the API Gateway edge.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GatewayJwtValidationResult {

    private boolean valid;
    private String errorCode;
    private String errorMessage;
    private GatewayUserPrincipal principal;

    public static GatewayJwtValidationResult valid(GatewayUserPrincipal principal) {
        return GatewayJwtValidationResult.builder()
                .valid(true)
                .principal(principal)
                .build();
    }

    public static GatewayJwtValidationResult invalid(String errorCode, String errorMessage) {
        return GatewayJwtValidationResult.builder()
                .valid(false)
                .errorCode(errorCode)
                .errorMessage(errorMessage)
                .build();
    }
}
