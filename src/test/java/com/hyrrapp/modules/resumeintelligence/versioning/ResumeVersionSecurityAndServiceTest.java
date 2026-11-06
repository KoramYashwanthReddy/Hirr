package com.hyrrapp.modules.resumeintelligence.versioning;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeParsingResultDto;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeReplacementResponseDto;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ParsingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ProcessingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ProvenanceType;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeExtractionResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeParsingResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionAuditRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.service.impl.ResumeVersionServiceImpl;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ResumeVersion Security and Service Controls — Module 04")
class ResumeVersionSecurityAndServiceTest {

    @Mock
    private ResumeVersionRepository versionRepository;

    @Mock
    private ResumeExtractionResultRepository extractionResultRepository;

    @Mock
    private ResumeParsingResultRepository parsingResultRepository;

    @Mock
    private ResumeVersionAuditRepository auditRepository;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ObjectProvider<CandidateResumeService> candidateResumeServiceProvider;

    @Mock
    private ObjectProvider<com.hyrrapp.modules.automation.service.TransactionalOutboxService> outboxServiceProvider;

    @Mock
    private CandidateResumeService candidateResumeService;

    private ResumeVersionServiceImpl versionService;

    private User ownerUser;
    private User attackerUser;
    private UserPrincipal ownerPrincipal;
    private UserPrincipal attackerPrincipal;
    private UserDocument ownerDoc;

    @BeforeEach
    void setUp() {
        versionService = new ResumeVersionServiceImpl(
                versionRepository,
                extractionResultRepository,
                parsingResultRepository,
                auditRepository,
                userDocumentRepository,
                userRepository,
                candidateResumeServiceProvider,
                outboxServiceProvider
        );

        ownerUser = User.builder().id(201L).email("owner@example.com").build();
        attackerUser = User.builder().id(202L).email("attacker@example.com").build();

        ownerPrincipal = UserPrincipal.builder().id(201L).email("owner@example.com").build();
        attackerPrincipal = UserPrincipal.builder().id(202L).email("attacker@example.com").build();

        ownerDoc = UserDocument.builder()
                .id(601L)
                .user(ownerUser)
                .originalFilename("owner_resume.pdf")
                .fileSize(50000L)
                .fileChecksum("owner-sha256")
                .mimeType("application/pdf")
                .storageReference("storage/owner/601.pdf")
                .version(1)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("Should reject cross-candidate access when querying another candidate's version history")
    void testDenyCrossCandidateVersionAccess() {
        when(userRepository.findById(202L)).thenReturn(Optional.of(attackerUser));
        when(userDocumentRepository.findById(601L)).thenReturn(Optional.of(ownerDoc));

        assertThrows(AccessDeniedException.class, () ->
                versionService.listVersionsForResume(attackerPrincipal, 601L));
    }

    @Test
    @DisplayName("Should reject unauthenticated requests without principal")
    void testDenyUnauthenticatedAccess() {
        assertThrows(AccessDeniedException.class, () ->
                versionService.listVersionsForResume(null, 601L));
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when querying non-existent resume document")
    void testNonExistentResumeThrowsNotFound() {
        when(userRepository.findById(201L)).thenReturn(Optional.of(ownerUser));
        when(userDocumentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                versionService.listVersionsForResume(ownerPrincipal, 999L));
    }

    @Test
    @DisplayName("Should return default PENDING contract when structured parsing has not yet been executed")
    void testDefaultPendingParsingResultContract() {
        when(userRepository.findById(201L)).thenReturn(Optional.of(ownerUser));
        when(userDocumentRepository.findById(601L)).thenReturn(Optional.of(ownerDoc));

        ResumeVersion version = ResumeVersion.builder()
                .id(1L)
                .candidate(ownerUser)
                .document(ownerDoc)
                .rootDocumentId(601L)
                .versionNumber(1)
                .current(true)
                .build();

        when(versionRepository.findByRootDocumentIdAndVersionNumber(601L, 1))
                .thenReturn(Optional.of(version));
        when(parsingResultRepository.findByResumeVersionId(1L)).thenReturn(Optional.empty());

        ResumeParsingResultDto dto = versionService.getParsingResultForVersion(ownerPrincipal, 601L, 1);

        assertNotNull(dto);
        assertEquals(1L, dto.getResumeVersionId());
        assertEquals(1, dto.getVersionNumber());
        assertEquals("PENDING", dto.getStatus());
        assertEquals("1.0.0", dto.getParserVersion());
        assertEquals("v1", dto.getSchemaVersion());
        assertNull(dto.getStructuredPayload());
    }

    @Test
    @DisplayName("Should detect duplicate upload during replacement and return existing active version without creating duplicate")
    void testDuplicateReplacementReturnsExistingVersion() {
        when(userRepository.findById(201L)).thenReturn(Optional.of(ownerUser));
        when(userDocumentRepository.findById(601L)).thenReturn(Optional.of(ownerDoc));
        when(candidateResumeServiceProvider.getIfAvailable()).thenReturn(candidateResumeService);

        MockMultipartFile file = new MockMultipartFile("file", "owner_resume.pdf", "application/pdf", "same-content".getBytes());

        // When resumeService detects duplicate, it returns the existing document DTO
        CandidateResumeDto duplicateDto = CandidateResumeDto.builder()
                .id(601L)
                .fileChecksum("owner-sha256")
                .originalFilename("owner_resume.pdf")
                .build();
        when(candidateResumeService.uploadResumeVersion(ownerPrincipal, 601L, file, "Attempt duplicate"))
                .thenReturn(duplicateDto);

        ResumeVersion currentVersion = ResumeVersion.builder()
                .id(1L)
                .candidate(ownerUser)
                .document(ownerDoc)
                .rootDocumentId(601L)
                .versionNumber(1)
                .current(true)
                .fileChecksum("owner-sha256")
                .build();
        when(versionRepository.findByDocumentId(601L)).thenReturn(Optional.of(currentVersion));

        ResumeReplacementResponseDto response = versionService.replaceResume(ownerPrincipal, 601L, file, "Attempt duplicate");

        assertNotNull(response);
        assertTrue(response.isDuplicate());
        assertTrue(response.getMessage().contains("Identical resume content detected"));
        assertEquals(1, response.getActiveVersion().getVersionNumber());
        verify(auditRepository).save(argThat(audit -> audit.getAction() == com.hyrrapp.modules.resumeintelligence.versioning.enums.AuditAction.DUPLICATE_DETECTED));
    }
}

