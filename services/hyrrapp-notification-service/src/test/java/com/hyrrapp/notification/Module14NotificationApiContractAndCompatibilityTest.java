package com.hyrrapp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationStatus;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.repository.NotificationDeliveryRecordRepository;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 14: Notification API Contracts, Service Integration, Versioning & Backward Compatibility Suite")
class Module14NotificationApiContractAndCompatibilityTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceRepository preferenceRepository;

    @Autowired
    private NotificationDeliveryRecordRepository deliveryRecordRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";
    private static final String INTERNAL_KEY = "internal-service-secret-key-min-32-chars-long";

    private final Long userAId = 201L;
    private final Long userBId = 202L;
    private final Long adminId = 901L;

    private String userATenant10Token;
    private String userATenant20Token;
    private String userBToken;
    private String adminToken;

    private String generateToken(Long userId, String email, String role, Long companyId) {
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        var builder = Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("email", email)
                .claim("role", role)
                .issuer("hyrrapp-identity-service")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000));
        if (companyId != null) {
            builder.claim("companyId", companyId);
        }
        return "Bearer " + builder.signWith(key).compact();
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        notificationRepository.deleteAll();
        preferenceRepository.deleteAll();
        deliveryRecordRepository.deleteAll();

        userATenant10Token = generateToken(userAId, "alice@tenant10.com", "USER", 10L);
        userATenant20Token = generateToken(userAId, "alice@tenant20.com", "USER", 20L);
        userBToken = generateToken(userBId, "bob@tenant10.com", "USER", 10L);
        adminToken = generateToken(adminId, "admin@hyrrapp.com", "ADMIN", null);
    }

    @Test
    @DisplayName("M14-01 & M14-06: Dual path versioning (/api/notifications and /api/v1/notifications) returns identical canonical contract shape")
    void testDualVersionedAndLegacyEndpointCompatibility() throws Exception {
        notificationService.createNotification(CreateNotificationCommand.builder()
                .tenantId(10L)
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .type(NotificationType.APPLICATION_CREATED)
                .channel(NotificationChannel.IN_APP)
                .title("Application Submitted")
                .message("Your application for Staff Engineer was received.")
                .idempotencyKey("m14-dual-path-1")
                .correlationId("corr-m14-001")
                .build());

        // 1. Legacy frontend path: GET /api/notifications/unread-count
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", userATenant10Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.unreadCount").value(1))
                .andExpect(jsonPath("$.data.count").value(1));

        // 2. Canonical v1 path: GET /api/v1/notifications/unread-count
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", userATenant10Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.unreadCount").value(1))
                .andExpect(jsonPath("$.data.count").value(1));

        // 3. Canonical v1 list: GET /api/v1/notifications
        mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", userATenant10Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].title").value("Application Submitted"))
                .andExpect(jsonPath("$.data.content[0].status").value("UNREAD"))
                .andExpect(jsonPath("$.data.content[0].correlationId").value("corr-m14-001"))
                // Internal fields like userEmail/tenantId/idempotencyKey must not leak in NotificationResponse
                .andExpect(jsonPath("$.data.content[0].userEmail").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].idempotencyKey").doesNotExist());
    }

    @Test
    @DisplayName("M14-02 & M14-07: Unknown JSON fields are ignored gracefully (@JsonIgnoreProperties) and preference aliases remain compatible")
    void testForwardCompatibleJsonDeserializationAndPreferenceAliases() throws Exception {
        String payloadWithUnknownFields = """
                {
                  "enabled": true,
                  "applicationNotificationsEnabled": true,
                  "applicationStatusNotificationsEnabled": false,
                  "interviewNotificationsEnabled": true,
                  "interviewReminderNotificationsEnabled": true,
                  "generalNotificationsEnabled": true,
                  "calendarReminderLeadTimeMinutes": 45,
                  "futureUnrecognizedField": "gracefully-ignored",
                  "experimentalToggle": 123
                }
                """;

        // Update via canonical /api/v1/notification-preferences
        mockMvc.perform(put("/api/v1/notification-preferences")
                        .header("Authorization", userATenant10Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadWithUnknownFields))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.applicationStatusNotificationsEnabled").value(false))
                .andExpect(jsonPath("$.data.calendarReminderLeadTimeMinutes").value(45));

        // Read back via legacy frontend alias /api/notifications/preferences
        mockMvc.perform(get("/api/notifications/preferences")
                        .header("Authorization", userATenant10Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.applicationStatusNotificationsEnabled").value(false))
                .andExpect(jsonPath("$.data.calendarReminderLeadTimeMinutes").value(45));
    }

    @Test
    @DisplayName("M14-03 & M14-04: Request validation, malformed path IDs, and unreadable JSON return 400 BAD_REQUEST with sanitized error contract")
    void testValidationAndConsistentBadRequestErrorContracts() throws Exception {
        // 1. Invalid preference lead time (< 1 minute) and missing required fields
        String invalidPreferencePayload = """
                {
                  "enabled": true,
                  "calendarReminderLeadTimeMinutes": 0
                }
                """;

        MvcResult validationResult = mockMvc.perform(put("/api/v1/notification-preferences")
                        .header("Authorization", userATenant10Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPreferencePayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.data.calendarReminderLeadTimeMinutes").exists())
                .andExpect(jsonPath("$.data.applicationNotificationsEnabled").exists())
                .andReturn();

        String body = validationResult.getResponse().getContentAsString();
        assertThat(body).doesNotContain("java.lang").doesNotContain("org.hibernate");

        // 2. Malformed path variable ID (non-numeric) -> 400 BAD_REQUEST
        mockMvc.perform(get("/api/v1/notifications/not-a-valid-id")
                        .header("Authorization", userATenant10Token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Invalid parameter format for 'id'"));

        // 3. Invalid enum value in internal create -> 400 BAD_REQUEST
        String invalidEnumJson = """
                {
                  "userId": 201,
                  "type": "UNSUPPORTED_FUTURE_ENUM",
                  "title": "Valid Title",
                  "message": "Valid Message"
                }
                """;

        mockMvc.perform(post("/internal/v1/notifications/create")
                        .header("X-Internal-Service-Key", INTERNAL_KEY)
                        .header("X-Caller-Service", "gateway")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidEnumJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        // 4. Oversized title (> 200 characters) -> 400 BAD_REQUEST
        String oversizedTitle = "T".repeat(210);
        CreateNotificationCommand oversizedCmd = CreateNotificationCommand.builder()
                .userId(userAId)
                .type(NotificationType.GENERAL)
                .title(oversizedTitle)
                .message("Normal message")
                .build();

        mockMvc.perform(post("/internal/v1/notifications/create")
                        .header("X-Internal-Service-Key", INTERNAL_KEY)
                        .header("X-Caller-Service", "gateway")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(oversizedCmd)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.data.title").exists());
    }

    @Test
    @DisplayName("M14-05: Pagination boundary clamping prevents negative pages and unbounded page sizes")
    void testPaginationBoundaryClamping() throws Exception {
        mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", userATenant10Token)
                        .param("page", "-5")
                        .param("size", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(50));
    }

    @Test
    @DisplayName("M14-08, M14-09 & M14-10: Security, cross-user ownership, and JWT cross-tenant isolation enforcement")
    void testSecurityOwnershipAndCrossTenantIsolation() throws Exception {
        // 1. Unauthenticated access to protected user inbox -> 401 Unauthorized
        mockMvc.perform(get("/api/v1/notifications/unread-count"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        // 2. Create notification for User A in Tenant 10
        Notification tenant10Notif = notificationRepository.save(Notification.builder()
                .tenantId(10L)
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .type(NotificationType.INTERVIEW_CREATED)
                .channel(NotificationChannel.IN_APP)
                .title("Tenant 10 Interview")
                .message("Confidential interview details for Tenant 10.")
                .status(NotificationStatus.UNREAD)
                .idempotencyKey("m14-tenant10-notif")
                .build());

        // 3. User B in Tenant 10 cannot access User A's notification -> 404 Not Found
        mockMvc.perform(get("/api/v1/notifications/" + tenant10Notif.getId())
                        .header("Authorization", userBToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        // 4. User A authenticated under Tenant 20 JWT cannot read or mutate Tenant 10 notification -> 404 Not Found
        mockMvc.perform(get("/api/v1/notifications/" + tenant10Notif.getId())
                        .header("Authorization", userATenant20Token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(patch("/api/v1/notifications/" + tenant10Notif.getId() + "/read")
                        .header("Authorization", userATenant20Token))
                .andExpect(status().isNotFound());

        // 5. User A authenticated under Tenant 10 JWT can read and mark as read -> 200 OK
        mockMvc.perform(patch("/api/v1/notifications/" + tenant10Notif.getId() + "/read")
                        .header("Authorization", userATenant10Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("READ"));

        // 6. Non-admin user cannot access /api/v1/admin/notification-deliveries -> 403 Forbidden
        mockMvc.perform(get("/api/v1/admin/notification-deliveries")
                        .header("Authorization", userATenant10Token))
                .andExpect(status().isForbidden());

        // 7. Admin user can access /api/v1/admin/notification-deliveries -> 200 OK
        mockMvc.perform(get("/api/v1/admin/notification-deliveries")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("M14-11: Internal S2S create endpoint supports Idempotency-Key and X-Correlation-ID headers and deduplicates retries")
    void testInternalS2SHeadersAndIdempotencyDeduplication() throws Exception {
        CreateNotificationCommand commandWithoutBodyKeys = CreateNotificationCommand.builder()
                .tenantId(10L)
                .userId(userAId)
                .userEmail("alice@tenant10.com")
                .type(NotificationType.APPLICATION_STATUS_CHANGED)
                .channel(NotificationChannel.IN_APP)
                .title("Offer Stage Reached")
                .message("Your application has moved to the offer stage.")
                .build();

        // First call with Idempotency-Key and X-Correlation-ID headers
        MvcResult firstCall = mockMvc.perform(post("/internal/v1/notifications/create")
                        .header("X-Internal-Service-Key", INTERNAL_KEY)
                        .header("X-Caller-Service", "application")
                        .header("Idempotency-Key", "s2s-header-idem-1001")
                        .header("X-Correlation-ID", "corr-s2s-trace-777")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(commandWithoutBodyKeys)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.correlationId").value("corr-s2s-trace-777"))
                .andReturn();

        Long firstId = objectMapper.readTree(firstCall.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Second retry call with identical Idempotency-Key header returns the existing notification without duplication
        MvcResult secondCall = mockMvc.perform(post("/internal/v1/notifications/create")
                        .header("X-Internal-Service-Key", INTERNAL_KEY)
                        .header("X-Caller-Service", "application")
                        .header("Idempotency-Key", "s2s-header-idem-1001")
                        .header("X-Correlation-ID", "corr-s2s-trace-777")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(commandWithoutBodyKeys)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(firstId))
                .andReturn();

        assertThat(notificationRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("M14-12: Machine-readable OpenAPI 3.0.3 contract exists and documents all implemented endpoints and schemas")
    void testOpenApiSpecificationCompleteness() throws Exception {
        ClassPathResource resource = new ClassPathResource("openapi/notification-service-openapi-v1.yaml");
        assertThat(resource.exists()).isTrue();

        String openApiYaml = resource.getContentAsString(StandardCharsets.UTF_8);
        assertThat(openApiYaml)
                .contains("openapi: 3.0.3")
                .contains("/api/v1/notifications:")
                .contains("/api/v1/notifications/unread:")
                .contains("/api/v1/notifications/unread-count:")
                .contains("/api/v1/notifications/{id}:")
                .contains("/api/v1/notifications/{id}/read:")
                .contains("/api/v1/notifications/read-all:")
                .contains("/api/v1/notification-preferences:")
                .contains("/api/v1/admin/notification-deliveries:")
                .contains("/internal/v1/notifications/create:")
                .contains("NotificationResponse:")
                .contains("CreateNotificationCommand:")
                .contains("UpdateNotificationPreferenceRequest:")
                .contains("UnreadNotificationCountResponse:")
                .contains("NotificationDeliveryResponse:")
                .contains("ErrorApiResponse:");
    }
}

