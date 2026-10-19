package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.entity.CalendarReminderStatus;
import com.hyrrapp.modules.calendar.metrics.CalendarOperationalMetrics;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarReminderRepository;
import com.hyrrapp.modules.calendar.scheduler.CalendarReminderScheduler;
import com.hyrrapp.modules.calendar.service.CalendarDegradationService;
import com.hyrrapp.modules.calendar.service.CalendarDisasterRecoveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/calendar/operations")
@RequiredArgsConstructor
public class CalendarOperationsController {

    private final CalendarDisasterRecoveryService drService;
    private final CalendarDegradationService degradationService;
    private final CalendarOperationalMetrics metrics;
    private final CalendarEventRepository eventRepository;
    private final CalendarReminderRepository reminderRepository;
    private final CalendarReminderScheduler reminderScheduler;

    @GetMapping("/health")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CalendarOperationsDashboardDto>> getOperationsHealth() {
        long events = eventRepository.count();
        long pending = reminderRepository.countByStatusIn(List.of(CalendarReminderStatus.PENDING, CalendarReminderStatus.RETRY_PENDING));
        long failed = reminderRepository.countByStatus(CalendarReminderStatus.FAILED);
        int schedulerFailures = reminderScheduler.getConsecutiveFailures();

        Map<CalendarProvider, ProviderCircuitBreakerStateDto> circuitBreakers = degradationService.getCircuitBreakerStatuses();
        boolean anyCircuitOpen = circuitBreakers.values().stream().anyMatch(cb -> "CIRCUIT_OPEN".equals(cb.getState()));

        String status = (schedulerFailures >= 5 || anyCircuitOpen) ? "DEGRADED" : "OPERATIONAL";

        CalendarOperationsDashboardDto dashboard = CalendarOperationsDashboardDto.builder()
                .operationalStatus(status)
                .totalEventsCount(events)
                .pendingRemindersCount(pending)
                .failedRemindersCount(failed)
                .schedulerConsecutiveFailures(schedulerFailures)
                .lastSchedulerRun(reminderScheduler.getLastExecutionTime())
                .targetRtoMinutes(15)
                .targetRpoMinutes(5)
                .disasterRecoveryTier("TIER_1_CRITICAL")
                .backupIntegrityVerified(metrics.getBackupVerificationStatus() == 1)
                .circuitBreakers(circuitBreakers)
                .timestamp(LocalDateTime.now())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Calendar operational health dashboard retrieved", dashboard));
    }

    @GetMapping("/dr/plan")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CalendarDisasterRecoveryPlanDto>> getDisasterRecoveryPlan(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarDisasterRecoveryPlanDto plan = drService.getDisasterRecoveryPlan(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery plan retrieved", plan));
    }

    @PostMapping("/dr/verify-backup")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CalendarBackupVerificationResultDto>> verifyBackupIntegrity(
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarBackupVerificationResultDto result = drService.verifyBackupIntegrity(userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Backup verification integrity audit completed", result));
    }

    @PostMapping("/dr/simulate")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CalendarDisasterRecoverySimulationResultDto>> simulateRecoveryScenario(
            @RequestParam(required = false, defaultValue = "DATABASE_FAILOVER") String scenario,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarDisasterRecoverySimulationResultDto sim = drService.simulateRecoveryScenario(scenario, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Disaster recovery simulation completed", sim));
    }

    @PostMapping("/circuit-breaker/reset")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<String>> resetCircuitBreaker(
            @RequestParam CalendarProvider provider
    ) {
        degradationService.resetCircuitBreaker(provider);
        return ResponseEntity.ok(ApiResponse.success(String.format("Circuit breaker for provider %s successfully reset", provider), "HEALTHY"));
    }

    @GetMapping("/runbooks")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<List<String>>> getRunbooksIndex() {
        List<String> runbooks = List.of(
                "RUNBOOK 1: Calendar API Latency & 5xx Error Rate Spikes",
                "RUNBOOK 2: High Concurrency Scheduling Conflicts & Double-Booking",
                "RUNBOOK 3: Reminder Queue Backlog & Worker Recovery",
                "RUNBOOK 4: External Sync Outage & Circuit Breaker Activation",
                "RUNBOOK 5: Workflow Automation Failure & Dead-Letter Processing",
                "RUNBOOK 6: Database Connection Exhaustion & Locking Diagnostics",
                "RUNBOOK 7: Disaster Recovery, Backup Restoration & Verification",
                "RUNBOOK 8: Security & Cross-Tenant Incident Containment",
                "RUNBOOK 9: Deployment Rollback & Zero-Downtime Migration Safety",
                "RUNBOOK 10: Operational Post-Deployment Smoke Verification Checklist"
        );
        return ResponseEntity.ok(ApiResponse.success("Operational runbooks catalog retrieved", runbooks));
    }
}
