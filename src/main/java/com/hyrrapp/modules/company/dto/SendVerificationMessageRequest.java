package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SendVerificationMessageRequest {

    @NotBlank(message = "Message content is required")
    @Size(min = 1, max = 4000, message = "Message content must not exceed 4000 characters")
    private String content;

    @Builder.Default
    private String messageType = "MESSAGE";

    private Long attachmentDocumentId;

    /**
     * Internal reviewer note flag. Only authorized compliance reviewers or admins can set this to true.
     * Ignored and forced to false for company users.
     */
    @Builder.Default
    private Boolean isInternalOnly = false;
}
