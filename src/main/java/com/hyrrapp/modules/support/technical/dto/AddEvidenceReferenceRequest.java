package com.hyrrapp.modules.support.technical.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddEvidenceReferenceRequest {

    @NotBlank(message = "Evidence type is required")
    private String evidenceType; // LOG_SNIPPET, STACK_TRACE, HTTP_PAYLOAD, REPRODUCTION_STEPS, SCREENSHOT_OR_FILE, DATABASE_QUERY_RESULT, METRIC_SNAPSHOT, EXTERNAL_URL

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    private String contentPayload;

    private String attachmentId;

    @Builder.Default
    private String visibility = "INTERNAL_ONLY";

    @Builder.Default
    private Boolean isSensitive = false;
}

