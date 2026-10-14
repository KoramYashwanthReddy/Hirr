package com.hyrrapp.modules.integration.consent.dto;

import lombok.*;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RenewConsentRequest {

    /**
     * Optional updated set of requested scopes (e.g. scope expansion or re-confirmation).
     * If omitted, previous requested scopes are preserved.
     */
    private Set<String> requestedScopes;

    /**
     * Additional validity period in days. Defaults to 365 days if null.
     */
    private Integer expiresInDays;

    /**
     * Justification or business rationale for renewal.
     */
    private String reason;
}
