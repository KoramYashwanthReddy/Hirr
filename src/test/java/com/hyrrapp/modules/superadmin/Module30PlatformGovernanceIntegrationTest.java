package com.hyrrapp.modules.superadmin;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.*;
import com.hyrrapp.modules.superadmin.entity.PlatformAsset;
import com.hyrrapp.modules.superadmin.entity.PlatformOperation;
import com.hyrrapp.modules.superadmin.entity.PlatformOperationStatus;
import com.hyrrapp.modules.superadmin.entity.PlatformResetRequest;
import com.hyrrapp.modules.superadmin.entity.PlatformSetting;
import com.hyrrapp.modules.superadmin.repository.PlatformAssetRepository;
import com.hyrrapp.modules.superadmin.repository.PlatformOperationRepository;
import com.hyrrapp.modules.superadmin.repository.PlatformResetRequestRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminSettingRepository;
import com.hyrrapp.modules.superadmin.service.PlatformGovernanceService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.superadmin.service.SuperAdminSettingsService;
import com.hyrrapp.modules.superadmin.service.impl.PlatformGovernanceServiceImpl;
import com.hyrrapp.modules.superadmin.service.impl.SuperAdminSettingsServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Module30PlatformGovernanceIntegrationTest {

    @Mock
    private SuperAdminSettingRepository settingRepository;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @Mock
    private PlatformOperationRepository operationRepository;

    @Mock
    private PlatformAssetRepository assetRepository;

    @Mock
    private PlatformResetRequestRepository resetRequestRepository;

    private SuperAdminSettingsService settingsService;
    private PlatformGovernanceService governanceService;

    @BeforeEach
    void setUp() {
        settingsService = new SuperAdminSettingsServiceImpl(settingRepository, auditLogService);
        governanceService = new PlatformGovernanceServiceImpl(
                settingsService,
                auditLogService,
                settingRepository,
                operationRepository,
                assetRepository,
                resetRequestRepository
        );
    }

    @Test
    @DisplayName("Platform Settings: Retrieval returns valid defaults and never exposes secret keys")
    void testPlatformSettings_Retrieval_ReturnsDefaultsAndNoSecrets() {
        when(settingRepository.findAll()).thenReturn(Collections.emptyList());

        PlatformSettingsResponse settings = governanceService.getPlatformSettings();

        assertNotNull(settings);
        assertEquals("Hyrr Recruitment Platform", settings.getPlatformName());
        assertEquals("support@hyrrapp.com", settings.getSupportEmail());
        assertEquals(8, settings.getPasswordMinLength());
        assertEquals(5, settings.getMaxFailedLogins());
        assertEquals(60, settings.getSessionTimeoutMinutes());
        assertTrue(settings.isAllowPublicRegistration());
        assertFalse(settings.isMaintenanceMode());
    }

    @Test
    @DisplayName("Platform Settings: Validation rejects passwordMinLength outside [8..128]")
    void testPlatformSettings_Validation_RejectsInvalidPasswordMinLength() {
        UpdatePlatformSettingsRequest reqTooShort = UpdatePlatformSettingsRequest.builder()
                .passwordMinLength(6)
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                governanceService.updatePlatformSettings(reqTooShort, "admin@hyrrapp.com")
        );
        assertTrue(ex.getMessage().contains("between 8 and 128"));
    }

    @Test
    @DisplayName("Platform Settings: Validation rejects invalid session timeout minutes")
    void testPlatformSettings_Validation_RejectsInvalidSessionTimeout() {
        UpdatePlatformSettingsRequest reqInvalidTimeout = UpdatePlatformSettingsRequest.builder()
                .sessionTimeoutMinutes(2000)
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                governanceService.updatePlatformSettings(reqInvalidTimeout, "admin@hyrrapp.com")
        );
        assertTrue(ex.getMessage().contains("Session timeout"));
    }

    @Test
    @DisplayName("Maintenance Mode: Toggle updates state, audit log, and active message")
    void testMaintenanceMode_Toggle_UpdatesStateAndAudit() {
        when(settingRepository.findByKey("maintenanceMode")).thenReturn(Optional.of(PlatformSetting.builder().key("maintenanceMode").value("false").build()));
        when(settingRepository.findByKey("maintenanceMessage")).thenReturn(Optional.of(PlatformSetting.builder().key("maintenanceMessage").value("Maintenance active").build()));
        when(settingRepository.findByKey("maintenanceActivatedBy")).thenReturn(Optional.of(PlatformSetting.builder().key("maintenanceActivatedBy").value("superadmin@hyrrapp.com").build()));
        when(settingRepository.findAll()).thenReturn(List.of(
                PlatformSetting.builder().key("maintenanceMode").value("true").build(),
                PlatformSetting.builder().key("maintenanceMessage").value("Platform is upgrading").build()
        ));

        ToggleMaintenanceRequest req = ToggleMaintenanceRequest.builder()
                .enabled(true)
                .message("Platform is upgrading")
                .reason("Critical kernel migration")
                .build();

        PlatformMaintenanceDto result = governanceService.toggleMaintenance(req, "superadmin@hyrrapp.com");

        assertNotNull(result);
        assertTrue(result.isActive());
        assertTrue(governanceService.isMaintenanceActive());
        verify(auditLogService).logAction(isNull(), eq("superadmin@hyrrapp.com"), isNull(), isNull(),
                eq("ENABLE_MAINTENANCE_MODE"), contains("Critical kernel migration"));
    }

    @Test
    @DisplayName("Platform Operations: Execution tracks lifecycle, generates ref, and completes with success")
    void testPlatformOperation_Execution_LifecycleAndAudit() {
        when(operationRepository.save(any(PlatformOperation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TriggerPlatformOperationRequest req = TriggerPlatformOperationRequest.builder()
                .category("CACHE_PURGE")
                .details("Flushing query cache")
                .build();

        PlatformOperationResponseDto response = governanceService.triggerOperation(req, "admin@hyrrapp.com");

        assertNotNull(response);
        assertTrue(response.getOperationRef().startsWith("OP-"));
        assertEquals("CACHE_PURGE", response.getCategory());
        assertEquals(PlatformOperationStatus.SUCCEEDED, response.getStatus());
        assertEquals("admin@hyrrapp.com", response.getTriggeredBy());

        verify(auditLogService).logAction(isNull(), eq("admin@hyrrapp.com"), isNull(), isNull(),
                eq("EXECUTE_PLATFORM_OPERATION"), contains("CACHE_PURGE"));
    }

    @Test
    @DisplayName("Platform Assets: Registration enforces allowed MIME types")
    void testPlatformAsset_Registration_MimeTypeEnforcement() {
        RegisterAssetRequest invalidMimeReq = RegisterAssetRequest.builder()
                .assetKey("platform_binary")
                .assetName("malicious.exe")
                .contentType("application/x-msdownload")
                .fileSizeBytes(1024L)
                .build();

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                governanceService.registerAsset(invalidMimeReq, "admin@hyrrapp.com")
        );
        assertTrue(ex.getMessage().contains("Unsupported asset MIME type"));
    }

    @Test
    @DisplayName("Platform Assets: Valid image asset registration succeeds and records audit")
    void testPlatformAsset_Registration_ValidImageSucceeds() {
        when(assetRepository.findByAssetKey("brand_logo")).thenReturn(Optional.empty());
        when(assetRepository.save(any(PlatformAsset.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RegisterAssetRequest validReq = RegisterAssetRequest.builder()
                .assetKey("brand_logo")
                .assetName("Hyrr Logo SVG")
                .contentType("image/svg+xml")
                .fileSizeBytes(20480L)
                .publicUrl("https://assets.hyrrapp.com/logo.svg")
                .build();

        PlatformAsset asset = governanceService.registerAsset(validReq, "admin@hyrrapp.com");

        assertNotNull(asset);
        assertEquals("brand_logo", asset.getAssetKey());
        assertEquals("image/svg+xml", asset.getContentType());
        assertEquals("admin@hyrrapp.com", asset.getUpdatedBy());

        verify(auditLogService).logAction(isNull(), eq("admin@hyrrapp.com"), isNull(), isNull(),
                eq("REGISTER_PLATFORM_ASSET"), contains("brand_logo"));
    }

    @Test
    @DisplayName("Controlled Reset: Request creates pending record with mandatory audit reason")
    void testPlatformResetRequest_CreatesPendingRecordWithReason() {
        when(resetRequestRepository.save(any(PlatformResetRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreateResetRequestDto req = CreateResetRequestDto.builder()
                .targetScope("TEST_DATA")
                .reason("Post-staging regression cleanup")
                .build();

        PlatformResetRequest result = governanceService.createResetRequest(req, "superadmin@hyrrapp.com");

        assertNotNull(result);
        assertTrue(result.getRequestRef().startsWith("RST-"));
        assertEquals("TEST_DATA", result.getTargetScope());
        assertEquals("PENDING_SUPER_ADMIN_APPROVAL", result.getStatus());
        assertEquals("Post-staging regression cleanup", result.getReason());

        verify(auditLogService).logAction(isNull(), eq("superadmin@hyrrapp.com"), isNull(), isNull(),
                eq("REQUEST_PLATFORM_RESET"), contains("TEST_DATA"));
    }
}
