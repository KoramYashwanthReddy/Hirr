package com.hyrrapp.modules.profile;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.user.controller.ProfileController;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import com.hyrrapp.modules.user.service.impl.LocalFileSystemProfileDocumentStorageService;
import com.hyrrapp.modules.user.service.impl.ProfileServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 08: Resume, CV, Profile Documents and Secure File Management Tests")
public class ProfileDocumentsAndSecureStorageTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserEducationRepository educationRepository;
    @Mock
    private UserExperienceRepository experienceRepository;
    @Mock
    private UserCertificationRepository certificationRepository;
    @Mock
    private UserProjectRepository projectRepository;
    @Mock
    private UserSkillRepository skillRepository;
    @Mock
    private SkillRepository globalSkillRepository;
    @Mock
    private UserVolunteerRepository volunteerRepository;
    @Mock
    private UserHonorRepository honorRepository;
    @Mock
    private UserPublicationRepository publicationRepository;
    @Mock
    private UserPatentRepository patentRepository;
    @Mock
    private UserTestScoreRepository testScoreRepository;
    @Mock
    private UserCourseRepository courseRepository;
    @Mock
    private UserOrganizationRepository organizationRepository;
    @Mock
    private UserCauseRepository causeRepository;
    @Mock
    private UserCareerBreakRepository careerBreakRepository;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private ProfileDocumentStorageService documentStorageService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private ProfileIdentityService profileIdentityService;

    private ProfileServiceImpl profileService;
    private ProfileController profileController;

    private User owner;
    private User anotherUser;
    private UserPrincipal ownerPrincipal;
    private UserPrincipal anotherUserPrincipal;

    private static final byte[] VALID_PDF_BYTES = "%PDF-1.4 Test PDF content for resume verification".getBytes(StandardCharsets.UTF_8);
    private static final byte[] VALID_DOCX_BYTES = new byte[]{'P', 'K', 0x03, 0x04, 0x00, 0x00, 0x00, 0x00, 'D', 'O', 'C', 'X'};

    @BeforeEach
    void setUp() {
        profileService = new ProfileServiceImpl(
                userRepository,
                userProfileRepository,
                educationRepository,
                experienceRepository,
                certificationRepository,
                projectRepository,
                skillRepository,
                globalSkillRepository,
                volunteerRepository,
                honorRepository,
                publicationRepository,
                patentRepository,
                testScoreRepository,
                courseRepository,
                organizationRepository,
                causeRepository,
                careerBreakRepository,
                userDocumentRepository,
                org.mockito.Mockito.mock(com.hyrrapp.modules.user.repository.UserJobPreferenceRepository.class),
                org.mockito.Mockito.mock(com.hyrrapp.modules.user.repository.UserCareerGoalRepository.class),
                documentStorageService,
                notificationService,
                profileIdentityService
        );

        profileController = new ProfileController(profileService);
        org.springframework.test.util.ReflectionTestUtils.setField(profileService, "documentAccessPolicy",
                new com.hyrrapp.modules.user.security.ProfileDocumentAccessPolicy(
                        org.mockito.Mockito.mock(com.hyrrapp.modules.application.repository.JobApplicationRepository.class),
                        org.mockito.Mockito.mock(com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization.class),
                        org.mockito.Mockito.mock(com.hyrrapp.modules.user.service.ProfilePrivacyService.class)));

        owner = new User();
        owner.setId(100L);
        owner.setEmail("candidate@hirrapp.com");
        owner.setName("Candidate User");
        owner.setRole(Role.USER);

        anotherUser = new User();
        anotherUser.setId(200L);
        anotherUser.setEmail("other@hirrapp.com");
        anotherUser.setName("Other User");
        anotherUser.setRole(Role.USER);

        ownerPrincipal = UserPrincipal.builder()
                .id(owner.getId())
                .email(owner.getEmail())
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        anotherUserPrincipal = UserPrincipal.builder()
                .id(anotherUser.getId())
                .email(anotherUser.getEmail())
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
    }

    @Test
    @DisplayName("Upload valid PDF resume: stores file, computes checksum, assigns primary when first, and persists metadata")
    void uploadDocument_validPdf_success() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(userDocumentRepository.existsByUserIdAndPrimaryTrue(100L)).thenReturn(false);

        String expectedRef = "users/100/2026/10/uuid-Software_Engineer_Resume.pdf";
        when(documentStorageService.storeDocument(eq(100L), any(), any()))
                .thenReturn(expectedRef);

        when(userDocumentRepository.save(any(UserDocument.class))).thenAnswer(invocation -> {
            UserDocument doc = invocation.getArgument(0);
            doc.setId(1L);
            doc.setCreatedAt(LocalDateTime.now());
            doc.setUpdatedAt(LocalDateTime.now());
            return doc;
        });

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "Software_Engineer_Resume.pdf",
                "application/pdf",
                VALID_PDF_BYTES
        );

        FullProfileResponse.DocumentDTO result = profileService.uploadDocument(
                owner.getEmail(),
                "RESUME",
                "Updated 2026 Resume",
                false,
                file
        );

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getOriginalFilename()).isEqualTo("Software_Engineer_Resume.pdf");
        assertThat(result.getCategory()).isEqualTo("RESUME");
        assertThat(result.getMimeType()).isEqualTo("application/pdf");
        assertThat(result.getFileSize()).isEqualTo(VALID_PDF_BYTES.length);
        assertThat(result.getPrimary()).isTrue(); // automatically assigned true since no primary existed
        assertThat(result.getFileChecksum()).isNotNull();

        verify(documentStorageService).storeDocument(eq(100L), any(), any());
        verify(userDocumentRepository).save(any(UserDocument.class));
    }

    @Test
    @DisplayName("Upload valid DOCX document: succeeds with PK magic-byte validation")
    void uploadDocument_validDocx_success() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(userDocumentRepository.existsByUserIdAndPrimaryTrue(100L)).thenReturn(true);

        when(documentStorageService.storeDocument(eq(100L), any(), any()))
                .thenReturn("users/100/2026/10/uuid-Portfolio_CV.docx");

        when(userDocumentRepository.save(any(UserDocument.class))).thenAnswer(invocation -> {
            UserDocument doc = invocation.getArgument(0);
            doc.setId(2L);
            return doc;
        });

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "Portfolio_CV.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                VALID_DOCX_BYTES
        );

        FullProfileResponse.DocumentDTO result = profileService.uploadDocument(
                owner.getEmail(),
                "CV",
                "Portfolio doc",
                false,
                file
        );

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(2L);
        assertThat(result.getPrimary()).isFalse(); // previous primary exists, isPrimary parameter was false
        assertThat(result.getCategory()).isEqualTo("CV");
    }

    @Test
    @DisplayName("Upload rejected: empty file throws BadRequestException")
    void uploadDocument_emptyFile_rejected() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        MockMultipartFile emptyFile = new MockMultipartFile(
                "file",
                "empty.pdf",
                "application/pdf",
                new byte[0]
        );

        assertThrows(BadRequestException.class, () ->
                profileService.uploadDocument(owner.getEmail(), "RESUME", "desc", false, emptyFile));
    }

    @Test
    @DisplayName("Upload rejected: file exceeding 10MB limit throws BadRequestException")
    void uploadDocument_oversizedFile_rejected() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        byte[] oversizedBytes = new byte[10 * 1024 * 1024 + 1]; // 10MB + 1 byte
        MockMultipartFile largeFile = new MockMultipartFile(
                "file",
                "huge.pdf",
                "application/pdf",
                oversizedBytes
        );

        assertThrows(BadRequestException.class, () ->
                profileService.uploadDocument(owner.getEmail(), "RESUME", "desc", false, largeFile));
    }

    @Test
    @DisplayName("Upload rejected: disallowed file extension (e.g. .exe) throws BadRequestException")
    void uploadDocument_disallowedExtension_rejected() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        MockMultipartFile exeFile = new MockMultipartFile(
                "file",
                "malicious_script.exe",
                "application/octet-stream",
                new byte[]{0x4D, 0x5A, 0x00}
        );

        assertThrows(BadRequestException.class, () ->
                profileService.uploadDocument(owner.getEmail(), "RESUME", "desc", false, exeFile));
    }

    @Test
    @DisplayName("Upload rejected: spoofed magic bytes (renamed non-PDF) throws BadRequestException")
    void uploadDocument_spoofedMagicBytes_rejected() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        // Disguised as .pdf but content is arbitrary text without %PDF header
        MockMultipartFile spoofedPdf = new MockMultipartFile(
                "file",
                "fake_resume.pdf",
                "application/pdf",
                "This is not a real PDF file".getBytes(StandardCharsets.UTF_8)
        );

        assertThrows(BadRequestException.class, () ->
                profileService.uploadDocument(owner.getEmail(), "RESUME", "desc", false, spoofedPdf));
    }

    @Test
    @DisplayName("Upload rejected: path traversal in filename (.. or / or \\) throws BadRequestException")
    void uploadDocument_pathTraversal_rejected() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        MockMultipartFile traversalFile = new MockMultipartFile(
                "file",
                "../../etc/passwd.pdf",
                "application/pdf",
                VALID_PDF_BYTES
        );

        assertThrows(BadRequestException.class, () ->
                profileService.uploadDocument(owner.getEmail(), "RESUME", "desc", false, traversalFile));
    }

    @Test
    @DisplayName("List documents: returns user's documents ordered by creation date")
    void getDocuments_success() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        UserDocument doc1 = new UserDocument();
        doc1.setId(10L);
        doc1.setUser(owner);
        doc1.setOriginalFilename("Resume_2025.pdf");
        doc1.setPrimary(false);

        UserDocument doc2 = new UserDocument();
        doc2.setId(11L);
        doc2.setUser(owner);
        doc2.setOriginalFilename("Resume_2026.pdf");
        doc2.setPrimary(true);

        when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(100L))
                .thenReturn(List.of(doc2, doc1));

        List<FullProfileResponse.DocumentDTO> result = profileService.getDocuments(owner.getEmail());

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getId()).isEqualTo(11L);
        assertThat(result.get(0).getPrimary()).isTrue();
        assertThat(result.get(1).getId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("Get document by ID: IDOR prevention throws AccessDeniedException when accessing another user's document")
    void getDocumentById_idor_accessDenied() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        UserDocument otherDoc = new UserDocument();
        otherDoc.setId(55L);
        otherDoc.setUser(anotherUser);

        when(userDocumentRepository.findById(55L)).thenReturn(Optional.of(otherDoc));

        assertThrows(AccessDeniedException.class, () ->
                profileService.getDocumentById(owner.getEmail(), 55L));
    }

    @Test
    @DisplayName("Download document: returns byte content for owner")
    void downloadDocument_owner_success() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        UserDocument doc = new UserDocument();
        doc.setId(1L);
        doc.setUser(owner);
        doc.setOriginalFilename("My_Resume.pdf");
        doc.setMimeType("application/pdf");
        doc.setStorageReference("users/100/2026/10/file.pdf");
        doc.setFileSize((long) VALID_PDF_BYTES.length);

        when(userDocumentRepository.findById(1L)).thenReturn(Optional.of(doc));
        when(documentStorageService.retrieveDocument("users/100/2026/10/file.pdf"))
                .thenReturn(VALID_PDF_BYTES);

        byte[] content = profileService.downloadDocument(owner.getEmail(), 1L);

        assertThat(content).isEqualTo(VALID_PDF_BYTES);
    }

    @Test
    @DisplayName("Download document: IDOR prevention blocks unauthorized non-owner")
    void downloadDocument_idor_accessDenied() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        UserDocument otherDoc = new UserDocument();
        otherDoc.setId(2L);
        otherDoc.setUser(anotherUser);

        when(userDocumentRepository.findById(2L)).thenReturn(Optional.of(otherDoc));

        assertThrows(AccessDeniedException.class, () ->
                profileService.downloadDocument(owner.getEmail(), 2L));
    }

    @Test
    @DisplayName("Set primary resume: unsets previous primary resume and assigns new primary")
    void setPrimaryResume_updatesPreviousAndNewPrimary() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        UserDocument oldPrimary = new UserDocument();
        oldPrimary.setId(10L);
        oldPrimary.setUser(owner);
        oldPrimary.setPrimary(true);

        UserDocument newPrimary = new UserDocument();
        newPrimary.setId(20L);
        newPrimary.setUser(owner);
        newPrimary.setPrimary(false);

        when(userDocumentRepository.findById(20L)).thenReturn(Optional.of(newPrimary));
        when(userDocumentRepository.findByUserIdAndPrimaryTrue(100L)).thenReturn(Optional.of(oldPrimary));
        when(userDocumentRepository.save(any(UserDocument.class))).thenAnswer(i -> i.getArgument(0));

        profileService.setPrimaryResume(owner.getEmail(), 20L);

        assertThat(newPrimary.getPrimary()).isTrue();
        assertThat(oldPrimary.getPrimary()).isFalse();
        verify(userDocumentRepository, times(2)).save(any(UserDocument.class));
    }

    @Test
    @DisplayName("Set primary resume: IDOR prevention blocks non-owner")
    void setPrimaryResume_idor_accessDenied() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        UserDocument otherDoc = new UserDocument();
        otherDoc.setId(99L);
        otherDoc.setUser(anotherUser);

        when(userDocumentRepository.findById(99L)).thenReturn(Optional.of(otherDoc));

        assertThrows(AccessDeniedException.class, () ->
                profileService.setPrimaryResume(owner.getEmail(), 99L));
    }

    @Test
    @DisplayName("Delete document: removes database metadata and triggers safe file storage cleanup")
    void deleteDocument_success() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        UserDocument doc = new UserDocument();
        doc.setId(7L);
        doc.setUser(owner);
        doc.setStorageReference("users/100/2026/10/delete_me.pdf");

        when(userDocumentRepository.findById(7L)).thenReturn(Optional.of(doc));

        profileService.deleteDocument(owner.getEmail(), 7L);

        verify(userDocumentRepository).delete(doc);
        verify(documentStorageService).deleteDocument("users/100/2026/10/delete_me.pdf");
    }

    @Test
    @DisplayName("Delete document: IDOR prevention blocks non-owner from deleting another user's document")
    void deleteDocument_idor_accessDenied() {
        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));

        UserDocument otherDoc = new UserDocument();
        otherDoc.setId(8L);
        otherDoc.setUser(anotherUser);

        when(userDocumentRepository.findById(8L)).thenReturn(Optional.of(otherDoc));

        assertThrows(AccessDeniedException.class, () ->
                profileService.deleteDocument(owner.getEmail(), 8L));
        verify(userDocumentRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Public profile view: documents are redacted/empty for non-owner, non-admin viewers")
    void getFullProfile_publicViewer_documentsRedacted() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(owner));

        UserProfile profile = new UserProfile();
        profile.setUser(owner);
        profile.setCustomUrl("candidate-slug");
        profile.setFirstName("Candidate");
        profile.setLastName("User");
        when(userProfileRepository.findByUserId(100L)).thenReturn(Optional.of(profile));

        // Stub empty lists for profile sections
        when(educationRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(Collections.emptyList());
        when(experienceRepository.findByUserIdOrderByStartYearDesc(100L)).thenReturn(Collections.emptyList());
        when(certificationRepository.findByUserIdOrderByIdDesc(100L)).thenReturn(Collections.emptyList());
        when(projectRepository.findByUserIdOrderByIdDesc(100L)).thenReturn(Collections.emptyList());
        when(skillRepository.findByUserId(100L)).thenReturn(Collections.emptyList());
        when(volunteerRepository.findByUserIdOrderByIdDesc(100L)).thenReturn(Collections.emptyList());
        when(honorRepository.findByUserIdOrderByIdDesc(100L)).thenReturn(Collections.emptyList());
        when(publicationRepository.findByUserIdOrderByIdDesc(100L)).thenReturn(Collections.emptyList());
        when(patentRepository.findByUserIdOrderByIdDesc(100L)).thenReturn(Collections.emptyList());
        when(testScoreRepository.findByUserIdOrderByIdDesc(100L)).thenReturn(Collections.emptyList());
        when(courseRepository.findByUserIdOrderByIdDesc(100L)).thenReturn(Collections.emptyList());
        when(organizationRepository.findByUserIdOrderByIdDesc(100L)).thenReturn(Collections.emptyList());
        when(causeRepository.findByUserId(100L)).thenReturn(Collections.emptyList());
        when(careerBreakRepository.findByUserIdOrderByIdDesc(100L)).thenReturn(Collections.emptyList());
        when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(100L)).thenReturn(Collections.emptyList());

        when(profileIdentityService.isProfileEligible(com.hyrrapp.modules.follow.domain.ProfileType.USER, 100L)).thenReturn(true);
        when(profileIdentityService.resolveViewerStatus(any(), eq(com.hyrrapp.modules.follow.domain.ProfileType.USER), eq(100L)))
                .thenReturn(com.hyrrapp.modules.follow.dto.FollowStatusResponse.builder().isFollowing(false).followerCount(0L).followingCount(0L).build());

        // When another user views candidate 100's profile
        FullProfileResponse response = profileService.getFullProfileByUserId(100L, anotherUserPrincipal);

        assertThat(response).isNotNull();
        assertThat(response.getDocuments()).isEmpty();
    }

    @Test
    @DisplayName("LocalFileSystemProfileDocumentStorageService: physical file store, retrieve, and delete operations")
    void localFileSystemStorage_lifecycle_success(@TempDir Path tempDir) {
        LocalFileSystemProfileDocumentStorageService storage =
                new LocalFileSystemProfileDocumentStorageService(tempDir.toString());

        String storageRef = storage.storeDocument(100L, "test_resume.pdf", VALID_PDF_BYTES);

        assertThat(storageRef).startsWith("users/100/");
        assertThat(storageRef).endsWith("-test_resume.pdf");
        assertThat(storage.exists(storageRef)).isTrue();

        // Verify content can be retrieved
        byte[] retrieved = storage.retrieveDocument(storageRef);
        assertThat(retrieved).isEqualTo(VALID_PDF_BYTES);

        // Verify deletion
        storage.deleteDocument(storageRef);
        assertThat(storage.exists(storageRef)).isFalse();
        assertThrows(IllegalArgumentException.class, () -> storage.retrieveDocument(storageRef));
    }

    @Test
    @DisplayName("LocalFileSystemProfileDocumentStorageService: path traversal attempt in retrieveDocument is rejected")
    void localFileSystemStorage_pathTraversal_rejected(@TempDir Path tempDir) {
        LocalFileSystemProfileDocumentStorageService storage =
                new LocalFileSystemProfileDocumentStorageService(tempDir.toString());

        assertThrows(SecurityException.class, () ->
                storage.retrieveDocument("../../../windows/system32/cmd.exe"));
    }

    @Test
    @DisplayName("ProfileController: documents endpoints return standard ApiResponse wraps and download headers")
    void profileController_endpoints_responseContracts() {
        FullProfileResponse.DocumentDTO dto = FullProfileResponse.DocumentDTO.builder()
                .id(1L)
                .originalFilename("resume.pdf")
                .mimeType("application/pdf")
                .primary(true)
                .category("RESUME")
                .build();

        when(userRepository.findByEmail(owner.getEmail())).thenReturn(Optional.of(owner));
        when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(100L)).thenReturn(Collections.emptyList());

        ResponseEntity<ApiResponse<List<FullProfileResponse.DocumentDTO>>> listResponse =
                profileController.getDocuments(ownerPrincipal);
        assertThat(listResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(listResponse.getBody().isSuccess()).isTrue();

        // Test download endpoint headers
        UserDocument doc = new UserDocument();
        doc.setId(1L);
        doc.setUser(owner);
        doc.setOriginalFilename("resume.pdf");
        doc.setMimeType("application/pdf");
        doc.setStorageReference("users/100/ref.pdf");

        when(userDocumentRepository.findById(1L)).thenReturn(Optional.of(doc));
        when(documentStorageService.retrieveDocument("users/100/ref.pdf")).thenReturn(VALID_PDF_BYTES);

        ResponseEntity<byte[]> downloadResponse = profileController.downloadDocument(ownerPrincipal, 1L);
        assertThat(downloadResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(downloadResponse.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(downloadResponse.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .isEqualTo("attachment; filename=\"resume.pdf\"");
        assertThat(downloadResponse.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(downloadResponse.getBody()).isEqualTo(VALID_PDF_BYTES);
    }
}
