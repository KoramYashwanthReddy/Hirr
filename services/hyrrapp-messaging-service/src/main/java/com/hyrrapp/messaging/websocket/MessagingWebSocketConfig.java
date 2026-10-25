package com.hyrrapp.messaging.websocket;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
@Slf4j
public class MessagingWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final MessagingWebSocketAuthInterceptor authInterceptor;

    @Value("${hyrrapp.websocket.endpoint:/ws}")
    private String endpoint;

    @Value("${hyrrapp.websocket.heartbeat-server-interval:10000}")
    private long heartbeatServerInterval;

    @Value("${hyrrapp.websocket.heartbeat-client-interval:10000}")
    private long heartbeatClientInterval;

    @Value("${hyrrapp.websocket.max-text-message-size-bytes:65536}")
    private int maxTextMessageSizeBytes;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        ThreadPoolTaskScheduler taskScheduler = new ThreadPoolTaskScheduler();
        taskScheduler.setPoolSize(1);
        taskScheduler.setThreadNamePrefix("msg-wss-heartbeat-");
        taskScheduler.initialize();

        registry.enableSimpleBroker("/topic", "/queue")
                .setHeartbeatValue(new long[]{heartbeatServerInterval, heartbeatClientInterval})
                .setTaskScheduler(taskScheduler);

        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint(endpoint)
                .setAllowedOriginPatterns("*");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        registration.setMessageSizeLimit(maxTextMessageSizeBytes);
        registration.setSendBufferSizeLimit(maxTextMessageSizeBytes * 4);
        registration.setSendTimeLimit(20000);
    }
}
