package com.hyrrapp.modules.customersuccess.service.impl;

import com.hyrrapp.modules.customersuccess.dto.CompanyRelationshipDto;
import com.hyrrapp.modules.customersuccess.dto.CustomerFollowUpActivityDto;
import com.hyrrapp.modules.customersuccess.dto.CustomerSuccessDashboardDto;
import com.hyrrapp.modules.customersuccess.repository.CompanyRelationshipRepository;
import com.hyrrapp.modules.customersuccess.repository.CustomerFollowUpActivityRepository;
import com.hyrrapp.modules.customersuccess.repository.RelationshipRiskRepository;
import com.hyrrapp.modules.customersuccess.service.CustomerFollowUpService;
import com.hyrrapp.modules.customersuccess.service.CustomerSuccessDashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerSuccessDashboardServiceImpl implements CustomerSuccessDashboardService {

    private final CompanyRelationshipRepository relationshipRepository;
    private final CustomerFollowUpActivityRepository followUpRepository;
    private final RelationshipRiskRepository riskRepository;
    private final CustomerFollowUpService followUpService;

    @Override
    @Transactional(readOnly = true)
    public CustomerSuccessDashboardDto getDashboardMetrics() {
        long totalRelationships = relationshipRepository.count();
        long activeCount = relationshipRepository.countByRelationshipStatus("ACTIVE");
        long atRiskCount = relationshipRepository.countByRelationshipStatus("AT_RISK");
        long dormantCount = relationshipRepository.countByRelationshipStatus("DORMANT");
        long offboardedCount = relationshipRepository.countByRelationshipStatus("OFFBOARDED");

        long healthyCount = relationshipRepository.countByHealthStatus("HEALTHY");
        long needsAttentionCount = relationshipRepository.countByHealthStatus("NEEDS_ATTENTION");
        long unassignedCount = relationshipRepository.countByAssignedOwnerIdIsNull();

        List<CustomerFollowUpActivityDto> overdueActivities = followUpService.getOverdueFollowUps();
        long overdueFollowUpsCount = overdueActivities.size();

        long openRisksCount = riskRepository.countByStatus("OPEN");
        long criticalRisksCount = riskRepository.countBySeverityAndStatus("CRITICAL", "OPEN");

        Map<String, Long> segmentCounts = new HashMap<>();
        for (String segment : List.of("ENTERPRISE", "MID_MARKET", "SMB", "STARTUP")) {
            segmentCounts.put(segment, relationshipRepository.countBySegment(segment));
        }

        Map<String, Long> priorityCounts = new HashMap<>();
        for (String priority : List.of("LOW", "NORMAL", "HIGH", "CRITICAL")) {
            priorityCounts.put(priority, relationshipRepository.countByPriority(priority));
        }

        List<CompanyRelationshipDto> recentlyUpdated = relationshipRepository.findTop10ByOrderByUpdatedAtDesc().stream()
                .map(CustomerSuccessRelationshipServiceImpl::toDto)
                .collect(Collectors.toList());

        List<CustomerFollowUpActivityDto> urgentFollowUps = overdueActivities.stream()
                .limit(10)
                .collect(Collectors.toList());

        return CustomerSuccessDashboardDto.builder()
                .totalRelationships(totalRelationships)
                .activeCount(activeCount)
                .atRiskCount(atRiskCount)
                .dormantCount(dormantCount)
                .offboardedCount(offboardedCount)
                .healthyCount(healthyCount)
                .needsAttentionCount(needsAttentionCount)
                .unassignedCount(unassignedCount)
                .overdueFollowUpsCount(overdueFollowUpsCount)
                .openRisksCount(openRisksCount)
                .criticalRisksCount(criticalRisksCount)
                .relationshipsBySegment(segmentCounts)
                .relationshipsByPriority(priorityCounts)
                .recentlyUpdated(recentlyUpdated)
                .urgentFollowUps(urgentFollowUps)
                .build();
    }
}

