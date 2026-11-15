package com.hyrrapp.modules.support.incident.communication.service.impl;

import com.hyrrapp.modules.support.incident.communication.dto.PublicIncidentAdvisoryResponse;
import com.hyrrapp.modules.support.incident.communication.dto.PublicServiceStatusOverviewResponse;
import com.hyrrapp.modules.support.incident.communication.entity.IncidentCommunicationEntity;
import com.hyrrapp.modules.support.incident.communication.entity.IncidentRecoveryUpdateEntity;
import com.hyrrapp.modules.support.incident.communication.entity.IncidentServiceStatusEntity;
import com.hyrrapp.modules.support.incident.communication.repository.IncidentCommunicationRepository;
import com.hyrrapp.modules.support.incident.communication.repository.IncidentRecoveryUpdateRepository;
import com.hyrrapp.modules.support.incident.communication.repository.IncidentServiceStatusRepository;
import com.hyrrapp.modules.support.incident.communication.service.PublicStatusPageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PublicStatusPageServiceImpl implements PublicStatusPageService {

    private final IncidentCommunicationRepository communicationRepository;
    private final IncidentServiceStatusRepository serviceStatusRepository;
    private final IncidentRecoveryUpdateRepository recoveryUpdateRepository;

    @Override
    @Transactional(readOnly = true)
    public PublicServiceStatusOverviewResponse getPublicStatusOverview() {
        // Fetch all public services
        List<IncidentServiceStatusEntity> services = serviceStatusRepository.findPublicStatuses();

        List<PublicIncidentAdvisoryResponse.PublicServiceStatusItem> serviceItems = services.stream()
                .map(s -> PublicIncidentAdvisoryResponse.PublicServiceStatusItem.builder()
                        .serviceName(s.getServiceName())
                        .serviceDisplayName(s.getServiceDisplayName())
                        .status(s.getCurrentStatus())
                        .summary(s.getStatusSummary())
                        .lastReportedAt(s.getLastReportedAt())
                        .build())
                .collect(Collectors.toList());

        // Overall status computation
        boolean hasOutage = services.stream().anyMatch(s -> "MAJOR_OUTAGE".equals(s.getCurrentStatus()) || "PARTIAL_OUTAGE".equals(s.getCurrentStatus()));
        boolean hasDegraded = services.stream().anyMatch(s -> "DEGRADED_PERFORMANCE".equals(s.getCurrentStatus()));

        String overallStatus = "OPERATIONAL";
        String overallMessage = "All Systems Operational";
        if (hasOutage) {
            overallStatus = "OUTAGE";
            overallMessage = "Active Service Disruption Detected";
        } else if (hasDegraded) {
            overallStatus = "DEGRADED";
            overallMessage = "Degraded Performance on Some Services";
        }

        // Active published communications with PUBLIC_STATUS
        List<IncidentCommunicationEntity> publishedComms = communicationRepository.findPublishedPublicCommunications();
        List<PublicIncidentAdvisoryResponse> activeAdvisories = new ArrayList<>();
        List<PublicIncidentAdvisoryResponse> resolvedAdvisories = new ArrayList<>();

        for (IncidentCommunicationEntity comm : publishedComms) {
            PublicIncidentAdvisoryResponse advisory = mapToPublicAdvisory(comm);
            if ("CLOSURE_NOTICE".equals(comm.getCommunicationType()) || "RESOLUTION_ANNOUNCEMENT".equals(comm.getCommunicationType())) {
                resolvedAdvisories.add(advisory);
            } else {
                activeAdvisories.add(advisory);
            }
        }

        return PublicServiceStatusOverviewResponse.builder()
                .overallSystemStatus(overallStatus)
                .overallStatusMessage(overallMessage)
                .generatedAt(LocalDateTime.now())
                .services(serviceItems)
                .activeAdvisories(activeAdvisories)
                .recentResolvedAdvisories(resolvedAdvisories)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PublicIncidentAdvisoryResponse getPublicIncidentAdvisory(String communicationReference) {
        IncidentCommunicationEntity comm = communicationRepository.findByCommunicationReference(communicationReference)
                .orElseThrow(() -> new NoSuchElementException("Public advisory not found with reference " + communicationReference));

        if (!"PUBLISHED".equals(comm.getLifecycleStatus()) || !"PUBLIC_STATUS".equals(comm.getVisibility())) {
            throw new NoSuchElementException("Advisory not available or not public");
        }

        return mapToPublicAdvisory(comm);
    }

    private PublicIncidentAdvisoryResponse mapToPublicAdvisory(IncidentCommunicationEntity comm) {
        // Associated recovery updates published to public
        String latestRecoveryStage = null;
        String recoverySummary = null;
        String mitigations = null;
        String verification = null;
        Boolean estimateUnknown = true;
        LocalDateTime estimatedResolution = null;

        if (comm.getIncidentId() != null) {
            List<IncidentRecoveryUpdateEntity> recs = recoveryUpdateRepository.findPublicPublishedByIncidentId(comm.getIncidentId());
            if (!recs.isEmpty()) {
                IncidentRecoveryUpdateEntity latest = recs.get(0);
                latestRecoveryStage = latest.getRecoveryStage();
                recoverySummary = latest.getSummary();
                mitigations = latest.getMitigationsConfirmed();
                verification = latest.getVerificationStatus();
                estimateUnknown = latest.getIsEstimateExplicitlyUnknown();
                estimatedResolution = latest.getEstimatedResolutionTime();
            }
        }

        // Associated service status items
        List<PublicIncidentAdvisoryResponse.PublicServiceStatusItem> affectedServices = new ArrayList<>();
        if (comm.getIncidentId() != null) {
            List<IncidentServiceStatusEntity> sList = serviceStatusRepository.findByIncidentId(comm.getIncidentId());
            affectedServices = sList.stream()
                    .filter(s -> "PUBLIC_STATUS".equals(s.getVisibility()))
                    .map(s -> PublicIncidentAdvisoryResponse.PublicServiceStatusItem.builder()
                            .serviceName(s.getServiceName())
                            .serviceDisplayName(s.getServiceDisplayName())
                            .status(s.getCurrentStatus())
                            .summary(s.getStatusSummary())
                            .lastReportedAt(s.getLastReportedAt())
                            .build())
                    .collect(Collectors.toList());
        }

        return PublicIncidentAdvisoryResponse.builder()
                .advisoryReference(comm.getCommunicationReference())
                .title(comm.getTitle())
                .messageBody(comm.getMessageBody())
                .communicationType(comm.getCommunicationType())
                .serviceStatusImpact(comm.getServiceStatusImpact())
                .publishedAt(comm.getPublishedAt())
                .estimatedNextUpdateAt(comm.getEstimatedNextUpdateAt())
                .isCorrected(comm.getIsCorrected())
                .correctionSummary(comm.getCorrectionSummary())
                .latestRecoveryStage(latestRecoveryStage)
                .recoverySummary(recoverySummary)
                .mitigationsConfirmed(mitigations)
                .verificationStatus(verification)
                .isEstimateExplicitlyUnknown(estimateUnknown)
                .estimatedResolutionTime(estimatedResolution)
                .affectedServices(affectedServices)
                .build();
    }
}

