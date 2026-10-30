package com.hyrrapp.modules.calendar.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "hyrrapp.calendar")
@Getter
@Setter
public class CalendarProperties {

    /**
     * Whether calendar integration is globally enabled.
     */
    private boolean enabled = false;

    private GoogleProperties google = new GoogleProperties();
    private MicrosoftProperties microsoft = new MicrosoftProperties();
    private WebhookProperties webhook = new WebhookProperties();

    @Getter
    @Setter
    public static class GoogleProperties {
        private boolean enabled = false;
        private String clientId = "";
        private String clientSecret = "";
        private String redirectUri = "http://localhost:8080/api/calendar/google/callback";
        private String webhookToken = "";
    }

    @Getter
    @Setter
    public static class MicrosoftProperties {
        private boolean enabled = false;
        private String clientId = "";
        private String clientSecret = "";
        private String tenantId = "common";
        private String redirectUri = "http://localhost:8080/api/calendar/microsoft/callback";
        private String clientState = "";
    }

    @Getter
    @Setter
    public static class WebhookProperties {
        private boolean verificationEnabled = false;
        private String secret = "";
        private long maxPayloadSizeBytes = 1048576L;
        private long replayToleranceSeconds = 300L;
    }
}
