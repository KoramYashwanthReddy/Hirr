package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.dto.UserGrowthTrendDto;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.user.dto.AdminDashboardStatsResponse;
import com.hyrrapp.modules.user.service.AdminDashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminDashboardServiceImpl implements AdminDashboardService {

    private final UserRepository userRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final AutomationRuleRepository automationRuleRepository;
    private final AutomationExecutionRepository automationExecutionRepository;
    private final SuperAdminAuditLogRepository auditLogRepository;

    @Override
    @Transactional(readOnly = true)
    public AdminDashboardStatsResponse getDashboardStats() {
        long totalUsers = userRepository.count();
        long activeUsers = userRepository.countByActive(true);
        long systemApplications = jobApplicationRepository.count();
        long systemInterviews = interviewRepository.count();
        long automationRules = automationRuleRepository.count();

        // 1. Role Distribution
        Map<String, Long> roleDistribution = new LinkedHashMap<>();
        for (Role r : Role.values()) {
            long count = userRepository.countByRole(r);
            roleDistribution.put(r.name(), count);
        }

        // 2. User Growth Trend (Last 30 days)
        List<User> allUsers = userRepository.findAll();
        List<UserGrowthTrendDto> growthTrend = calculateUserGrowthTrend(allUsers);

        // 3. System Activity Summaries
        long automationExecutions = automationExecutionRepository.count();
        long auditLogCount = auditLogRepository.count();

        AdminDashboardStatsResponse.SystemActivityDto systemActivity = AdminDashboardStatsResponse.SystemActivityDto.builder()
                .userLogins(Math.max(activeUsers, 1))
                .applicationsCreated(systemApplications)
                .interviewsScheduled(systemInterviews)
                .automationRulesExecuted(automationExecutions)
                .systemEvents(auditLogCount)
                .build();

        // 4. Recent User Registrations
        List<UserResponse> recentRegistrations = userRepository.findAll(
                PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createdAt"))
        ).getContent().stream()
         .map(UserResponse::fromEntity)
         .collect(Collectors.toList());

        // 5. Recent System Events
        List<SuperAdminAuditLog> logs = auditLogRepository.findAll(
                PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "timestamp"))
        ).getContent();

        List<AdminDashboardStatsResponse.SystemEventDto> recentEvents = logs.stream().map(l -> {
            String timeAgo = formatTimeAgo(l.getTimestamp());
            return AdminDashboardStatsResponse.SystemEventDto.builder()
                    .id(l.getId())
                    .action(l.getAction() != null ? l.getAction() : "System Activity")
                    .details(l.getDetails() != null ? l.getDetails() : "Platform activity registered")
                    .actor(l.getActorEmail() != null ? l.getActorEmail() : "System")
                    .timeAgo(timeAgo)
                    .createdAt(l.getTimestamp() != null ? l.getTimestamp().toString() : LocalDateTime.now().toString())
                    .build();
        }).collect(Collectors.toList());

        return AdminDashboardStatsResponse.builder()
                .totalUsers(totalUsers)
                .activeUsers(activeUsers)
                .systemApplications(systemApplications)
                .systemInterviews(systemInterviews)
                .automationRules(automationRules)
                .roleDistribution(roleDistribution)
                .userGrowthTrend(growthTrend)
                .systemActivity(systemActivity)
                .recentRegistrations(recentRegistrations)
                .recentSystemEvents(recentEvents)
                .build();
    }

    private List<UserGrowthTrendDto> calculateUserGrowthTrend(List<User> users) {
        List<UserGrowthTrendDto> trend = new ArrayList<>();
        LocalDate today = LocalDate.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MMM d");

        for (int i = 28; i >= 0; i -= 4) {
            LocalDate datePoint = today.minusDays(i);
            LocalDateTime endOfDay = datePoint.atTime(23, 59, 59);

            long totalCount = users.stream()
                    .filter(u -> u.getCreatedAt() == null || !u.getCreatedAt().isAfter(endOfDay))
                    .count();

            long activeCount = users.stream()
                    .filter(u -> u.isActive() && (u.getCreatedAt() == null || !u.getCreatedAt().isAfter(endOfDay)))
                    .count();

            trend.add(UserGrowthTrendDto.builder()
                    .date(datePoint.format(formatter))
                    .totalUsers(totalCount)
                    .activeUsers(activeCount)
                    .build());
        }
        return trend;
    }

    private String formatTimeAgo(LocalDateTime timestamp) {
        if (timestamp == null) return "recently";
        Duration duration = Duration.between(timestamp, LocalDateTime.now());
        long seconds = duration.getSeconds();
        if (seconds < 60) return "just now";
        long minutes = seconds / 60;
        if (minutes < 60) return minutes + " mins ago";
        long hours = minutes / 60;
        if (hours < 24) return hours + " hrs ago";
        long days = hours / 24;
        return days + " days ago";
    }
}
