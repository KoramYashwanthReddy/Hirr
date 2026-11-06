package com.hyrrapp.modules.resumeintelligence.extraction.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.extraction.config.ResumeExtractionProperties;
import com.hyrrapp.modules.resumeintelligence.extraction.extractor.DocumentFormatExtractor;
import com.hyrrapp.modules.resumeintelligence.extraction.extractor.TxtDocumentExtractor;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.extraction.normalizer.TextNormalizer;
import com.hyrrapp.modules.resumeintelligence.extraction.service.impl.DocumentTextExtractionServiceImpl;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentTextExtractionSecurityTest — Module 03 Security and Service Controls")
class DocumentTextExtractionSecurityTest {

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private ProfileDocumentStorageService documentStorageService;

    @Mock
    private UserRepository userRepository;

    private DocumentTextExtractionServiceImpl extractionService;
    private User candidateUser;
    private User otherUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal otherPrincipal;
    private ResumeExtractionProperties properties;

    @BeforeEach
    void setUp() {
        properties = new ResumeExtractionProperties();
        TextNormalizer normalizer = new TextNormalizer();
        List<DocumentFormatExtractor> extractors = List.of(new TxtDocumentExtractor(normalizer));

        extractionService = new DocumentTextExtractionServiceImpl(
                extractors,
                properties,
                userDocumentRepository,
                documentStorageService,
                userRepository,
                null
        );

        candidateUser = User.builder().id(101L).email("candidate@example.com").role(Role.USER).build();
        otherUser = User.builder().id(202L).email("intruder@example.com").role(Role.USER).build();

        candidatePrincipal = UserPrincipal.builder()
                .id(101L)
                .email("candidate@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE")))
                .build();

        otherPrincipal = UserPrincipal.builder()
                .id(202L)
                .email("intruder@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE")))
                .build();

        lenient().when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));
        lenient().when(userRepository.findByEmail("intruder@example.com")).thenReturn(Optional.of(otherUser));
    }

    @Test
    @DisplayName("Should extract clean document and cache results")
    void testExtractCleanDocumentSuccess() {
        UserDocument doc = UserDocument.builder()
                .id(501L)
                .user(candidateUser)
                .originalFilename("resume.txt")
                .mimeType("text/plain")
                .storageReference("storage/501/resume.txt")
                .scanStatus("CLEAN")
                .active(true)
                .build();

        byte[] txtBytes = "Jane Doe\nPrincipal Engineer\nSkills: Java, C++, .NET, CI/CD".getBytes(StandardCharsets.UTF_8);

        when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(doc));
        when(documentStorageService.retrieveDocument("storage/501/resume.txt")).thenReturn(txtBytes);

        ExtractionResult result = extractionService.extractResumeText(candidatePrincipal, 501L);

        assertNotNull(result);
        assertEquals(ExtractionStatus.COMPLETED, result.getStatus());
        assertTrue(result.getNormalizedText().contains("Principal Engineer"));
        assertTrue(result.getNormalizedText().contains("C++"));
        assertTrue(result.getNormalizedText().contains(".NET"));
        assertTrue(result.getNormalizedText().contains("CI/CD"));

        // Second call should retrieve from cache without calling storage service again
        ExtractionResult cached = extractionService.getExtractionResult(candidatePrincipal, 501L);
        assertNotNull(cached);
        assertEquals(result.getNormalizedText(), cached.getNormalizedText());
        verify(documentStorageService, times(1)).retrieveDocument(anyString());
    }

    @Test
    @DisplayName("Should reject extraction when unauthorized candidate attempts access")
    void testRejectUnauthorizedAccess() {
        UserDocument doc = UserDocument.builder()
                .id(502L)
                .user(candidateUser) // Belongs to 101
                .originalFilename("private_resume.txt")
                .scanStatus("CLEAN")
                .build();

        when(userDocumentRepository.findById(502L)).thenReturn(Optional.of(doc));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                extractionService.extractResumeText(otherPrincipal, 502L)
        );

        assertTrue(ex.getMessage().contains("do not have permission"));
        verify(documentStorageService, never()).retrieveDocument(anyString());
    }

    @Test
    @DisplayName("Should reject extraction if document is marked INFECTED")
    void testRejectInfectedDocument() {
        UserDocument infectedDoc = UserDocument.builder()
                .id(503L)
                .user(candidateUser)
                .originalFilename("infected.txt")
                .scanStatus("INFECTED")
                .build();

        when(userDocumentRepository.findById(503L)).thenReturn(Optional.of(infectedDoc));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                extractionService.extractResumeText(candidatePrincipal, 503L)
        );

        assertTrue(ex.getMessage().contains("quarantined or failed security verification"));
        verify(documentStorageService, never()).retrieveDocument(anyString());
    }

    @Test
    @DisplayName("Should reject extraction if document is marked SCAN_FAILED")
    void testRejectScanFailedDocument() {
        UserDocument failedDoc = UserDocument.builder()
                .id(504L)
                .user(candidateUser)
                .originalFilename("unverified.txt")
                .scanStatus("SCAN_FAILED")
                .build();

        when(userDocumentRepository.findById(504L)).thenReturn(Optional.of(failedDoc));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                extractionService.extractResumeText(candidatePrincipal, 504L)
        );

        assertTrue(ex.getMessage().contains("quarantined or failed security verification"));
        verify(documentStorageService, never()).retrieveDocument(anyString());
    }

    @Test
    @DisplayName("Should return normalized plain text for authorized consumer")
    void testGetNormalizedText() {
        UserDocument doc = UserDocument.builder()
                .id(505L)
                .user(candidateUser)
                .originalFilename("profile.txt")
                .mimeType("text/plain")
                .storageReference("storage/505/profile.txt")
                .scanStatus("CLEAN")
                .active(true)
                .build();

        byte[] txtBytes = "Normalized Text Example".getBytes(StandardCharsets.UTF_8);

        when(userDocumentRepository.findById(505L)).thenReturn(Optional.of(doc));
        when(documentStorageService.retrieveDocument("storage/505/profile.txt")).thenReturn(txtBytes);

        String text = extractionService.getNormalizedText(candidatePrincipal, 505L);

        assertEquals("Normalized Text Example", text);
    }
}

