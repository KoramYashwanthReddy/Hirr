package com.hyrrapp.modules.billing.security.protection;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RedactPreviewResponse {
    private String originalLength;
    private String redactedOutput;
    private boolean redactionOccurred;
}
