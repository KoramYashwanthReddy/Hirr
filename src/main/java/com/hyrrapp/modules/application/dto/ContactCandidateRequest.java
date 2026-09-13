package com.hyrrapp.modules.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContactCandidateRequest {
    private String templateId;
    @NotBlank(message = "Email subject is required")
    private String subject;
    @NotBlank(message = "Message body is required")
    private String messageBody;
    private Boolean attachFile;
}
