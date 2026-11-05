package com.hyrrapp.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailStudioDraftRequest {

    private String locale;

    @NotBlank(message = "Subject template is required")
    @Size(max = 300, message = "Subject template must not exceed 300 characters")
    private String subjectTemplate;

    @NotBlank(message = "Title heading is required")
    @Size(max = 300, message = "Title heading must not exceed 300 characters")
    private String titleTemplate;

    @Size(max = 300, message = "Preheader must not exceed 300 characters")
    private String preheaderTemplate;

    @NotBlank(message = "Body message content is required")
    @Size(max = 8000, message = "Body message must not exceed 8000 characters")
    private String bodyMessageTemplate;

    @Size(max = 100)
    private String statusBadgeLabel;

    @Size(max = 30)
    private String statusBadgeTone;

    @Size(max = 120)
    private String primaryCtaLabel;

    @Size(max = 500)
    private String primaryCtaUrl;

    @Size(max = 120)
    private String secondaryLinkLabel;

    @Size(max = 500)
    private String secondaryLinkUrl;

    @Size(max = 1000)
    private String securityCallout;

    @Size(max = 500)
    private String changeReason;

    private Long expectedLockVersion;

    private Map<String, Object> sampleVariables;
}

