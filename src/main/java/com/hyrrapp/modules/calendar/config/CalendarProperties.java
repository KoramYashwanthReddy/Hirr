package com.hyrrapp.modules.calendar.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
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

    @Getter
    @Setter
    public static class GoogleProperties {
        private boolean enabled = false;
        private String clientId = "";
        private String clientSecret = "";
        private String redirectUri = "http://localhost:8080/api/calendar/google/callback";
    }

    @Getter
    @Setter
    public static class MicrosoftProperties {
        private boolean enabled = false;
        private String clientId = "";
        private String clientSecret = "";
        private String tenantId = "common";
        private String redirectUri = "http://localhost:8080/api/calendar/microsoft/callback";
    }
}
