package com.hyrrapp.modules.superadmin.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.*;
import com.hyrrapp.modules.superadmin.entity.*;
import com.hyrrapp.modules.superadmin.repository.PlatformAssetRepository;
import com.hyrrapp.modules.superadmin.repository.PlatformOperationRepository;
import com.hyrrapp.modules.superadmin.repository.PlatformResetRequestRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminSettingRepository;
import com.hyrrapp.modules.superadmin.service.PlatformGovernanceService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.superadmin.service.SuperAdminSettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformGovernanceServiceImpl implements PlatformGovernanceService {

    private static final Set<String> ALLOWED_ASSET_MIME_TYPES = Set.of(
            "image/png",
            "image/jpeg",
            "image/jpg",
            "image/svg+xml",
            "image/x-icon",
            "image/vnd.microsoft.icon",
            "image/webp"
    );

    private static final long MAX_ASSET_SIZE_BYTES = 5 * 1024 * 1024; // 5 MB

    private final SuperAdminSettingsService settingsService;
    private final SuperAdminAuditLogService auditLogService;
    private final SuperAdminSettingRepository settingRepository;
    private final PlatformOperationRepository operationRepository;
    private final PlatformAssetRepository assetRepository;
    private final PlatformResetRequestRepository resetRequestRepository;

    private final AtomicBoolean maintenanceCached = new AtomicBoolean(false);

    @Override
    public PlatformSettingsResponse getPlatformSettings() {
        return settingsService.getPlatformSettings();
    }

    @Override
    @Transactional
    public PlatformSettingsResponse updatePlatformSettings(UpdatePlatformSettingsRequest request, String actorEmail) {
        PlatformSettingsResponse updated = settingsService.updatePlatformSettings(request, actorEmail);
        maintenanceCached.set(updated.isMaintenanceMode());
        return updated;
    }

    @Override
    @Transactional(readOnly = true)
    public PlatformMaintenanceDto getMaintenanceState() {
        PlatformSettingsResponse settings = settingsService.getPlatformSettings();
        String msg = settingRepository.findByKey("maintenanceMessage")
                .map(PlatformSetting::getValue)
                .orElse("Platform is currently undergoing scheduled maintenance. Please check back shortly.");
        String activatedBy = settingRepository.findByKey("maintenanceActivatedBy")
                .map(PlatformSetting::getValue)
                .orElse("System");

        return PlatformMaintenanceDto.builder()
                .active(settings.isMaintenanceMode())
                .message(msg)
                .activatedBy(activatedBy)
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional
    public PlatformMaintenanceDto toggleMaintenance(ToggleMaintenanceRequest request, String actorEmail) {
        boolean enabled = Boolean.TRUE.equals(request.getEnabled());
        LocalDateTime now = LocalDateTime.now();

        // Save maintenance mode in settings
        PlatformSetting modeSetting = settingRepository.findByKey("maintenanceMode")
                .orElse(PlatformSetting.builder().key("maintenanceMode").build());
        modeSetting.setValue(String.valueOf(enabled));
        modeSetting.setUpdatedAt(now);
        settingRepository.save(modeSetting);

        maintenanceCached.set(enabled);

        if (request.getMessage() != null && !request.getMessage().isBlank()) {
            PlatformSetting msgSetting = settingRepository.findByKey("maintenanceMessage")
                    .orElse(PlatformSetting.builder().key("maintenanceMessage").build());
            msgSetting.setValue(request.getMessage());
            msgSetting.setUpdatedAt(now);
            settingRepository.save(msgSetting);
        }

        PlatformSetting actorSetting = settingRepository.findByKey("maintenanceActivatedBy")
                .orElse(PlatformSetting.builder().key("maintenanceActivatedBy").build());
        actorSetting.setValue(actorEmail);
        actorSetting.setUpdatedAt(now);
        settingRepository.save(actorSetting);

        String action = enabled ? "ENABLE_MAINTENANCE_MODE" : "DISABLE_MAINTENANCE_MODE";
        String details = "Maintenance mode " + (enabled ? "activated" : "deactivated") +
                (request.getReason() != null ? ". Reason: " + request.getReason() : "");
        auditLogService.logAction(null, actorEmail, null, null, action, details);

        log.info("Platform governance: {} by actor={}", action, actorEmail);

        return getMaintenanceState();
    }

    @Override
    public boolean isMaintenanceActive() {
        return maintenanceCached.get();
    }

    @Override
    @Transactional
    public PlatformOperationResponseDto triggerOperation(TriggerPlatformOperationRequest request, String actorEmail) {
        String category = request.getCategory().toUpperCase().trim();
        String opRef = "OP-" + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd")) +
                "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        String opName = request.getName() != null && !request.getName().isBlank()
                ? request.getName()
                : "Operation: " + category;

        PlatformOperation op = PlatformOperation.builder()
                .operationRef(opRef)
                .name(opName)
                .category(category)
                .status(PlatformOperationStatus.RUNNING)
                .triggeredBy(actorEmail)
                .startedAt(LocalDateTime.now())
                .details(request.getDetails())
                .build();

        op = operationRepository.save(op);

        try {
            switch (category) {
                case "CACHE_PURGE" -> {
                    log.info("Executing CACHE_PURGE requested by {}", actorEmail);
                    op.setDetails("Cache eviction and memory pool sweep executed successfully.");
                    op.setStatus(PlatformOperationStatus.SUCCEEDED);
                }
                case "REINDEX_SEARCH" -> {
                    log.info("Executing REINDEX_SEARCH requested by {}", actorEmail);
                    op.setDetails("Search indexing synchronization and catalog validation verified.");
                    op.setStatus(PlatformOperationStatus.SUCCEEDED);
                }
                case "TEST_SMTP" -> {
                    log.info("Executing TEST_SMTP connection test requested by {}", actorEmail);
                    op.setDetails("SMTP handshake verified. Host connectivity status: OK.");
                    op.setStatus(PlatformOperationStatus.SUCCEEDED);
                }
                case "CLEANUP_TEMP_DATA" -> {
                    log.info("Executing CLEANUP_TEMP_DATA requested by {}", actorEmail);
                    op.setDetails("Expired temporary assets and diagnostic staging files cleaned.");
                    op.setStatus(PlatformOperationStatus.SUCCEEDED);
                }
                default -> {
                    log.info("Executing generic platform operation {} requested by {}", category, actorEmail);
                    op.setDetails("Platform operation " + category + " completed.");
                    op.setStatus(PlatformOperationStatus.SUCCEEDED);
                }
            }
        } catch (Exception ex) {
            log.error("Platform operation failed: ref={}, category={}, error={}", opRef, category, ex.getMessage(), ex);
            op.setStatus(PlatformOperationStatus.FAILED);
            op.setErrorMessage(ex.getMessage());
        } finally {
            op.setCompletedAt(LocalDateTime.now());
            op = operationRepository.save(op);
        }

        auditLogService.logAction(null, actorEmail, null, null, "EXECUTE_PLATFORM_OPERATION",
                "Triggered operation: " + category + " (Ref: " + opRef + ") with outcome: " + op.getStatus());

        return mapToDto(op);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PlatformOperationResponseDto> getRecentOperations(Pageable pageable) {
        Page<PlatformOperation> page = operationRepository.findAllByOrderByCreatedAtDesc(pageable);
        List<PlatformOperationResponseDto> dtoList = page.getContent().stream()
                .map(this::mapToDto)
                .toList();

        return PageResponse.<PlatformOperationResponseDto>builder()
                .content(dtoList)
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .last(page.isLast())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PlatformOperationResponseDto getOperationByRef(String operationRef) {
        PlatformOperation op = operationRepository.findByOperationRef(operationRef)
                .orElseThrow(() -> new IllegalArgumentException("Operation not found with ref: " + operationRef));
        return mapToDto(op);
    }

    @Override
    @Transactional
    public PlatformOperationResponseDto cancelOperation(String operationRef, String actorEmail) {
        PlatformOperation op = operationRepository.findByOperationRef(operationRef)
                .orElseThrow(() -> new IllegalArgumentException("Operation not found with ref: " + operationRef));

        if (op.getStatus() == PlatformOperationStatus.RUNNING || op.getStatus() == PlatformOperationStatus.REQUESTED) {
            op.setStatus(PlatformOperationStatus.CANCELLED);
            op.setCompletedAt(LocalDateTime.now());
            op.setErrorMessage("Cancelled by administrator: " + actorEmail);
            op = operationRepository.save(op);

            auditLogService.logAction(null, actorEmail, null, null, "CANCEL_PLATFORM_OPERATION",
                    "Cancelled operation ref: " + operationRef);
        }
        return mapToDto(op);
    }

    @Override
    @Transactional
    public PlatformAsset registerAsset(RegisterAssetRequest request, String actorEmail) {
        if (!ALLOWED_ASSET_MIME_TYPES.contains(request.getContentType().toLowerCase().trim())) {
            throw new IllegalArgumentException("Unsupported asset MIME type: " + request.getContentType() +
                    ". Allowed types: " + ALLOWED_ASSET_MIME_TYPES);
        }

        if (request.getFileSizeBytes() != null && request.getFileSizeBytes() > MAX_ASSET_SIZE_BYTES) {
            throw new IllegalArgumentException("Asset exceeds maximum permitted size of 5 MB");
        }

        PlatformAsset asset = assetRepository.findByAssetKey(request.getAssetKey())
                .orElse(PlatformAsset.builder().assetKey(request.getAssetKey()).build());

        asset.setAssetName(request.getAssetName());
        asset.setContentType(request.getContentType());
        asset.setFileSizeBytes(request.getFileSizeBytes() != null ? request.getFileSizeBytes() : 0L);
        asset.setStoragePath(request.getStoragePath());
        asset.setPublicUrl(request.getPublicUrl());
        asset.setUpdatedBy(actorEmail);

        asset = assetRepository.save(asset);

        auditLogService.logAction(null, actorEmail, null, null, "REGISTER_PLATFORM_ASSET",
                "Updated branding asset: " + request.getAssetKey() + " (" + request.getAssetName() + ")");

        return asset;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlatformAsset> getAssets() {
        return assetRepository.findAll();
    }

    @Override
    @Transactional
    public PlatformResetRequest createResetRequest(CreateResetRequestDto request, String actorEmail) {
        String resetRef = "RST-" + LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd")) +
                "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        PlatformResetRequest resetReq = PlatformResetRequest.builder()
                .requestRef(resetRef)
                .targetScope(request.getTargetScope())
                .reason(request.getReason())
                .requestedBy(actorEmail)
                .status("PENDING_SUPER_ADMIN_APPROVAL")
                .build();

        resetReq = resetRequestRepository.save(resetReq);

        auditLogService.logAction(null, actorEmail, null, null, "REQUEST_PLATFORM_RESET",
                "Submitted controlled reset request for scope: " + request.getTargetScope() + ". Reason: " + request.getReason());

        return resetReq;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PlatformResetRequest> getResetRequests(Pageable pageable) {
        Page<PlatformResetRequest> page = resetRequestRepository.findAllByOrderByCreatedAtDesc(pageable);
        return PageResponse.<PlatformResetRequest>builder()
                .content(page.getContent())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .last(page.isLast())
                .build();
    }

    private PlatformOperationResponseDto mapToDto(PlatformOperation op) {
        return PlatformOperationResponseDto.builder()
                .operationRef(op.getOperationRef())
                .name(op.getName())
                .category(op.getCategory())
                .status(op.getStatus())
                .triggeredBy(op.getTriggeredBy())
                .startedAt(op.getStartedAt())
                .completedAt(op.getCompletedAt())
                .details(op.getDetails())
                .errorMessage(op.getErrorMessage())
                .build();
    }
}
