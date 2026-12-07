package com.hyrrapp.common.iam.analytics;

import com.hyrrapp.common.audit.repository.AuditPlatformEventRepository;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static com.hyrrapp.common.iam.analytics.AuthorizationActivityModels.*;

@Service
@RequiredArgsConstructor
public class AuthorizationActivityService {
    private final AuditPlatformEventRepository events;
    private final TenantAuthorizationService tenants;

    @Transactional(readOnly = true)
    public ActivityResponse activity(Long companyId, Instant fromTime, Instant toTime, UserPrincipal actor) {
        Instant end = toTime == null ? Instant.now() : toTime;
        Instant start = fromTime == null ? end.minus(Duration.ofDays(7)) : fromTime;
        if (!start.isBefore(end) || Duration.between(start, end).compareTo(Duration.ofDays(90)) > 0) {
            throw new BadRequestException("Analytics range must be greater than zero and at most 90 days");
        }
        requireReadAuthority(companyId, actor);

        List<OutcomeCount> outcomes = new ArrayList<>();
        long allowed = 0;
        long denied = 0;
        long other = 0;
        for (Object[] row : events.authorizationOutcomeCounts(companyId, start, end)) {
            String outcome = (String) row[0];
            long count = ((Number) row[1]).longValue();
            outcomes.add(new OutcomeCount(outcome, count));
            if (isAllowed(outcome)) allowed += count;
            else if (isDenied(outcome)) denied += count;
            else other += count;
        }

        Map<LocalDate, long[]> byDay = new TreeMap<>();
        for (Object[] row : events.authorizationDailyCounts(companyId, start, end)) {
            LocalDate day = ((Date) row[0]).toLocalDate();
            String outcome = (String) row[1];
            long[] counts = byDay.computeIfAbsent(day, ignored -> new long[3]);
            counts[isAllowed(outcome) ? 0 : isDenied(outcome) ? 1 : 2] += ((Number) row[2]).longValue();
        }
        List<DailyCount> daily = byDay.entrySet().stream()
                .map(entry -> new DailyCount(entry.getKey(), entry.getValue()[0],
                        entry.getValue()[1], entry.getValue()[2]))
                .toList();
        List<SourceCount> sources = events.authorizationSourceCounts(companyId, start, end).stream()
                .map(row -> new SourceCount((String) row[0], ((Number) row[1]).longValue()))
                .toList();
        long total = allowed + denied + other;
        return new ActivityResponse(companyId, start, end,
                total == 0 ? "INSUFFICIENT_DATA" : "AUDIT_EVENTS_ONLY",
                total, allowed, denied, other,
                events.latestAuthorizationEvent(companyId, start, end), outcomes, daily, sources);
    }

    private void requireReadAuthority(Long companyId, UserPrincipal actor) {
        if (actor == null) throw new AccessDeniedException("Authentication required");
        Role role = actor.getRole();
        if (role == Role.SYSTEM_ADMIN || role == Role.SECURITY_ADMIN
                || role == Role.AUDIT_ADMIN || role == Role.COMPLIANCE_ADMIN) return;
        if (companyId == null) throw new AccessDeniedException("Platform analytics requires platform governance role");
        tenants.requireTenantRole(companyId, actor, CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
    }

    private static boolean isAllowed(String outcome) {
        return "ALLOW".equals(outcome) || "ALLOWED".equals(outcome) || "GRANTED".equals(outcome);
    }

    private static boolean isDenied(String outcome) {
        return "DENY".equals(outcome) || "DENIED".equals(outcome) || "REJECTED".equals(outcome);
    }
}
