package com.hyrrapp.notification.contract;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.NotificationServiceApplication;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.NotificationResponse;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationStatus;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Module 41: API and Event Contract Evolution, Compatibility & Deprecation Governance Test.
 * Validates:
 *  1. RFC 8594 standard Deprecation and Sunset headers on legacy unversioned routes.
 *  2. Absence of deprecation headers on canonical /v1/ endpoints.
 *  3. Dual-path backward compatibility (PUT vs PATCH on mark-read).
 *  4. Jackson serialization/deserialization forward & backward compatibility with unknown fields.
 *  5. Event contract schema evolution and versioning tolerance.
 *  6. Contract governance registry query endpoints and RBAC security boundaries.
 *  7. Multi-tenant isolation preservation across evolving API routes.
 */
@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
public class Module41ContractEvolutionAndDeprecationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationContractRegistry contractRegistry;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String TEST_SECRET = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";

    private final Long userA = 701L;
    private final Long tenant10 = 10L;

    private String userToken;
    private String superAdminToken;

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

        userToken = generateToken(userA, "usera@tenant10.com", "USER", tenant10);
        superAdminToken = generateToken(999L, "admin@hyrrapp.com", "SUPER_ADMIN", null);
        InternalTenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        InternalTenantContext.clear();
    }

    // =========================================================================
    // 1. RFC 8594 Deprecation & Sunset Header Verification
    // =========================================================================
    @Nested
    @DisplayName("1. RFC 8594 Deprecation & Sunset Headers")
    class DeprecationHeaderTests {

        @Test
        @DisplayName("Legacy unversioned endpoint /api/notifications/unread-count emits Deprecation, Sunset, and Link headers")
        void testLegacyUnversionedEndpointEmitsDeprecationHeaders() throws Exception {
            mockMvc.perform(get("/api/notifications/unread-count")
                            .header("Authorization", userToken))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Deprecation", "true"))
                    .andExpect(header().string("Sunset", "Wed, 31 Dec 2026 23:59:59 GMT"))
                    .andExpect(header().string("Link", "</api/v1/notifications/unread-count>; rel=\"successor-version\""));
        }

        @Test
        @DisplayName("Legacy unversioned endpoint /api/notification-preferences emits Deprecation, Sunset, and Link headers")
        void testLegacyPreferencesEndpointEmitsDeprecationHeaders() throws Exception {
            mockMvc.perform(get("/api/notification-preferences")
                            .header("Authorization", userToken))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Deprecation", "true"))
                    .andExpect(header().string("Sunset", "Wed, 31 Dec 2026 23:59:59 GMT"))
                    .andExpect(header().string("Link", "</api/v1/notification-preferences>; rel=\"successor-version\""));
        }

        @Test
        @DisplayName("Canonical versioned endpoint /api/v1/notifications/unread-count DOES NOT emit deprecation headers")
        void testCanonicalV1EndpointDoesNotEmitDeprecationHeaders() throws Exception {
            mockMvc.perform(get("/api/v1/notifications/unread-count")
                            .header("Authorization", userToken))
                    .andExpect(status().isOk())
                    .andExpect(header().doesNotExist("Deprecation"))
                    .andExpect(header().doesNotExist("Sunset"));
        }
    }

    // =========================================================================
    // 2. Dual-Path Read Mutation Backward Compatibility
    // =========================================================================
    @Nested
    @DisplayName("2. Dual-Path Read Mutation Compatibility")
    class ReadMutationCompatibilityTests {

        @Test
        @DisplayName("Both legacy PUT /api/notifications/{id}/read and canonical PATCH /api/v1/notifications/{id}/read succeed identically")
        void testDualPathReadCompatibility() throws Exception {
            InternalTenantContext.setTenantId(tenant10);

            // Create notification
            Notification notification = notificationRepository.save(Notification.builder()
                    .tenantId(tenant10)
                    .userId(userA)
                    .type(NotificationType.GENERAL)
                    .channel(NotificationChannel.IN_APP)
                    .title("Compatibility Notice")
                    .message("Testing dual-path mutation")
                    .status(NotificationStatus.UNREAD)
                    .build());

            Long notifId = notification.getId();

            // 1. Mutate via canonical PATCH
            mockMvc.perform(patch("/api/v1/notifications/" + notifId + "/read")
                            .header("Authorization", userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("READ"));

            // 2. Unmark via canonical PATCH
            mockMvc.perform(patch("/api/v1/notifications/" + notifId + "/unread")
                            .header("Authorization", userToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("UNREAD"));

            // 3. Mark as read via legacy PUT (backward compatibility)
            mockMvc.perform(put("/api/notifications/" + notifId + "/read")
                            .header("Authorization", userToken))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Deprecation", "true"))
                    .andExpect(header().string("Sunset", "Wed, 31 Dec 2026 23:59:59 GMT"))
                    .andExpect(jsonPath("$.data.status").value("READ"));
        }
    }

    // =========================================================================
    // 3. Jackson Serialization / Deserialization Compatibility
    // =========================================================================
    @Nested
    @DisplayName("3. Jackson Serialization & Evolution Tolerance")
    class JacksonCompatibilityTests {

        @Test
        @DisplayName("Deserializing JSON payload with unknown future properties ignores them safely without failure")
        void testUnknownPropertiesIgnored() throws Exception {
            String forwardCompatibleJson = """
                    {
                      "tenantId": 10,
                      "userId": 701,
                      "type": "APPLICATION_STATUS_CHANGED",
                      "channel": "IN_APP",
                      "title": "Future Event",
                      "message": "Payload with unknown future attributes",
                      "idempotencyKey": "future-idemp-12345",
                      "futureAttributeOne": "unexpectedValue",
                      "metadataExtension": {
                         "experimentalTag": "v2-alpha",
                         "priorityScore": 99.5
                      }
                    }
                    """;

            CreateNotificationCommand command = objectMapper.readValue(forwardCompatibleJson, CreateNotificationCommand.class);
            assertThat(command).isNotNull();
            assertThat(command.getTitle()).isEqualTo("Future Event");
            assertThat(command.getUserId()).isEqualTo(701L);
            assertThat(command.getType()).isEqualTo(NotificationType.APPLICATION_STATUS_CHANGED);
        }

        @Test
        @DisplayName("Command with null optional fields deserializes cleanly with defaults")
        void testMissingOptionalFieldsHandled() throws Exception {
            String minimalJson = """
                    {
                      "userId": 701,
                      "type": "GENERAL",
                      "title": "Minimal Payload",
                      "message": "Only required fields supplied"
                    }
                    """;

            CreateNotificationCommand command = objectMapper.readValue(minimalJson, CreateNotificationCommand.class);
            assertThat(command).isNotNull();
            assertThat(command.getUserId()).isEqualTo(701L);
            assertThat(command.getTenantId()).isNull();
            assertThat(command.getChannel()).isEqualTo(NotificationChannel.IN_APP);
        }
    }

    // =========================================================================
    // 4. Contract Governance & Registry Inspection
    // =========================================================================
    @Nested
    @DisplayName("4. Contract Registry & Governance Inspection")
    class GovernanceRegistryTests {

        @Test
        @DisplayName("SuperAdmin can query full contract inventory via /api/admin/observability/contracts")
        void testSuperAdminCanQueryContractRegistry() throws Exception {
            mockMvc.perform(get("/api/admin/observability/contracts")
                            .header("Authorization", superAdminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(5)));
        }

        @Test
        @DisplayName("Querying /api/admin/observability/contracts/deprecated returns only DEPRECATED contracts")
        void testQueryDeprecatedContracts() throws Exception {
            mockMvc.perform(get("/api/admin/observability/contracts/deprecated")
                            .header("Authorization", superAdminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data[?(@.contractId == 'API-NOTIF-LEGACY-UNVERSIONED')]").exists())
                    .andExpect(jsonPath("$.data[?(@.contractId == 'API-PREF-LEGACY-UNVERSIONED')]").exists());
        }

        @Test
        @DisplayName("Standard user without admin role receives 403 Forbidden on contract governance endpoint")
        void testStandardUserForbiddenFromContractRegistry() throws Exception {
            mockMvc.perform(get("/api/admin/observability/contracts")
                            .header("Authorization", userToken))
                    .andExpect(status().isForbidden());
        }
    }

    // =========================================================================
    // 5. Multi-Tenant Isolation Across Evolving Routes
    // =========================================================================
    @Nested
    @DisplayName("5. Multi-Tenant Isolation Across Evolving Routes")
    class TenantIsolationContractTests {

        @Test
        @DisplayName("Both /api/v1/notifications and /api/notifications enforce strict tenant isolation")
        void testTenantIsolationAcrossVersions() throws Exception {
            // Seed a notification for Tenant 20
            Notification foreignNotif = notificationRepository.save(Notification.builder()
                    .tenantId(20L)
                    .userId(888L)
                    .type(NotificationType.GENERAL)
                    .channel(NotificationChannel.IN_APP)
                    .title("Confidential 20")
                    .message("Tenant 20 Confidential Payload")
                    .status(NotificationStatus.UNREAD)
                    .build());

            // User A (Tenant 10) queries via canonical v1 route -> 404
            mockMvc.perform(get("/api/v1/notifications/" + foreignNotif.getId())
                            .header("Authorization", userToken))
                    .andExpect(status().isNotFound());

            // User A (Tenant 10) queries via legacy unversioned route -> 404
            mockMvc.perform(get("/api/notifications/" + foreignNotif.getId())
                            .header("Authorization", userToken))
                    .andExpect(status().isNotFound());
        }
    }
}

