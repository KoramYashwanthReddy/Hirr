package com.hyrrapp.modules.email.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "hyrrapp.mail")
@Getter
@Setter
public class EmailProperties {

    /**
     * Whether email delivery is globally enabled.
     * When false, provider skips actual external delivery and logs safely.
     */
    private boolean enabled = true;

    /**
     * Sender email address.
     */
    private String from = "no-reply@hyrrapp.com";

    /**
     * Sender display name.
     */
    private String fromName = "HYRRAPP";

    /**
     * Reply-To email address.
     */
    private String replyTo;
}
