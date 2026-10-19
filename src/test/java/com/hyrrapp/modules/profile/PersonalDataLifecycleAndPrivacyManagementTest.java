package com.hyrrapp.modules.profile;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.TokenBlacklistService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.user.controller.UserDataLifecycleController;
import com.hyrrapp.modules.user.dto.lifecycle.*;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.DataRetentionService;
import com.hyrrapp.modules.user.service.impl.DataRetentionServiceImpl;
import com.hyrrapp.modules.user.service.impl.UserDataLifecycleServiceImpl;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class PersonalDataLifecycleAndPrivacyManagementTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserConsentRepository userConsentRepository;
    @Mock
    private UserConsentHistoryRepository userConsentHistoryRepository;
    @Mock
    private UserDataExportRequestRepository dataExportRequestRepository;
    @Mock
    private UserDeletionRequestRepository deletionRequestRepository;
    @Mock
    private UserCorrectionRequestRepository correctionRequestRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserProfilePrivacyRepository userProfilePrivacyRepository;
    @Mock
    private UserExperienceRepository userExperienceRepository;
    @Mock
    private UserEducationRepository userEducationRepository;
    @Mock
    private UserSkillRepository userSkillRepository;
    @Mock
    private UserProjectRepository userProjectRepository;
    @Mock
    private UserCertificationRepository userCertificationRepository;
    @Mock
    private UserHonorRepository userHonorRepository;
    @Mock
    private UserCauseRepository userCauseRepository;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private UserJobPreferenceRepository userJobPreferenceRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private TokenBlacklistService tokenBlacklistService;
    @Mock
    private HttpServletRequest servletRequest;

    private UserDataLifecycleServiceImpl lifecycleService;
    private DataRetentionService retentionService;
    private UserDataLifecycleController lifecycleController;

    private User testUser;
    private User otherUser;
    private UserPrincipal testPrincipal;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        lifecycleService = new UserDataLifecycleServiceImpl(
                userRepository,
                userConsentRepository,
                userConsentHistoryRepository,
                dataExportRequestRepository,
                deletionRequestRepository,
                correctionRequestRepository,
                companyMemberRepository,
                userProfileRepository,
                userProfilePrivacyRepository,
                userExperienceRepository,
                userEducationRepository,
                userSkillRepository,
                userProjectRepository,
                userCertificationRepository,
                userHonorRepository,
                userCauseRepository,
                userDocumentRepository,
                userJobPreferenceRepository,
                passwordEncoder,
                tokenBlacklistService
        );

        retentionService = new DataRetentionServiceImpl(lifecycleService);
        lifecycleController = new UserDataLifecycleController(lifecycleService);

        testUser = User.builder()
                .id(101L)
                .firstName("Koram")
                .lastName("Reddy")
                .email("koram@example.com")
                .password("$2a$10$hashedPasswordSecret")
                .role(Role.USER)
                .active(true)
                .deleted(false)
                .createdAt(LocalDateTime.now().minusMonths(6))
                .build();

        otherUser = User.builder()
                .id(202L)
                .firstName("Alice")
                .lastName("Smith")
                .email("alice@example.com")
                .password("$2a$10$anotherHashedSecret")
                .role(Role.USER)
                .active(true)
                .deleted(false)
                .build();

        testPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("koram@example.com")
                .firstName("Koram")
                .lastName("Reddy")
                .role(Role.USER)
                .enabled(true)
                .authorities(Collections.emptyList())
                .build();
    }

    // =========================================================================
    // 1. CONSENT TESTS
    // =========================================================================

    @Test
    @DisplayName("Retrieve consents returns default state for non-explicit choices and saved values")
    void testGetConsents_ReturnsAllCategoriesWithDefaults() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(userConsentRepository.findByUserId(101L)).thenReturn(List.of(
                UserConsent.builder()
                        .user(testUser)
                        .consentType(ConsentType.MARKETING_COMMUNICATIONS)
                        .status(ConsentStatus.GRANTED)
                        .policyVersion("2026.1")
                        .updatedAt(LocalDateTime.now())
                        .build()
        ));

        List<ConsentPreferenceDto> result = lifecycleService.getConsents(101L);

        assertThat(result).hasSize(ConsentType.values().length);
        ConsentPreferenceDto terms = result.stream().filter(c -> c.getConsentType().equals("TERMS_OF_SERVICE")).findFirst().orElseThrow();
        assertThat(terms.isMandatory()).isTrue();
        assertThat(terms.getStatus()).isEqualTo("GRANTED");

        ConsentPreferenceDto marketing = result.stream().filter(c -> c.getConsentType().equals("MARKETING_COMMUNICATIONS")).findFirst().orElseThrow();
        assertThat(marketing.isWithdrawable()).isTrue();
        assertThat(marketing.getStatus()).isEqualTo("GRANTED");

        ConsentPreferenceDto analytics = result.stream().filter(c -> c.getConsentType().equals("ANALYTICS_PERSONALIZATION")).findFirst().orElseThrow();
        assertThat(analytics.getStatus()).isEqualTo("WITHDRAWN");
    }

    @Test
    @DisplayName("Updating consent updates preference and appends immutable audit history")
    void testUpdateConsents_SavesAndLogsHistory() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(userConsentRepository.findByUserIdAndConsentType(101L, ConsentType.MARKETING_COMMUNICATIONS))
                .thenReturn(Optional.empty());

        UpdateConsentRequest request = UpdateConsentRequest.builder()
                .preferences(List.of(
                        UpdateConsentRequest.ConsentItem.builder()
                                .consentType("MARKETING_COMMUNICATIONS")
                                .granted(true)
                                .policyVersion("2026.1")
                                .build()
                ))
                .build();

        lifecycleService.updateConsents(101L, request, "127.0.0.1", "Mozilla/5.0");

        verify(userConsentRepository, times(1)).save(any(UserConsent.class));
        ArgumentCaptor<UserConsentHistory> historyCaptor = ArgumentCaptor.forClass(UserConsentHistory.class);
        verify(userConsentHistoryRepository, times(1)).save(historyCaptor.capture());

        UserConsentHistory captured = historyCaptor.getValue();
        assertThat(captured.getConsentType()).isEqualTo(ConsentType.MARKETING_COMMUNICATIONS);
        assertThat(captured.getAction()).isEqualTo("GRANTED");
        assertThat(captured.getIpAddress()).isEqualTo("127.0.0.1");
    }

    @Test
    @DisplayName("Attempting to withdraw mandatory consent throws BadRequestException")
    void testWithdrawMandatoryConsent_ThrowsBadRequest() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));

        UpdateConsentRequest request = UpdateConsentRequest.builder()
                .preferences(List.of(
                        UpdateConsentRequest.ConsentItem.builder()
                                .consentType("TERMS_OF_SERVICE")
                                .granted(false)
                                .build()
                ))
                .build();

        assertThatThrownBy(() -> lifecycleService.updateConsents(101L, request, "127.0.0.1", "UserAgent"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Mandatory consent cannot be withdrawn");
    }

    @Test
    @DisplayName("Submitting unsupported consent category throws BadRequestException")
    void testUnsupportedConsentCategory_ThrowsBadRequest() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));

        UpdateConsentRequest request = UpdateConsentRequest.builder()
                .preferences(List.of(
                        UpdateConsentRequest.ConsentItem.builder()
                                .consentType("INVALID_UNKNOWN_CATEGORY")
                                .granted(true)
                                .build()
                ))
                .build();

        assertThatThrownBy(() -> lifecycleService.updateConsents(101L, request, "127.0.0.1", "UserAgent"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unsupported consent category");
    }

    // =========================================================================
    // 2. DATA INVENTORY TESTS
    // =========================================================================

    @Test
    @DisplayName("Personal data inventory returns all platform storage categories and classifications")
    void testDataInventory_ReturnsCategories() {
        DataInventoryDto.InventoryListResponse inventory = lifecycleService.getDataInventory(101L);

        assertThat(inventory.getTotalCategories()).isGreaterThanOrEqualTo(14);
        assertThat(inventory.getCategories())
                .anyMatch(c -> c.getCategoryName().contains("Account Identity") && c.getClassification().equals("PERSONAL"))
                .anyMatch(c -> c.getCategoryName().contains("Company Memberships") && c.getClassification().contains("COMPANY_OWNED"))
                .anyMatch(c -> c.getCategoryName().contains("Authentication Credentials") && !c.isIncludedInExport());
    }

    // =========================================================================
    // 3. PERSONAL DATA EXPORT TESTS
    // =========================================================================

    @Test
    @DisplayName("Request data export generates machine-readable JSON omitting secrets and disk paths")
    void testRequestDataExport_GeneratesCleanSanitizedJson() throws Exception {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(userProfileRepository.findByUserId(101L)).thenReturn(Optional.of(
                UserProfile.builder()
                        .headline("Senior Java Engineer")
                        .aboutSummary("Passionate builder")
                        .city("Hyderabad")
                        .country("India")
                        .phone("+91-9999999999")
                        .build()
        ));
        when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(
                UserDocument.builder()
                        .id(44L)
                        .originalFilename("Koram_Resume.pdf")
                        .category("RESUME")
                        .mimeType("application/pdf")
                        .fileSize(102400L)
                        .storageReference("/internal/server/disk/storage/secret/path/Koram_Resume.pdf")
                        .primary(true)
                        .createdAt(LocalDateTime.now())
                        .build()
        ));

        when(dataExportRequestRepository.save(any(UserDataExportRequest.class)))
                .thenAnswer(inv -> {
                    UserDataExportRequest r = inv.getArgument(0);
                    r.setId(77L);
                    return r;
                });

        DataExportRequestDto exportDto = lifecycleService.requestDataExport(101L);

        assertThat(exportDto.getStatus()).isEqualTo("COMPLETED");
        assertThat(exportDto.getDownloadUrl()).contains("/api/profile/data-export/download?token=");
        assertThat(exportDto.getFileSizeBytes()).isGreaterThan(0);

        // Verify token lookup for download
        String token = exportDto.getDownloadUrl().substring(exportDto.getDownloadUrl().indexOf("token=") + 6);
        when(dataExportRequestRepository.findByDownloadToken(token)).thenReturn(Optional.of(
                UserDataExportRequest.builder()
                        .id(77L)
                        .user(testUser)
                        .status(DataExportStatus.COMPLETED)
                        .downloadToken(token)
                        .expiresAt(LocalDateTime.now().plusHours(24))
                        .build()
        ));

        byte[] downloadedBytes = lifecycleService.downloadDataExport(101L, token);
        String jsonContent = new String(downloadedBytes, StandardCharsets.UTF_8);

        // Parse JSON
        JsonNode root = objectMapper.readTree(jsonContent);
        assertThat(root.has("metadata")).isTrue();
        assertThat(root.get("metadata").get("userId").asLong()).isEqualTo(101L);
        assertThat(root.get("personalProfile").get("headline").asText()).isEqualTo("Senior Java Engineer");

        // CRITICAL SECURITY ASSERTIONS:
        // Must NEVER contain bcrypt password hash or internal storage filesystem paths
        assertThat(jsonContent).doesNotContain("$2a$10$hashedPasswordSecret");
        assertThat(jsonContent).doesNotContain("/internal/server/disk/storage/secret/path");
        assertThat(root.has("excludedCategories")).isTrue();
    }

    @Test
    @DisplayName("Downloading another user's export is forbidden")
    void testDownloadDataExport_CrossUserForbidden() {
        when(dataExportRequestRepository.findByDownloadToken("secret-token-alice")).thenReturn(Optional.of(
                UserDataExportRequest.builder()
                        .id(88L)
                        .user(otherUser) // Alice (id 202)
                        .status(DataExportStatus.COMPLETED)
                        .downloadToken("secret-token-alice")
                        .expiresAt(LocalDateTime.now().plusHours(24))
                        .build()
        ));

        // Koram (101) tries to download Alice's export
        assertThatThrownBy(() -> lifecycleService.downloadDataExport(101L, "secret-token-alice"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unauthorized: This export belongs to another account");
    }

    @Test
    @DisplayName("Downloading expired data export throws BadRequestException")
    void testDownloadDataExport_Expired() {
        when(dataExportRequestRepository.findByDownloadToken("expired-token")).thenReturn(Optional.of(
                UserDataExportRequest.builder()
                        .id(89L)
                        .user(testUser)
                        .status(DataExportStatus.COMPLETED)
                        .downloadToken("expired-token")
                        .expiresAt(LocalDateTime.now().minusHours(1)) // Expired 1 hour ago
                        .build()
        ));

        assertThatThrownBy(() -> lifecycleService.downloadDataExport(101L, "expired-token"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Data export has expired");
    }

    // =========================================================================
    // 4. ACCOUNT DELETION TESTS & DEPENDENCY CHECKS
    // =========================================================================

    @Test
    @DisplayName("Account deletion is BLOCKED when user is sole active Owner of a company")
    void testRequestAccountDeletion_BlockedWhenSoleCompanyOwner() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(deletionRequestRepository.findFirstByUserIdAndStatusInOrderByCreatedAtDesc(eq(101L), anyCollection()))
                .thenReturn(Optional.empty());

        Company testCompany = new Company();
        testCompany.setId(500L);
        testCompany.setName("Acme Innovations Inc");

        CompanyMember ownerMember = CompanyMember.builder()
                .id(901L)
                .user(testUser)
                .company(testCompany)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        when(companyMemberRepository.findByUserId(101L)).thenReturn(List.of(ownerMember));
        // There are no other owners in this company
        when(companyMemberRepository.findByCompanyIdAndRole(500L, CompanyRole.COMPANY_OWNER))
                .thenReturn(List.of(ownerMember));

        when(deletionRequestRepository.save(any(UserDeletionRequest.class)))
                .thenAnswer(inv -> {
                    UserDeletionRequest r = inv.getArgument(0);
                    r.setId(99L);
                    return r;
                });

        CreateDeletionRequest request = CreateDeletionRequest.builder()
                .reason("Closing my career account")
                .build();

        DeletionRequestDto response = lifecycleService.requestAccountDeletion(101L, request);

        assertThat(response.isBlocked()).isTrue();
        assertThat(response.getStatus()).isEqualTo("BLOCKED_DEPENDENCY");
        assertThat(response.getBlockerReason()).contains("sole active Owner of company 'Acme Innovations Inc'");
        assertThat(response.getBlockerReason()).contains("transfer ownership");
    }

    @Test
    @DisplayName("Account deletion schedules with 14-day grace period when no blocker dependencies exist")
    void testRequestAccountDeletion_ScheduledSuccess() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(deletionRequestRepository.findFirstByUserIdAndStatusInOrderByCreatedAtDesc(eq(101L), anyCollection()))
                .thenReturn(Optional.empty());
        when(companyMemberRepository.findByUserId(101L)).thenReturn(Collections.emptyList());

        when(deletionRequestRepository.save(any(UserDeletionRequest.class)))
                .thenAnswer(inv -> {
                    UserDeletionRequest r = inv.getArgument(0);
                    r.setId(105L);
                    return r;
                });

        CreateDeletionRequest request = CreateDeletionRequest.builder()
                .reason("No longer looking for jobs")
                .build();

        DeletionRequestDto response = lifecycleService.requestAccountDeletion(101L, request);

        assertThat(response.isBlocked()).isFalse();
        assertThat(response.getStatus()).isEqualTo("SCHEDULED");
        assertThat(response.getGracePeriodEndsAt()).isAfter(LocalDateTime.now().plusDays(13));
        verify(tokenBlacklistService, times(1)).clearRevocationsForUser("koram@example.com");
    }

    @Test
    @DisplayName("User can cancel scheduled account deletion during grace period")
    void testCancelAccountDeletion_Success() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));

        UserDeletionRequest scheduled = UserDeletionRequest.builder()
                .id(105L)
                .user(testUser)
                .status(DeletionRequestStatus.SCHEDULED)
                .gracePeriodEndsAt(LocalDateTime.now().plusDays(10))
                .build();

        when(deletionRequestRepository.findFirstByUserIdAndStatusInOrderByCreatedAtDesc(eq(101L), eq(List.of(DeletionRequestStatus.SCHEDULED))))
                .thenReturn(Optional.of(scheduled));

        when(deletionRequestRepository.save(any(UserDeletionRequest.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        DeletionRequestDto result = lifecycleService.cancelDeletionRequest(101L);

        assertThat(result.getStatus()).isEqualTo("CANCELLED");
        assertThat(result.getInstructions()).contains("cancelled successfully");
    }

    @Test
    @DisplayName("Permanent execution deactivates user and completes deletion request")
    void testExecuteAccountDeletion_DeactivatesAndCompletes() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        UserDeletionRequest scheduled = UserDeletionRequest.builder()
                .id(105L)
                .user(testUser)
                .status(DeletionRequestStatus.SCHEDULED)
                .build();

        when(deletionRequestRepository.findFirstByUserIdAndStatusInOrderByCreatedAtDesc(eq(101L), eq(List.of(DeletionRequestStatus.SCHEDULED))))
                .thenReturn(Optional.of(scheduled));

        lifecycleService.executeAccountDeletion(101L, "admin@hirrapp.com");

        assertThat(testUser.isDeleted()).isTrue();
        assertThat(testUser.isActive()).isFalse();
        assertThat(testUser.getDeletedAt()).isNotNull();
        verify(userRepository, times(1)).save(testUser);
        assertThat(scheduled.getStatus()).isEqualTo(DeletionRequestStatus.COMPLETED);
        verify(deletionRequestRepository, times(1)).save(scheduled);
    }

    // =========================================================================
    // 5. CORRECTION REQUESTS TESTS
    // =========================================================================

    @Test
    @DisplayName("Submitting formal correction request creates pending record")
    void testSubmitCorrectionRequest_CreatesPendingRecord() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(correctionRequestRepository.save(any(UserCorrectionRequest.class)))
                .thenAnswer(inv -> {
                    UserCorrectionRequest r = inv.getArgument(0);
                    r.setId(301L);
                    return r;
                });

        CreateCorrectionRequest request = CreateCorrectionRequest.builder()
                .fieldName("Legal Name")
                .currentValue("Koram Reddy")
                .requestedValue("Koram Yashwanth Reddy")
                .reason("Name correction to match official government ID")
                .build();

        CorrectionRequestDto result = lifecycleService.submitCorrectionRequest(101L, request);

        assertThat(result.getId()).isEqualTo(301L);
        assertThat(result.getFieldName()).isEqualTo("Legal Name");
        assertThat(result.getRequestedValue()).isEqualTo("Koram Yashwanth Reddy");
        assertThat(result.getStatus()).isEqualTo("PENDING");
    }

    // =========================================================================
    // 6. UNIFIED PRIVACY REQUESTS
    // =========================================================================

    @Test
    @DisplayName("Unified privacy requests combines exports, deletions, and corrections in chronological order")
    void testGetAllPrivacyRequests_CombinesAllCategories() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        LocalDateTime now = LocalDateTime.now();

        when(dataExportRequestRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(
                UserDataExportRequest.builder()
                        .id(11L)
                        .exportFormat("JSON")
                        .status(DataExportStatus.COMPLETED)
                        .fileSizeBytes(4096L)
                        .createdAt(now.minusHours(5))
                        .build()
        ));

        when(deletionRequestRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(
                UserDeletionRequest.builder()
                        .id(22L)
                        .status(DeletionRequestStatus.SCHEDULED)
                        .reason("Relocating")
                        .createdAt(now.minusHours(2))
                        .build()
        ));

        when(correctionRequestRepository.findByUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(
                UserCorrectionRequest.builder()
                        .id(33L)
                        .fieldName("Email")
                        .requestedValue("new@example.com")
                        .status(CorrectionRequestStatus.PENDING)
                        .createdAt(now.minusHours(1))
                        .build()
        ));

        List<PrivacyRequestSummaryDto> summaries = lifecycleService.getAllPrivacyRequests(101L);

        assertThat(summaries).hasSize(3);
        // Most recent first: Correction (1 hr ago), Deletion (2 hrs ago), Export (5 hrs ago)
        assertThat(summaries.get(0).getRequestType()).isEqualTo("DATA_CORRECTION");
        assertThat(summaries.get(1).getRequestType()).isEqualTo("ACCOUNT_DELETION");
        assertThat(summaries.get(2).getRequestType()).isEqualTo("DATA_EXPORT");
    }

    // =========================================================================
    // 7. RETENTION SERVICE TESTS
    // =========================================================================

    @Test
    @DisplayName("Data retention service cleans up expired exports and executes matured deletions")
    void testDataRetentionService_CleansExpiredAndProcessesDeletions() {
        LocalDateTime past = LocalDateTime.now().minusDays(1);

        UserDataExportRequest expiredExport = UserDataExportRequest.builder()
                .id(501L)
                .status(DataExportStatus.COMPLETED)
                .downloadToken("old-token")
                .expiresAt(past)
                .build();

        when(dataExportRequestRepository.findByStatusAndExpiresAtBefore(eq(DataExportStatus.COMPLETED), any(LocalDateTime.class)))
                .thenReturn(List.of(expiredExport));

        int cleanedExports = retentionService.cleanupExpiredDataExports();

        assertThat(cleanedExports).isEqualTo(1);
        assertThat(expiredExport.getStatus()).isEqualTo(DataExportStatus.EXPIRED);
        assertThat(expiredExport.getDownloadToken()).isNull();

        // Process deletions past grace period
        UserDeletionRequest matureDeletion = UserDeletionRequest.builder()
                .id(601L)
                .user(testUser)
                .status(DeletionRequestStatus.SCHEDULED)
                .gracePeriodEndsAt(past)
                .build();

        when(deletionRequestRepository.findByStatusAndGracePeriodEndsAtBefore(eq(DeletionRequestStatus.SCHEDULED), any(LocalDateTime.class)))
                .thenReturn(List.of(matureDeletion));
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(deletionRequestRepository.findFirstByUserIdAndStatusInOrderByCreatedAtDesc(eq(101L), anyCollection()))
                .thenReturn(Optional.of(matureDeletion));

        int processedDeletions = retentionService.processScheduledAccountDeletions();

        assertThat(processedDeletions).isEqualTo(1);
        assertThat(testUser.isDeleted()).isTrue();
    }

    // =========================================================================
    // 8. CONTROLLER ENDPOINTS VALIDATION
    // =========================================================================

    @Test
    @DisplayName("Controller endpoint returns ApiResponse envelope with valid data")
    void testController_GetConsentsApiResponse() {
        when(userRepository.findById(101L)).thenReturn(Optional.of(testUser));
        when(userConsentRepository.findByUserId(101L)).thenReturn(Collections.emptyList());

        ResponseEntity<ApiResponse<List<ConsentPreferenceDto>>> response = lifecycleController.getMyConsents(testPrincipal);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData()).isNotEmpty();
    }
}
