package com.hyrrapp.modules.integration.consent.dto;

import lombok.*;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveConsentRequest {

    /**
     * Optional subset of approved scopes. If null or empty, all requested scopes are granted.
     */
    private Set<String> approvedScopes;

    /**
     * Optional approval notes or operational context.
     */
    private String notes;
}
