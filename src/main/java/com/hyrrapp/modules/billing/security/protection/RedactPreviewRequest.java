package com.hyrrapp.modules.billing.security.protection;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RedactPreviewRequest {
    private String rawText;
    private boolean jsonMode;
}
