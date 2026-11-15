package com.hyrrapp.modules.support.triage.service.impl;

import com.hyrrapp.modules.support.triage.dto.*;
import com.hyrrapp.modules.support.triage.repository.*;
import com.hyrrapp.modules.support.triage.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketTriageOrchestrationServiceImpl implements TicketTriageOrchestrationService {

    private final TicketClassificationService82 classificationService;
    private final TicketDuplicateDetectionService duplicateDetectionService;
    private final TicketRoutingRecommendationService routingRecommendationService;
    private final TicketClassificationRepository classificationRepository;
    private final TicketDuplicateCandidateRepository duplicateCandidateRepository;
    private final TicketRoutingRecommendationRepository routingRecommendationRepository;

    @Override
    @Transactional(readOnly = true)
    public TicketTriageOverviewResponse getTriageOverview(String ticketReference) {
        TicketClassificationResponse latestClassification = classificationService.getLatestClassification(ticketReference);
        List<TicketDuplicateCandidateResponse> duplicates = duplicateDetectionService.getDuplicateCandidates(ticketReference);
        List<TicketRoutingRecommendationResponse> routings = routingRecommendationService.getRecommendations(ticketReference);

        return TicketTriageOverviewResponse.builder()
                .ticketReference(ticketReference)
                .latestClassification(latestClassification)
                .duplicateCandidates(duplicates)
                .routingRecommendations(routings)
                .build();
    }

    @Override
    @Transactional
    public TicketTriageOverviewResponse runFullTriage(String ticketReference, String actorUserId, String actorRole) {
        log.info("Running complete intelligent triage pipeline for ticket: {} by actor: {}", ticketReference, actorUserId);

        TicketClassificationResponse classification = classificationService.requestClassification(ticketReference, actorUserId, actorRole);
        List<TicketDuplicateCandidateResponse> duplicates = duplicateDetectionService.detectDuplicates(ticketReference, actorUserId, actorRole);
        List<TicketRoutingRecommendationResponse> routings = routingRecommendationService.generateRecommendations(ticketReference, actorUserId, actorRole);

        return TicketTriageOverviewResponse.builder()
                .ticketReference(ticketReference)
                .latestClassification(classification)
                .duplicateCandidates(duplicates)
                .routingRecommendations(routings)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public TriageWorkspaceMetricsResponse getWorkspaceMetrics() {
        long totalClassifications = classificationRepository.count();
        long pendingReviews = classificationRepository.countByStatus("SUGGESTED");
        long acceptedClassifications = classificationRepository.countByStatus("ACCEPTED");
        long correctedClassifications = classificationRepository.countByStatus("CORRECTED");

        long totalDuplicates = duplicateCandidateRepository.count();
        long confirmedDuplicates = duplicateCandidateRepository.countByStatus("CONFIRMED_DUPLICATE");
        long dismissedDuplicates = duplicateCandidateRepository.countByStatus("DISMISSED");

        long totalRoutings = routingRecommendationRepository.count();
        long acceptedRoutings = routingRecommendationRepository.countByStatus("ACCEPTED");

        Map<String, Long> classByStatus = new HashMap<>();
        classByStatus.put("SUGGESTED", pendingReviews);
        classByStatus.put("ACCEPTED", acceptedClassifications);
        classByStatus.put("CORRECTED", correctedClassifications);
        classByStatus.put("REJECTED", classificationRepository.countByStatus("REJECTED"));

        Map<String, Long> dupByStatus = new HashMap<>();
        dupByStatus.put("DETECTED", duplicateCandidateRepository.countByStatus("DETECTED"));
        dupByStatus.put("CONFIRMED_DUPLICATE", confirmedDuplicates);
        dupByStatus.put("NOT_DUPLICATE", duplicateCandidateRepository.countByStatus("NOT_DUPLICATE"));
        dupByStatus.put("DISMISSED", dismissedDuplicates);

        Map<String, Long> routByStatus = new HashMap<>();
        routByStatus.put("GENERATED", routingRecommendationRepository.countByStatus("GENERATED"));
        routByStatus.put("ACCEPTED", acceptedRoutings);
        routByStatus.put("REJECTED", routingRecommendationRepository.countByStatus("REJECTED"));
        routByStatus.put("SUPERSEDED", routingRecommendationRepository.countByStatus("SUPERSEDED"));

        return TriageWorkspaceMetricsResponse.builder()
                .totalClassifications(totalClassifications)
                .pendingClassificationReviews(pendingReviews)
                .acceptedClassifications(acceptedClassifications)
                .correctedClassifications(correctedClassifications)
                .totalDuplicateMatchesDetected(totalDuplicates)
                .confirmedDuplicatesCount(confirmedDuplicates)
                .dismissedDuplicatesCount(dismissedDuplicates)
                .totalRoutingRecommendations(totalRoutings)
                .acceptedRoutingCount(acceptedRoutings)
                .classificationByStatus(classByStatus)
                .duplicateByStatus(dupByStatus)
                .routingByStatus(routByStatus)
                .build();
    }
}

