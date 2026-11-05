package com.hyrrapp.notification.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.email")
public class NotificationEmailProperties {

    private boolean enabled = false;
    private boolean testSendEnabled = false;
    private String providerId = "JAKARTA_SMTP";
    private String secondaryProviderId = "";
    private boolean failoverEnabled = true;
    private String environmentMode = "SANDBOX";

    // SendGrid configuration
    private boolean sendgridEnabled = false;
    private String sendgridApiKey = "";
    private String sendgridEndpoint = "https://api.sendgrid.com/v3/mail/send";
    private String from = "no-reply@hyrrapp.com";
    private String fromName = "HirrApp Enterprise Workspace";
    private String replyTo = "support@hyrrapp.com";
    private String verifiedDomain = "hyrrapp.com";
    private String dkimSelector = "hirrapp-s1";
    private boolean requireTls = true;
    private boolean verifyServerCertificate = true;
    private boolean enforceTestRecipientAllowlist = false;
    private int maxRetries = 3;
    private int retryBaseDelaySeconds = 30;
    private int retryMaxDelaySeconds = 900;
    private int softBounceSuppressionThreshold = 3;
    private int webhookMaxClockSkewSeconds = 300;
    private String webhookSigningSecret = "hirrapp-dev-webhook-hmac-secret-change-in-prod";
    private String recipientHmacSecret = "hirrapp-dev-recipient-hmac-secret-change-in-prod";
    private boolean failClosedOnSuppressionStoreOutageForOptional = true;
    private int connectionTimeoutMs = 5000;
    private int readTimeoutMs = 5000;
    private int maxSubjectLength = 180;
    private int maxHtmlBodyBytes = 262144;
    private int maxPlainTextBodyBytes = 131072;
    private int providerRateLimitPerMinute = 120;
    private int testSendMaxPerMinute = 5;
    private List<String> approvedSenderAddresses = new ArrayList<>(List.of(
            "no-reply@hyrrapp.com",
            "no-reply@hirrapp.com",
            "security@hyrrapp.com",
            "security@hirrapp.com",
            "notifications@hyrrapp.com",
            "notifications@hirrapp.com"
    ));
    private List<String> allowedTestRecipients = new ArrayList<>(List.of(
            "superadmin@hyrrapp.com",
            "superadmin@hirrapp.com",
            "qa-sandbox@hyrrapp.com",
            "qa-sandbox@hirrapp.com"
    ));
}
