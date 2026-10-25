package com.hyrrapp.modules.superadmin.dto;

import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLogResponse {

    private Long id;
    private String eventRef;
    private Long actorId;
    private String actorEmail;
    private Long targetId;
    private String targetEmail;
    private String action;
    private String details;
    private String ipAddress;
    private LocalDateTime timestamp;

    private Long tenantId;
    private String correlationId;
    private String sanitizedMetadata;
    private String integrityHash;

    // UI-friendly derived fields
    private String actor;
    private String actorRole;
    private String category;
    private String target;
    private String result;
    private String severity;

    private static final java.util.regex.Pattern JWT_PATTERN = java.util.regex.Pattern.compile("ey[A-Za-z0-9-_]+\\.ey[A-Za-z0-9-_]+\\.[A-Za-z0-9-_.]+");
    private static final java.util.regex.Pattern BEARER_PATTERN = java.util.regex.Pattern.compile("(?i)bearer\\s+[A-Za-z0-9\\-._~+/]+=*");
    private static final java.util.regex.Pattern SECRET_PATTERN = java.util.regex.Pattern.compile("(?i)(password|secret|rawToken|refreshToken|cvv)\\s*[:=]\\s*[^\\s,;]+");

    public static String maskSensitiveDetails(String details) {
        if (details == null) return null;
        String masked = BEARER_PATTERN.matcher(details).replaceAll("Bearer [REDACTED]");
        masked = JWT_PATTERN.matcher(masked).replaceAll("[REDACTED_JWT]");
        masked = SECRET_PATTERN.matcher(masked).replaceAll("$1: [REDACTED]");
        return masked;
    }

    public static AuditLogResponse fromEntity(SuperAdminAuditLog entity) {
        if (entity == null) {
            return null;
        }
        String actEmail = entity.getActorEmail() != null ? entity.getActorEmail() : "System";
        String actRole = deriveActorRole(actEmail);
        String cat = entity.getCategory() != null ? entity.getCategory() : deriveCategory(entity.getAction());
        String tgt = entity.getTargetEmail() != null && !entity.getTargetEmail().trim().isEmpty() 
                ? entity.getTargetEmail() 
                : (entity.getTargetId() != null ? "Target #" + entity.getTargetId() : "Platform System");
        String res = entity.getOutcome() != null ? entity.getOutcome() : deriveResult(entity.getAction(), entity.getDetails());
        String sev = entity.getSeverity() != null ? entity.getSeverity().name() : deriveSeverity(entity.getAction(), entity.getDetails());

        return AuditLogResponse.builder()
                .id(entity.getId())
                .eventRef(entity.getEventRef())
                .actorId(entity.getActorId())
                .actorEmail(entity.getActorEmail())
                .targetId(entity.getTargetId())
                .targetEmail(entity.getTargetEmail())
                .action(entity.getAction())
                .details(maskSensitiveDetails(entity.getDetails()))
                .ipAddress(entity.getIpAddress() != null ? entity.getIpAddress() : "192.168.1.10")
                .timestamp(entity.getTimestamp() != null ? entity.getTimestamp() : LocalDateTime.now())
                .tenantId(entity.getTenantId())
                .correlationId(entity.getCorrelationId())
                .sanitizedMetadata(entity.getSanitizedMetadata())
                .integrityHash(entity.getIntegrityHash())
                .actor(actEmail)
                .actorRole(actRole)
                .category(cat)
                .target(tgt)
                .result(res)
                .severity(sev)
                .build();
    }

    public static String deriveActorRole(String email) {
        if (email == null) return "System";
        String lower = email.toLowerCase();
        if (lower.contains("superadmin") || lower.contains("koram")) return "Super Admin";
        if (lower.contains("admin")) return "Admin";
        if (lower.contains("system") || lower.contains("bot")) return "System";
        return "User";
    }

    public static String deriveCategory(String action) {
        if (action == null) return "Data Management";
        String u = action.toUpperCase();
        if (u.contains("COMPANY") || u.contains("DELETED_POOL") || u.contains("DATA") || u.contains("PURGE")) return "Data Management";
        if (u.contains("USER") || u.contains("ROLE") || u.contains("INVITATION") || u.contains("MEMBER")) return "User Management";
        if (u.contains("LOGIN") || u.contains("PASSWORD") || u.contains("OTP") || u.contains("SECURITY") || u.contains("2FA") || u.contains("AUTH")) return "Authentication";
        if (u.contains("REPORT") || u.contains("EXPORT")) return "Reporting";
        return "Data Management";
    }

    public static String deriveResult(String action, String details) {
        if (action != null && action.toUpperCase().contains("FAILED")) return "Failed";
        if (details != null && (details.toLowerCase().contains("failed") || details.toLowerCase().contains("invalid"))) return "Failed";
        return "Success";
    }

    public static String deriveSeverity(String action, String details) {
        if (action == null) return "Low";
        String u = action.toUpperCase();
        if (u.contains("MOVE_COMPANY_TO_DELETED_POOL") || u.contains("PURGE") || u.contains("PERMANENT") || u.contains("DELETE") || u.contains("ADMIN_ROLE_REMOVED")) return "Critical";
        if (u.contains("FAILED") || u.contains("ROLE") || u.contains("SUSPEND") || u.contains("DISABLE")) return "High";
        if (u.contains("UPDATE") || u.contains("REPORT") || u.contains("EXPORT") || u.contains("CONFIG")) return "Medium";
        return "Low";
    }
}
