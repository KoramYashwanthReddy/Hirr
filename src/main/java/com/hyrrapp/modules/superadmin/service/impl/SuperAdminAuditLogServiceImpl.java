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

    @jakarta.annotation.PostConstruct
    public void initSeedLogs() {
        try {
            if (auditLogRepository.count() == 0) {
                log.info("Initializing DB audit log records into super_admin_audit_logs table...");
                LocalDateTime now = LocalDateTime.now();

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(1L).actorEmail("superadmin@hyrrapp.com")
                        .targetId(482L).targetEmail("Company #482")
                        .action("MOVE_COMPANY_TO_DELETED_POOL")
                        .details("Moved company profile #482 to deleted pool due to compliance request.")
                        .ipAddress("192.168.1.10")
                        .timestamp(now.minusHours(1))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(1L).actorEmail("superadmin@hyrrapp.com")
                        .targetId(928L).targetEmail("User #928")
                        .action("USER_PERMANENTLY_PURGED")
                        .details("Permanently purged user account #928 and associated telemetry data.")
                        .ipAddress("192.168.1.10")
                        .timestamp(now.minusHours(2))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(1L).actorEmail("superadmin@hyrrapp.com")
                        .targetId(99L).targetEmail("admin.temp@hyrr.io")
                        .action("ADMIN_ROLE_REMOVED")
                        .details("Revoked Super Admin role from administrative user admin.temp@hyrr.io.")
                        .ipAddress("192.168.1.10")
                        .timestamp(now.minusHours(3))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(1L).actorEmail("koramcharanya@gmail.com")
                        .targetId(null).targetEmail("user@company.com")
                        .action("INVITATION_CREATED")
                        .details("Created new organization invitation link for user@company.com.")
                        .ipAddress("192.168.1.10")
                        .timestamp(now.minusHours(4))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(1L).actorEmail("koramcharanya@gmail.com")
                        .targetId(null).targetEmail("Users Report")
                        .action("REPORT_EXPORTED")
                        .details("Exported platform Users analytics report in CSV format.")
                        .ipAddress("192.168.1.10")
                        .timestamp(now.minusHours(5))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(1L).actorEmail("koramcharanya@gmail.com")
                        .targetId(null).targetEmail("Applications Report")
                        .action("REPORT_EXPORTED")
                        .details("Exported candidate Applications summary report in PDF format.")
                        .ipAddress("192.168.1.10")
                        .timestamp(now.minusHours(6))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(1L).actorEmail("koramcharanya@gmail.com")
                        .targetId(null).targetEmail("Interviews Report")
                        .action("REPORT_EXPORTED")
                        .details("Exported Interviews scheduling telemetry report.")
                        .ipAddress("192.168.1.10")
                        .timestamp(now.minusHours(7))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(1L).actorEmail("koramcharanya@gmail.com")
                        .targetId(null).targetEmail("Jobs Report")
                        .action("REPORT_EXPORTED")
                        .details("Exported active Jobs listings report.")
                        .ipAddress("192.168.1.10")
                        .timestamp(now.minusHours(8))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(1L).actorEmail("koramcharanya@gmail.com")
                        .targetId(null).targetEmail(null)
                        .action("USER_LOGIN")
                        .details("User logged in successfully via email and password authentication.")
                        .ipAddress("192.168.1.10")
                        .timestamp(now.minusHours(9))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(2L).actorEmail("koramsuguna@gmail.com")
                        .targetId(33L).targetEmail("user33@hyrr.io")
                        .action("USER_UPDATE")
                        .details("Updated user profile contact details and address preferences.")
                        .ipAddress("192.168.1.14")
                        .timestamp(now.minusHours(10))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(null).actorEmail("system@hyrr.io")
                        .targetId(null).targetEmail("System Settings")
                        .action("CONFIGURATION_CHANGED")
                        .details("Automation engine configuration settings modified globally.")
                        .ipAddress("127.0.0.1")
                        .timestamp(now.minusHours(12))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(3L).actorEmail("yashwanth@hyrr.io")
                        .targetId(101L).targetEmail("Job #101")
                        .action("APPLICATION_CREATE")
                        .details("New candidate job application created for Job #101.")
                        .ipAddress("192.168.1.88")
                        .timestamp(now.minusHours(14))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(1L).actorEmail("koramcharanya@gmail.com")
                        .targetId(55L).targetEmail("Interview #55")
                        .action("INTERVIEW_SCHEDULED")
                        .details("Interview scheduled with 2 candidates for Senior Developer role.")
                        .ipAddress("192.168.1.10")
                        .timestamp(now.minusHours(16))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(4L).actorEmail("rahul.mehta@hyrr.io")
                        .targetId(28L).targetEmail("user28@hyrr.io")
                        .action("ROLE_CHANGED")
                        .details("Changed user role from USER to RECRUITER.")
                        .ipAddress("192.168.1.42")
                        .timestamp(now.minusHours(18))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(null).actorEmail("system@hyrr.io")
                        .targetId(null).targetEmail(null)
                        .action("SECURITY_FAILED_LOGIN")
                        .details("Invalid credentials attempt recorded from IP 192.168.1.110.")
                        .ipAddress("192.168.1.110")
                        .timestamp(now.minusHours(20))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(5L).actorEmail("priya.nair@hyrr.io")
                        .targetId(442L).targetEmail("Application #442")
                        .action("APPLICATION_UPDATE")
                        .details("Updated application status to Under Review.")
                        .ipAddress("192.168.1.53")
                        .timestamp(now.minusHours(22))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(null).actorEmail("bot@hyrr.io")
                        .targetId(5L).targetEmail("Rule #5")
                        .action("AUTOMATION_RULE_EXECUTED")
                        .details("Automatic email notification dispatched by Automation Rule #5.")
                        .ipAddress("127.0.0.1")
                        .timestamp(now.minusHours(24))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(1L).actorEmail("superadmin@hyrrapp.com")
                        .targetId(1L).targetEmail("admin@acme.com")
                        .action("COMPANY_VERIFICATION")
                        .details("Verification approved for company Acme Tech Pvt Ltd")
                        .ipAddress("192.168.1.10")
                        .timestamp(now.minusDays(2))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(2L).actorEmail("superadmin@hyrrapp.com")
                        .targetId(4L).targetEmail("contact@techsphere.co")
                        .action("COMPANY_REGISTRATION")
                        .details("Submitted for verification: TechSphere")
                        .ipAddress("192.168.1.14")
                        .timestamp(now.minusDays(3))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(null).actorEmail("system@hyrr.io")
                        .targetId(6L).targetEmail("admin@cloudmatrix.io")
                        .action("COMPANY_STATUS_UPDATE")
                        .details("Company status updated to Inactive: CloudMatrix")
                        .ipAddress("127.0.0.1")
                        .timestamp(now.minusDays(4))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(3L).actorEmail("yashwanth@hyrr.io")
                        .targetId(7L).targetEmail("admin@datanest.ai")
                        .action("COMPANY_UPDATE")
                        .details("Company profile details updated: DataNest")
                        .ipAddress("192.168.1.88")
                        .timestamp(now.minusDays(5))
                        .build());

                auditLogRepository.save(SuperAdminAuditLog.builder()
                        .actorId(1L).actorEmail("superadmin@hyrrapp.com")
                        .targetId(8L).targetEmail("contact@brightminds.in")
                        .action("COMPANY_REGISTRATION")
                        .details("New company registered: Bright Minds")
                        .ipAddress("192.168.1.10")
                        .timestamp(now.minusDays(6))
                        .build());

                log.info("Successfully seeded super_admin_audit_logs DB table with comprehensive events.");
            }
        } catch (Exception e) {
            log.warn("Could not seed initial audit log records: {}", e.getMessage());
        }
    }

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
    @Transactional
    public PageResponse<AuditLogResponse> getAuditLogs(int page, int size, String query, String action, String type, String actor) {
        if (auditLogRepository.count() == 0) {
            initSeedLogs();
        }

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
                        if (!derivedType.equalsIgnoreCase(type.trim()) && (logRes.getAction() == null || !logRes.getAction().toUpperCase().contains(type.trim().toUpperCase()))) {
                            return false;
                        }
                    }
                    if (actor != null && !actor.trim().isEmpty() && !"all".equalsIgnoreCase(actor.trim())) {
                        String actorRole = deriveActorRole(logRes.getActorEmail());
                        String actorEmail = logRes.getActorEmail() != null ? logRes.getActorEmail().toLowerCase() : "";
                        String paramLower = actor.trim().toLowerCase();
                        if (!actorRole.equalsIgnoreCase(paramLower) && !actorEmail.contains(paramLower)) {
                            return false;
                        }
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
    @Transactional
    public AuditLogStatsResponse getAuditLogStats() {
        if (auditLogRepository.count() == 0) {
            initSeedLogs();
        }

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
        if (u.contains("COMPANY")) {
            return "Company";
        }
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
