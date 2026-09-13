package com.hyrrapp.modules.preference.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.preferences")
public class PreferenceProperties {
    private boolean enabled = true;
    private String defaultTimezone = "UTC";
    private String defaultLocale = "en-US";
    private int minReminderLeadMinutes = 5;
    private int maxReminderLeadMinutes = 10080;
}
