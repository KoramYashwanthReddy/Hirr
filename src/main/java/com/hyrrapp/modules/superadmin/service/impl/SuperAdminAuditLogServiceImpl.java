package com.hyrrapp.modules.superadmin.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.superadmin.dto.AuditLogStatsResponse;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SuperAdminAuditLogServiceImpl implements SuperAdminAuditLogService {

    private final SuperAdminAuditLogRepository auditLogRepository;

    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void logAction(Long actorId, String actorEmail, Long targetId, String targetEmail, String action, String details) {
        try {
            SuperAdminAuditLog logEntity = SuperAdminAuditLog.builder()
                    .actorId(actorId)
                    .actorEmail(actorEmail != null ? actorEmail : "SYSTEM")
                    .targetId(targetId)
                    .targetEmail(targetEmail)
                    .action(action)
                    .details(details)
                    .ipAddress("192.168.1.10")
                    .timestamp(LocalDateTime.now())
                    .build();

            auditLogRepository.save(logEntity);
            log.info("SUPER_ADMIN AUDIT LOG | Action: {} | Actor: {} | Target: {}", action, actorEmail, targetEmail);
        } catch (Exception e) {
            log.error("Failed to persist super admin audit log for action: {}", action, e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getAuditLogs(Pageable pageable) {
        Page<SuperAdminAuditLog> page = auditLogRepository.findAllByOrderByTimestampDesc(pageable);
        return PageResponse.of(page, AuditLogResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> getAuditLogs(int page, int size, String query, String action, String type, String actor) {
        Pageable pageable = PageRequest.of(page, size);
        Page<SuperAdminAuditLog> logPage;

        boolean hasQuery = query != null && !query.trim().isEmpty();
        boolean hasAction = action != null && !action.trim().isEmpty() && !"all".equalsIgnoreCase(action.trim());

        if (hasQuery || hasAction) {
            logPage = auditLogRepository.searchAuditLogs(
                    hasQuery ? query.trim() : null,
                    hasAction ? action.trim() : null,
                    pageable
            );
        } else {
            logPage = auditLogRepository.findAllByOrderByTimestampDesc(pageable);
        }

        List<AuditLogResponse> filteredContent = logPage.getContent().stream()
                .map(AuditLogResponse::fromEntity)
                .filter(logRes -> {
                    if (type != null && !type.trim().isEmpty() && !"all".equalsIgnoreCase(type.trim())) {
                        String derivedType = deriveType(logRes.getAction());
                        if (!derivedType.equalsIgnoreCase(type.trim())) return false;
                    }
                    if (actor != null && !actor.trim().isEmpty() && !"all".equalsIgnoreCase(actor.trim())) {
                        String actorRole = deriveActorRole(logRes.getActorEmail());
                        if (!actorRole.equalsIgnoreCase(actor.trim())) return false;
                    }
                    return true;
                })
                .collect(Collectors.toList());

        return PageResponse.<AuditLogResponse>builder()
                .content(filteredContent)
                .page(logPage.getNumber())
                .size(logPage.getSize())
                .totalElements(logPage.getTotalElements())
                .totalPages(logPage.getTotalPages())
                .last(logPage.isLast())
                .first(logPage.isFirst())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public AuditLogStatsResponse getAuditLogStats() {
        List<SuperAdminAuditLog> allLogs = auditLogRepository.findAll();
        long totalLogs = allLogs.size();

        long securityEvents = allLogs.stream()
                .filter(l -> isSecurityEvent(l.getAction()))
                .count();

        long adminActions = allLogs.stream()
                .filter(l -> isAdminAction(l.getAction()))
                .count();

        long criticalEvents = allLogs.stream()
                .filter(l -> isCriticalEvent(l.getAction()))
                .count();

        return AuditLogStatsResponse.builder()
                .totalLogs(totalLogs)
                .securityEvents(securityEvents)
                .adminActions(adminActions)
                .criticalEvents(criticalEvents)
                .build();
    }

    private String deriveType(String action) {
        if (action == null) return "System";
        String u = action.toUpperCase();
        if (u.contains("LOGIN") || u.contains("PASSWORD") || u.contains("OTP") || u.contains("SECURITY") || u.contains("2FA")) {
            return "Security";
        }
        if (u.contains("ADMIN")) {
            return "Admin";
        }
        if (u.contains("USER")) {
            return "User";
        }
        return "System";
    }

    private String deriveActorRole(String actorEmail) {
        if (actorEmail == null) return "System";
        String lower = actorEmail.toLowerCase();
        if (lower.contains("superadmin")) return "Super Admin";
        if (lower.contains("admin")) return "Admin";
        return "User";
    }

    private boolean isSecurityEvent(String action) {
        if (action == null) return false;
        String u = action.toUpperCase();
        return u.contains("LOGIN") || u.contains("PASSWORD") || u.contains("OTP") || u.contains("SECURITY") || u.contains("2FA");
    }

    private boolean isAdminAction(String action) {
        if (action == null) return true;
        String u = action.toUpperCase();
        return u.contains("USER_") || u.contains("ADMIN_") || u.contains("ROLE_") || u.contains("CREATE") || u.contains("DELETE") || u.contains("SUSPEND") || u.contains("ACTIVATE");
    }

    private boolean isCriticalEvent(String action) {
        if (action == null) return false;
        String u = action.toUpperCase();
        return u.contains("DELETE") || u.contains("FAILED") || u.contains("DEMOTE") || u.contains("DISABLE");
    }

    @Override
    @Transactional
    public void deleteAuditLog(Long id) {
        if (!auditLogRepository.existsById(id)) {
            throw new IllegalArgumentException("Audit log not found with ID: " + id);
        }
        auditLogRepository.deleteById(id);
        log.info("SUPER_ADMIN AUDIT LOG | Deleted audit log ID: {}", id);
    }
}
