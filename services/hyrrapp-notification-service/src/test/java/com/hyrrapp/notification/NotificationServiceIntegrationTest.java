package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.dto.NotificationDispatchRequest;
import com.hyrrapp.notification.dto.WebhookDispatchRequest;
import com.hyrrapp.notification.entity.NotificationEvent;
import com.hyrrapp.notification.entity.WebhookDeliveryRecord;
import com.hyrrapp.notification.repository.NotificationEventRepository;
import com.hyrrapp.notification.repository.WebhookDeliveryRecordRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("HirrApp Notification Service: Delivery, Persistence, and Security Invariant Tests")
class NotificationServiceIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private NotificationEventRepository notificationRepository;

    @Autowired
    private WebhookDeliveryRecordRepository webhookRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private com.hyrrapp.common.communication.InternalServiceSecurityFilter securityFilter;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(securityFilter)
                .build();
        notificationRepository.deleteAll();
        webhookRepository.deleteAll();
    }

    @Test
    @DisplayName("Internal dispatch creates persisted notification event when authenticated")
    void testInternalNotificationDispatch() throws Exception {
        NotificationDispatchRequest request = NotificationDispatchRequest.builder()
                .recipientEmail("candidate@example.com")
                .userId(1001L)
                .tenantId(2001L)
                .title("Application Status Update")
                .message("Your application has progressed to technical review")
                .channel(NotificationEvent.Channel.IN_APP)
                .build();

        mockMvc.perform(post("/internal/notifications/dispatch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(InternalTenantContext.HEADER_INTERNAL_KEY, "internal-service-secret-key-min-32-chars-long")
                        .header(InternalTenantContext.HEADER_CALLER_SERVICE, "hirrapp-gateway")
                        .header(InternalTenantContext.HEADER_TENANT_ID, "2001")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.recipientEmail").value("candidate@example.com"))
                .andExpect(jsonPath("$.data.status").value("DELIVERED"));

        assertThat(notificationRepository.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("Internal endpoint rejects dispatch without valid internal service key")
    void testInternalSecurityRejection() throws Exception {
        NotificationDispatchRequest request = NotificationDispatchRequest.builder()
                .recipientEmail("intruder@example.com")
                .title("Unauthorized Test")
                .message("This should fail")
                .build();

        mockMvc.perform(post("/internal/notifications/dispatch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());

        assertThat(notificationRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("Internal webhook dispatch creates persisted delivery record")
    void testWebhookDispatch() throws Exception {
        WebhookDispatchRequest request = WebhookDispatchRequest.builder()
                .tenantId(2001L)
                .destinationUrl("https://hooks.client.com/interview-events")
                .eventType("INTERVIEW_SCHEDULED")
                .payload("{\"interviewId\": 501}")
                .build();

        mockMvc.perform(post("/internal/notifications/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header(InternalTenantContext.HEADER_INTERNAL_KEY, "internal-service-secret-key-min-32-chars-long")
                        .header(InternalTenantContext.HEADER_CALLER_SERVICE, "hirrapp-interview")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("SUCCESS"));

        assertThat(webhookRepository.findAll()).hasSize(1);
    }

    @Test
    @DisplayName("Legacy notifications query requires a verified recipient")
    void testAuthenticatedNotificationsQuery() throws Exception {
        NotificationEvent event = NotificationEvent.builder()
                .recipientEmail("user@example.com")
                .title("Welcome to HirrApp")
                .message("Thank you for joining")
                .channel(NotificationEvent.Channel.IN_APP)
                .status(NotificationEvent.Status.DELIVERED)
                .build();
        notificationRepository.save(event);

        MockMvc securedMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity()).build();
        String token = "Bearer " + Jwts.builder()
                .subject("user@example.com").claim("userId", 1001L)
                .claim("email", "user@example.com").claim("role", "USER")
                .issuer("hyrrapp-identity-service")
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + 3_600_000))
                .signWith(Keys.hmacShaKeyFor(
                        "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!".getBytes(StandardCharsets.UTF_8)))
                .compact();

        securedMvc.perform(get("/api/v1/notifications")
                        .param("email", "user@example.com"))
                .andExpect(status().isUnauthorized());
        securedMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", token)
                        .param("email", "user@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].title").value("Welcome to HirrApp"));
    }
}
