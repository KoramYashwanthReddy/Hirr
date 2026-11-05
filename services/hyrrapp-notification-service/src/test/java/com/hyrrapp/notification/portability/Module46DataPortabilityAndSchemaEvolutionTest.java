package com.hyrrapp.notification.portability;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.NotificationServiceApplication;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.entity.NotificationPreference;
import com.hyrrapp.notification.entity.NotificationStatus;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.portability.dto.TenantPortabilityPackageDto;
import com.hyrrapp.notification.portability.dto.UserPortabilityPackageDto;
import com.hyrrapp.notification.portability.entity.NotificationDataPortabilityAuditEntity;
import com.hyrrapp.notification.portability.repository.NotificationDataPortabilityAuditRepository;
import com.hyrrapp.notification.portability.service.NotificationDataPortabilityService;
import com.hyrrapp.notification.portability.service.NotificationSchemaEvolutionService;
import com.hyrrapp.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.tenantconfig.entity.NotificationTenantConfigurationEntity;
import com.hyrrapp.notification.tenantconfig.repository.NotificationTenantConfigurationRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = NotificationServiceApplication.class)
@ActiveProfiles("test")
public class Module46DataPortabilityAndSchemaEvolutionTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private NotificationDataPortabilityService portabilityService;

    @Autowired
    private NotificationSchemaEvolutionService schemaEvolutionService;

    @Autowired
    private NotificationPreferenceRepository preferenceRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationTenantConfigurationRepository tenantConfigurationRepository;

    @Autowired
    private NotificationDataPortabilityAuditRepository auditRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    private String superAdminToken;
    private String tenant10AdminToken;
    private String tenant20AdminToken;
    private String tenant10UserToken;

    private final Long tenant10 = 10L;
    private final Long tenant20 = 20L;
    private final Long user100 = 100L;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String testSecret = "hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!";
        SecretKey key = Keys.hmacShaKeyFor(testSecret.getBytes(StandardCharsets.UTF_8));
        long now = System.currentTimeMillis();

        this.superAdminToken = "Bearer " + Jwts.builder()
                .subject("superadmin@hyrrapp.com")
                .claim("userId", 1L)
                .claim("email", "superadmin@hyrrapp.com")
                .claim("role", "SUPER_ADMIN")
                .claim("companyId", 1L)
                .issuedAt(new Date(now))
                .expiration(new Date(now + 3600000))
                .signWith(key)
                .compact();

        this.tenant10AdminToken = "Bearer " + Jwts.builder()
                .subject("admin@tenant10.com")
                .claim("userId", 101L)
                .claim("email", "admin@tenant10.com")
                .claim("role", "COMPANY_ADMIN")
                .claim("companyId", tenant10)
                .issuedAt(new Date(now))
                .expiration(new Date(now + 3600000))
                .signWith(key)
                .compact();

        this.tenant20AdminToken = "Bearer " + Jwts.builder()
                .subject("admin@tenant20.com")
                .claim("userId", 201L)
                .claim("email", "admin@tenant20.com")
                .claim("role", "COMPANY_ADMIN")
                .claim("companyId", tenant20)
                .issuedAt(new Date(now))
                .expiration(new Date(now + 3600000))
                .signWith(key)
                .compact();

        this.tenant10UserToken = "Bearer " + Jwts.builder()
                .subject("user100@candidate.com")
                .claim("userId", user100)
                .claim("email", "user100@candidate.com")
                .claim("role", "CANDIDATE")
                .claim("companyId", tenant10)
                .issuedAt(new Date(now))
                .expiration(new Date(now + 3600000))
                .signWith(key)
                .compact();
    }

    @Test
    @DisplayName("TC-46-01: User can export personal notification data and preferences")
    void testExportUserData_Success() throws Exception {
        // Prepare user preference
        preferenceRepository.findByUserId(user100).ifPresent(preferenceRepository::delete);
        preferenceRepository.save(NotificationPreference.builder()
                .userId(user100)
                .userEmail("user100@candidate.com")
                .enabled(true)
                .emailNotificationsEnabled(true)
                .quietHoursEnabled(true)
                .quietHoursStart("22:00")
                .quietHoursEnd("08:00")
                .timezone("Asia/Kolkata")
                .build());

        // Prepare test notification
        notificationRepository.save(Notification.builder()
                .userId(user100)
                .tenantId(tenant10)
                .title("Interview Invitation")
                .message("You have an interview scheduled")
                .type(NotificationType.INTERVIEW_REMINDER)
                .channel(NotificationChannel.EMAIL)
                .status(NotificationStatus.UNREAD)
                .lifecycleStatus(NotificationLifecycleStatus.COMPLETED)
                .createdAt(LocalDateTime.now())
                .build());

        mockMvc.perform(get("/api/notifications/portability/export")
                        .header("Authorization", tenant10UserToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value(user100))
                .andExpect(jsonPath("$.data.formatVersion").value("1.0"))
                .andExpect(jsonPath("$.data.preferences.timezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.data.notifications", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.checksum", notNullValue()));

        List<NotificationDataPortabilityAuditEntity> audits = auditRepository.findByUserIdOrderByCreatedAtDesc(user100);
        assertThat(audits).isNotEmpty();
        assertThat(audits.get(0).getAction()).isEqualTo("EXPORT");
        assertThat(audits.get(0).getStatus()).isEqualTo("SUCCESS");
    }

    @Test
    @DisplayName("TC-46-02: Unauthenticated user data export is denied with 401")
    void testExportUserData_Unauthenticated_Denied() throws Exception {
        mockMvc.perform(get("/api/notifications/portability/export"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("TC-46-03: Tenant admin can export tenant notification configuration with SHA-256 checksum")
    void testExportTenantConfiguration_Success() throws Exception {
        tenantConfigurationRepository.findByTenantId(tenant10).ifPresent(tenantConfigurationRepository::delete);
        tenantConfigurationRepository.save(NotificationTenantConfigurationEntity.builder()
                .tenantId(tenant10)
                .senderDisplayName("Acme Corp Talent")
                .primaryBrandColorHex("#1E40AF")
                .defaultLocale("en-US")
                .reminderLeadTimeMinutes(120)
                .quietHoursEnabled(true)
                .timezone("America/New_York")
                .build());

        mockMvc.perform(get("/api/tenant/portability/export")
                        .header("Authorization", tenant10AdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tenantId").value(tenant10))
                .andExpect(jsonPath("$.data.formatVersion").value("1.0"))
                .andExpect(jsonPath("$.data.configuration.senderDisplayName").value("Acme Corp Talent"))
                .andExpect(jsonPath("$.data.configuration.primaryBrandColorHex").value("#1E40AF"))
                .andExpect(jsonPath("$.data.checksum", notNullValue()))
                .andExpect(jsonPath("$.data.checksum", hasLength(64)));

        List<NotificationDataPortabilityAuditEntity> audits = auditRepository.findByTenantIdOrderByCreatedAtDesc(tenant10);
        assertThat(audits).isNotEmpty();
        assertThat(audits.get(0).getAction()).isEqualTo("EXPORT");
        assertThat(audits.get(0).getStatus()).isEqualTo("SUCCESS");
    }

    @Test
    @DisplayName("TC-46-04: Non-admin candidate cannot export tenant configuration (403 Forbidden)")
    void testExportTenantConfiguration_ForbiddenForRegularUser() throws Exception {
        mockMvc.perform(get("/api/tenant/portability/export")
                        .header("Authorization", tenant10UserToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("TC-46-05: Pre-flight validation accepts clean tenant portability package")
    void testValidateTenantPackage_ValidChecksum() throws Exception {
        Map<String, Object> config = new HashMap<>();
        config.put("defaultLocale", "en-US");
        config.put("primaryBrandColorHex", "#059669");
        config.put("reminderLeadTimeMinutes", 60);

        TenantPortabilityPackageDto pkg = TenantPortabilityPackageDto.builder()
                .formatVersion("1.0")
                .tenantId(tenant10)
                .configuration(config)
                .totalRecords(1)
                .build();
        String checksum = portabilityService.calculatePayloadChecksum(pkg);
        pkg.setChecksum(checksum);

        mockMvc.perform(post("/api/tenant/portability/validate")
                        .header("Authorization", tenant10AdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pkg)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.success").value(true))
                .andExpect(jsonPath("$.data.checksumVerified").value(true))
                .andExpect(jsonPath("$.data.validationErrors", empty()));
    }

    @Test
    @DisplayName("TC-46-06: Pre-flight validation rejects tampered package with checksum mismatch")
    void testValidateTenantPackage_TamperedChecksum_Rejected() throws Exception {
        Map<String, Object> config = new HashMap<>();
        config.put("defaultLocale", "en-US");
        config.put("primaryBrandColorHex", "#059669");

        TenantPortabilityPackageDto pkg = TenantPortabilityPackageDto.builder()
                .formatVersion("1.0")
                .tenantId(tenant10)
                .configuration(config)
                .checksum("0000000000000000000000000000000000000000000000000000000000000000") // Fake checksum
                .build();

        mockMvc.perform(post("/api/tenant/portability/validate")
                        .header("Authorization", tenant10AdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pkg)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.success").value(false))
                .andExpect(jsonPath("$.data.checksumVerified").value(false))
                .andExpect(jsonPath("$.data.validationErrors", not(empty())));
    }

    @Test
    @DisplayName("TC-46-07: Authorized tenant admin imports valid configuration idempotently")
    void testImportTenantConfiguration_Success() throws Exception {
        Map<String, Object> config = new HashMap<>();
        config.put("defaultLocale", "fr-FR");
        config.put("primaryBrandColorHex", "#2563EB");
        config.put("senderDisplayName", "Global Tech Rehydration");
        config.put("reminderLeadTimeMinutes", 45);

        TenantPortabilityPackageDto pkg = TenantPortabilityPackageDto.builder()
                .formatVersion("1.0")
                .tenantId(tenant10)
                .configuration(config)
                .totalRecords(1)
                .build();
        String checksum = portabilityService.calculatePayloadChecksum(pkg);
        pkg.setChecksum(checksum);

        mockMvc.perform(post("/api/tenant/portability/import")
                        .header("Authorization", tenant10AdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pkg)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.success").value(true))
                .andExpect(jsonPath("$.data.recordsImported").value(1))
                .andExpect(jsonPath("$.data.checksumVerified").value(true));

        NotificationTenantConfigurationEntity saved = tenantConfigurationRepository.findByTenantId(tenant10).orElseThrow();
        assertThat(saved.getSenderDisplayName()).isEqualTo("Global Tech Rehydration");
        assertThat(saved.getDefaultLocale()).isEqualTo("fr-FR");
        assertThat(saved.getPrimaryBrandColorHex()).isEqualTo("#2563EB");
    }

    @Test
    @DisplayName("TC-46-08: Cross-tenant configuration import is strictly rejected")
    void testImportTenantConfiguration_CrossTenantMismatch_Denied() throws Exception {
        Map<String, Object> config = new HashMap<>();
        config.put("senderDisplayName", "Malicious Injected Corp");

        // Package belongs to tenant 20, but Tenant 10 admin attempts to import it
        TenantPortabilityPackageDto pkg = TenantPortabilityPackageDto.builder()
                .formatVersion("1.0")
                .tenantId(tenant20)
                .configuration(config)
                .build();
        String checksum = portabilityService.calculatePayloadChecksum(pkg);
        pkg.setChecksum(checksum);

        mockMvc.perform(post("/api/tenant/portability/import")
                        .header("Authorization", tenant10AdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(pkg)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("TC-46-09: Schema integrity verification checks required tables and passes")
    void testSchemaIntegrityVerification_Success() throws Exception {
        mockMvc.perform(post("/api/admin/schema-governance/verify-integrity")
                        .header("Authorization", superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.integrityPassed").value(true))
                .andExpect(jsonPath("$.data.totalTablesChecked").value(greaterThanOrEqualTo(10)))
                .andExpect(jsonPath("$.data.verifiedTables", hasItems(
                        "notifications",
                        "notification_events",
                        "notification_tenant_configurations",
                        "notification_migration_checkpoints",
                        "notification_data_portability_audits"
                )));
    }

    @Test
    @DisplayName("TC-46-10: Migration checkpoints are successfully retrieved by administrator")
    void testMigrationCheckpoints_Retrieval() throws Exception {
        schemaEvolutionService.recordMigrationCheckpoint(
                "V13", "Module 46 Data Portability & Schema Checkpoints", 22L, true, "TEST_RUNNER");

        mockMvc.perform(get("/api/admin/schema-governance/checkpoints")
                        .header("Authorization", superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data[0].migrationVersion").value("V13"))
                .andExpect(jsonPath("$.data[0].integrityStatus").value("PASSED"));
    }

    @Test
    @DisplayName("TC-46-11: Admin schema governance is forbidden for standard non-admin users")
    void testAdminSchemaGovernance_ForbiddenForNonAdmin() throws Exception {
        mockMvc.perform(get("/api/admin/schema-governance/checkpoints")
                        .header("Authorization", tenant10UserToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }
}

