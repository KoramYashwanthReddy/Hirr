package com.hyrrapp.modules.billing.security.protection;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.entity.SecretRotationHistoryEntity;
import com.hyrrapp.modules.billing.repository.SecretRotationHistoryRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Super Admin controller for managing system secrets, data protection, and redaction diagnostics.
 * Strictly enforces that raw secret values are NEVER exposed via GET or response payloads.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/security/secrets")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminSecretsController {

    private final SecretValidationService validationService;
    private final SecretRotationService rotationService;
    private final SensitiveDataRedactor redactor;
    private final SecretRotationHistoryRepository rotationRepository;

    public SuperAdminSecretsController(
            SecretValidationService validationService,
            SecretRotationService rotationService,
            SensitiveDataRedactor redactor,
            SecretRotationHistoryRepository rotationRepository) {
        this.validationService = validationService;
        this.rotationService = rotationService;
        this.redactor = redactor;
        this.rotationRepository = rotationRepository;
    }

    /**
     * Retrieves the inventory of system secrets with safe status metadata (zero raw secrets).
     */
    @GetMapping("/inventory")
    public ResponseEntity<ApiResponse<List<SecretInventoryItemDto>>> getSecretInventory() {
        List<SecretInventoryItemDto> inventory = validationService.getSecretInventory();
        return ResponseEntity.ok(ApiResponse.success(inventory));
    }

    /**
     * Executes a validation sweep across all system secrets and returns a readiness report.
     */
    @PostMapping("/validate")
    public ResponseEntity<ApiResponse<SecretValidationReportDto>> validateAllSecrets() {
        SecretValidationReportDto report = validationService.validateAllSecrets();
        return ResponseEntity.ok(ApiResponse.success("Secret validation sweep completed", report));
    }

    /**
     * Executes a controlled administrative secret rotation.
     */
    @PostMapping("/rotate")
    public ResponseEntity<ApiResponse<SecretRotationResultDto>> rotateSecret(
            @RequestBody SecretRotationRequest request,
            Authentication authentication) {
        String actorEmail = authentication != null ? authentication.getName() : "superadmin@hyrrapp.com";
        SecretRotationResultDto result = rotationService.rotateSecret(request, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Secret rotated and encrypted successfully", result));
    }

    /**
     * Safe diagnostic preview tool for testing sensitive-data redaction.
     */
    @PostMapping("/redact-preview")
    public ResponseEntity<ApiResponse<RedactPreviewResponse>> previewRedaction(@RequestBody RedactPreviewRequest request) {
        if (request == null || request.getRawText() == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("rawText cannot be null"));
        }

        String raw = request.getRawText();
        String redacted = request.isJsonMode() ? redactor.redactJson(raw) : redactor.redact(raw);
        boolean altered = !raw.equals(redacted);

        RedactPreviewResponse response = RedactPreviewResponse.builder()
                .originalLength(String.valueOf(raw.length()))
                .redactedOutput(redacted)
                .redactionOccurred(altered)
                .build();

        return ResponseEntity.ok(ApiResponse.success(response));
    }

    /**
     * Retrieves recent secret rotation history.
     */
    @GetMapping("/rotation-history")
    public ResponseEntity<ApiResponse<List<SecretRotationHistoryEntity>>> getRotationHistory() {
        List<SecretRotationHistoryEntity> history = rotationRepository.findTop10ByOrderByCreatedAtDesc();
        return ResponseEntity.ok(ApiResponse.success(history));
    }
}
