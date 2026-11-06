package com.hyrrapp.modules.resumeintelligence.timeline;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService;
import com.hyrrapp.modules.resumeintelligence.timeline.engine.EmploymentTimelineEngine;
import com.hyrrapp.modules.resumeintelligence.timeline.repository.ResumeEmploymentTimelineRepository;
import com.hyrrapp.modules.resumeintelligence.timeline.service.ResumeEmploymentTimelineService;
import com.hyrrapp.modules.resumeintelligence.timeline.service.impl.ResumeEmploymentTimelineServiceImpl;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeParsingResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 11: Resume Employment Timeline Security & Authorization Tests")
class ResumeEmploymentTimelineSecurityTest {

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResumeVersionRepository versionRepository;

    @Mock
    private ResumeVersionService resumeVersionService;

    @Mock
    private ResumeExperienceExtractionService experienceExtractionService;

    @Mock
    private EmploymentTimelineEngine timelineEngine;

    @Mock
    private ResumeEmploymentTimelineRepository timelineRepository;

    @Mock
    private ResumeParsingResultRepository parsingResultRepository;

    private ResumeEmploymentTimelineService timelineService;

    private User candidateUser;
    private User attackerUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal attackerPrincipal;
    private UserDocument testDocument;
    private ResumeVersion testVersion;

    @BeforeEach
    void setUp() {
        timelineService = new ResumeEmploymentTimelineServiceImpl(
                userDocumentRepository,
                userRepository,
                versionRepository,
                resumeVersionService,
                experienceExtractionService,
                timelineEngine,
                timelineRepository,
                parsingResultRepository
        );

        candidateUser = User.builder()
                .id(100L)
                .email("candidate@example.com")
                .name("Jane Candidate")
                .build();

        attackerUser = User.builder()
                .id(999L)
                .email("attacker@example.com")
                .name("Eve Attacker")
                .build();

        candidatePrincipal = UserPrincipal.create(candidateUser);
        attackerPrincipal = UserPrincipal.create(attackerUser);

        testDocument = UserDocument.builder()
                .id(500L)
                .user(candidateUser)
                .originalFilename("resume.pdf")
                .scanStatus("CLEAN")
                .active(true)
                .build();

        testVersion = ResumeVersion.builder()
                .id(10L)
                .documentId(500L)
                .candidate(candidateUser)
                .candidateId(100L)
                .versionNumber(1)
                .current(true)
                .build();
    }

    @Test
    @DisplayName("1. IDOR Prevention: Candidate cannot calculate or view timeline of another user's resume")
    void testIdorAccessDenied() {
        when(userRepository.findById(999L)).thenReturn(Optional.of(attackerUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(testDocument));

        assertThrows(AccessDeniedException.class, () ->
                timelineService.getTimelineForDocument(attackerPrincipal, 500L)
        );

        assertThrows(AccessDeniedException.class, () ->
                timelineService.calculateTimeline(attackerPrincipal, 500L)
        );

        assertThrows(AccessDeniedException.class, () ->
                timelineService.getTimelineForVersion(attackerPrincipal, 500L, 1)
        );
    }

    @Test
    @DisplayName("2. Security Quarantine: Quarantined or infected documents reject timeline calculation")
    void testQuarantinedDocumentBlocked() {
        UserDocument infectedDoc = UserDocument.builder()
                .id(501L)
                .user(candidateUser)
                .originalFilename("infected.docx")
                .scanStatus("INFECTED")
                .active(true)
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(infectedDoc));

        assertThrows(BadRequestException.class, () ->
                timelineService.calculateTimeline(candidatePrincipal, 501L)
        );
    }

    @Test
    @DisplayName("3. Inactive Document: Inactive or deleted documents reject processing")
    void testInactiveDocumentBlocked() {
        UserDocument inactiveDoc = UserDocument.builder()
                .id(502L)
                .user(candidateUser)
                .originalFilename("old.pdf")
                .scanStatus("CLEAN")
                .active(false)
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(502L)).thenReturn(Optional.of(inactiveDoc));

        assertThrows(BadRequestException.class, () ->
                timelineService.calculateTimeline(candidatePrincipal, 502L)
        );
    }

    @Test
    @DisplayName("4. Resource Not Found: Missing document throws ResourceNotFoundException")
    void testMissingDocumentThrows() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                timelineService.calculateTimeline(candidatePrincipal, 404L)
        );
    }

    @Test
    @DisplayName("5. Unauthenticated Access: Null or invalid principal throws AccessDeniedException")
    void testUnauthenticatedAccessThrows() {
        assertThrows(AccessDeniedException.class, () ->
                timelineService.calculateTimeline(null, 500L)
        );
    }
}

