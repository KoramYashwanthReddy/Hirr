package com.hyrrapp.recommendation.service;

import com.hyrrapp.recommendation.dto.CandidateQualificationView;
import com.hyrrapp.recommendation.dto.JobPostingCandidateView;
import com.hyrrapp.recommendation.entity.InboxEvent;
import com.hyrrapp.recommendation.repository.InboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class RecommendationEventConsumer {

    private final InboxEventRepository inboxRepository;
    private final CandidateJobMatchingService matchingService;

    @Transactional
    public boolean handleJobPublishedEvent(String eventId, Long jobId, String title, Long companyId, String companyName, String skills, String location, String workArrangement, String employmentType, String experienceLevel) {
        if (inboxRepository.existsByEventId(eventId)) {
            log.info("Duplicate event ignored by inbox: {}", eventId);
            return false;
        }

        JobPostingCandidateView job = JobPostingCandidateView.builder()
                .id(jobId)
                .title(title)
                .companyId(companyId)
                .company(companyName)
                .location(location)
                .department(workArrangement)
                .employmentType(employmentType)
                .experienceLevel(experienceLevel)
                .skills(skills)
                .status("ACTIVE")
                .build();

        matchingService.registerJobPosting(job);

        inboxRepository.save(InboxEvent.builder()
                .eventId(eventId)
                .eventType("JobPostingPublishedEvent")
                .consumerName("hyrrapp-recommendation-service")
                .processedAt(LocalDateTime.now())
                .status("PROCESSED")
                .build());

        log.info("Processed JobPostingPublishedEvent for job #{}", jobId);
        return true;
    }

    @Transactional
    public boolean handleJobClosedEvent(String eventId, Long jobId) {
        if (inboxRepository.existsByEventId(eventId)) {
            log.info("Duplicate event ignored by inbox: {}", eventId);
            return false;
        }

        matchingService.removeJobPosting(jobId);

        inboxRepository.save(InboxEvent.builder()
                .eventId(eventId)
                .eventType("JobPostingClosedEvent")
                .consumerName("hyrrapp-recommendation-service")
                .processedAt(LocalDateTime.now())
                .status("PROCESSED")
                .build());

        log.info("Processed JobPostingClosedEvent for job #{}", jobId);
        return true;
    }

    @Transactional
    public boolean handleProfileUpdatedEvent(String eventId, Long candidateId, String fullName, String headline, Double yearsExp, boolean isPublic) {
        if (inboxRepository.existsByEventId(eventId)) {
            log.info("Duplicate event ignored by inbox: {}", eventId);
            return false;
        }

        CandidateQualificationView candidate = CandidateQualificationView.builder()
                .candidateId(candidateId)
                .fullName(fullName)
                .headline(headline)
                .yearsOfExperience(yearsExp)
                .publicVisibility(isPublic)
                .build();

        matchingService.registerCandidateProfile(candidate);

        inboxRepository.save(InboxEvent.builder()
                .eventId(eventId)
                .eventType("ProfileUpdatedEvent")
                .consumerName("hyrrapp-recommendation-service")
                .processedAt(LocalDateTime.now())
                .status("PROCESSED")
                .build());

        log.info("Processed ProfileUpdatedEvent for candidate #{}", candidateId);
        return true;
    }
}
