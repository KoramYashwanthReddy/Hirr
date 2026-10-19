package com.hyrrapp.modules.user.dto.lifecycle;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateConsentRequest {

    @NotEmpty(message = "Consent preferences list cannot be empty")
    private List<ConsentItem> preferences;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConsentItem {
        private String consentType;
        private boolean granted;
        private String policyVersion;
    }
}
