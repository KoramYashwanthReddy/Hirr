package com.hyrrapp.modules.support.trustsafety.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AddEvidenceReferenceRequest {

    private String evidenceType; // SCREENSHOT, LOG_SNIPPET, EMAIL_TRANSCRIPT, DOCUMENT, CHAT_EXPORT, EXTERNAL_LINK, OTHER

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "URI or reference is required")
    private String uriOrReference;

    private String description;

    private String hashOrFingerprint;
}

