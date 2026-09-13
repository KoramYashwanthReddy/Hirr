package com.hyrrapp.modules.email.dto;

import com.hyrrapp.modules.email.entity.EmailType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SendEmailRequest {

    private Long userId;

    @NotBlank(message = "recipientEmail is required")
    @Email(message = "recipientEmail must be a valid email address")
    private String recipientEmail;

    private String recipientName;

    @NotNull(message = "emailType is required")
    private EmailType emailType;

    private String subject;

    @Builder.Default
    private Map<String, Object> templateVariables = new HashMap<>();

    private String relatedResourceType;

    private Long relatedResourceId;

    private String idempotencyKey;
}
