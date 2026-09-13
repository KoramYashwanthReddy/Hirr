package com.hyrrapp.modules.websocket.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "hyrrapp.websocket")
public class WebSocketProperties {
    private boolean enabled = true;
    private String endpoint = "/ws";
    private long heartbeatServerInterval = 10000;
    private long heartbeatClientInterval = 10000;
    private int maxTextMessageSizeBytes = 65536;
    private int maxBinaryMessageSizeBytes = 65536;
    private int maxSessionsPerUser = 5;
}
