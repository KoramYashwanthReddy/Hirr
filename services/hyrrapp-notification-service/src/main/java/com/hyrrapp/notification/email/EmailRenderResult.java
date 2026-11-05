package com.hyrrapp.notification.email;

import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailRenderResult {

    private String templateId;
    private String templateVersion;
    private String templateFamily;
    private String requestedLocale;
    private String resolvedLocale;
    private boolean localeFallbackApplied;
    private String textDirection; // ltr or rtl
    private CommunicationPurpose communicationPurpose;
    private boolean includesUnsubscribeFooter;

    private String subject;
    private String preheader;
    private String htmlBody;
    private String plainTextBody;
    private String contentSha256;
    private List<String> componentsUsed;
}

