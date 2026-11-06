package com.hyrrapp.modules.resumeintelligence.comparison;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.comparison.dto.*;
import com.hyrrapp.modules.resumeintelligence.comparison.enums.ChangeCategory;
import com.hyrrapp.modules.resumeintelligence.comparison.service.impl.ResumeVersionComparisonServiceImpl;
import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.contact.service.ResumeContactExtractionService;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedCertificationRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedEducationRecordDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
import com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto;
import com.hyrrapp.modules.resumeintelligence.quality.service.ResumeQualityAssessmentService;
import com.hyrrapp.modules.resumeintelligence.skills.dto.CanonicalSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ProcessingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeExtractionResultRepository;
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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 21: Resume Version Comparison & Change Intelligence Service Tests")
class ResumeVersionComparisonServiceTest {

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private ResumeVersionRepository resumeVersionRepository;

    @Mock
    private ResumeExtractionResultRepository extractionResultRepository;

    @Mock
    private ResumeVersionService resumeVersionService;

    @Mock
    private ObjectProvider<ResumeContactExtractionService> contactServiceProvider;
    @Mock
    private ResumeContactExtractionService contactService;

    @Mock
    private ObjectProvider<ResumeExperienceExtractionService> experienceServiceProvider;
    @Mock
    private ResumeExperienceExtractionService experienceService;

    @Mock
    private ObjectProvider<ResumeQualificationsExtractionService> qualificationsServiceProvider;
    @Mock
    private ResumeQualificationsExtractionService qualificationsService;

    @Mock
    private ObjectProvider<ResumeSkillCanonicalizationService> skillServiceProvider;
    @Mock
    private ResumeSkillCanonicalizationService skillService;

    @Mock
    private ObjectProvider<ResumeQualityAssessmentService> qualityServiceProvider;
    @Mock
    private ResumeQualityAssessmentService qualityService;

    private ResumeVersionComparisonServiceImpl comparisonService;

    private UserPrincipal testPrincipal;
    private User testUser;
    private UserDocument testDoc;
    private ResumeVersion version1;
    private ResumeVersion version2;

    @BeforeEach
    void setUp() {
        comparisonService = new ResumeVersionComparisonServiceImpl(
                userDocumentRepository,
                resumeVersionRepository,
                extractionResultRepository,
                resumeVersionService,
                contactServiceProvider,
                experienceServiceProvider,
                qualificationsServiceProvider,
                skillServiceProvider,
                qualityServiceProvider
        );

        testPrincipal = UserPrincipal.builder()
                .id(42L)
                .email("candidate42@hirrapp.com")
                .role(com.hyrrapp.modules.auth.entity.Role.USER)
                .build();

        testUser = User.builder()
                .id(42L)
                .email("candidate42@hirrapp.com")
                .build();

        testDoc = UserDocument.builder()
                .id(100L)
                .userId(42L)
                .user(testUser)
                .originalFilename("Alice_Resume_2026.pdf")
                .fileSize(102400L)
                .fileChecksum("hash_root_v1")
                .build();

        version1 = ResumeVersion.builder()
                .id(1L)
                .candidateId(42L)
                .documentId(100L)
                .rootDocumentId(100L)
                .versionNumber(1)
                .fileName("Alice_Resume_v1.pdf")
                .fileSize(100000L)
                .fileChecksum("checksum_v1")
                .processingStatus(ProcessingStatus.PARSED)
                .build();

        version2 = ResumeVersion.builder()
                .id(2L)
                .candidateId(42L)
                .documentId(101L)
                .rootDocumentId(100L)
                .versionNumber(2)
                .fileName("Alice_Resume_v2.pdf")
                .fileSize(105000L)
                .fileChecksum("checksum_v2")
                .processingStatus(ProcessingStatus.PARSED)
                .build();
    }

    @Test
    @DisplayName("Compare Versions: Detects newly added skills and field-level changes accurately")
    void testCompareVersions_DetectsSkillsAndFieldChanges() {
        when(userDocumentRepository.findById(100L)).thenReturn(Optional.of(testDoc));
        when(resumeVersionRepository.findByRootDocumentIdAndVersionNumber(100L, 1)).thenReturn(Optional.of(version1));
        when(resumeVersionRepository.findByRootDocumentIdAndVersionNumber(100L, 2)).thenReturn(Optional.of(version2));

        when(resumeVersionService.getVersionByNumber(any(), eq(100L), eq(1)))
                .thenReturn(ResumeVersionDto.builder().versionNumber(1).fileName("v1.pdf").build());
        when(resumeVersionService.getVersionByNumber(any(), eq(100L), eq(2)))
                .thenReturn(ResumeVersionDto.builder().versionNumber(2).fileName("v2.pdf").build());

        // Diagnostics mock
        when(extractionResultRepository.findByResumeVersionId(1L)).thenReturn(Optional.of(
                ResumeExtractionResultEntity.builder().pageCount(1).wordCount(400).lineCount(50).build()));
        when(extractionResultRepository.findByResumeVersionId(2L)).thenReturn(Optional.of(
                ResumeExtractionResultEntity.builder().pageCount(2).wordCount(550).lineCount(65).build()));

        // Skills mock
        when(skillServiceProvider.getIfAvailable()).thenReturn(skillService);
        ResumeSkillCanonicalizationProfileDto skillsV1 = ResumeSkillCanonicalizationProfileDto.builder()
                .canonicalSkills(List.of(
                        CanonicalSkillMatchDto.builder().canonicalSkillId(10L).canonicalName("Java").confidenceScore(0.95).build(),
                        CanonicalSkillMatchDto.builder().canonicalSkillId(20L).canonicalName("PostgreSQL").confidenceScore(0.85).build()
                )).build();
        ResumeSkillCanonicalizationProfileDto skillsV2 = ResumeSkillCanonicalizationProfileDto.builder()
                .canonicalSkills(List.of(
                        CanonicalSkillMatchDto.builder().canonicalSkillId(10L).canonicalName("Java").confidenceScore(0.95).build(),
                        CanonicalSkillMatchDto.builder().canonicalSkillId(20L).canonicalName("PostgreSQL").confidenceScore(0.85).build(),
                        CanonicalSkillMatchDto.builder().canonicalSkillId(30L).canonicalName("Spring Boot").confidenceScore(0.98).build()
                )).build();
        when(skillService.getSkillsForVersion(any(), eq(100L), eq(1))).thenReturn(skillsV1);
        when(skillService.getSkillsForVersion(any(), eq(100L), eq(2))).thenReturn(skillsV2);

        // Quality mock
        when(qualityServiceProvider.getIfAvailable()).thenReturn(qualityService);
        when(qualityService.getAssessmentForVersion(any(), eq(100L), eq(1)))
                .thenReturn(ResumeQualityAssessmentProfileDto.builder().overallScore(72).ruleSetVersion("v18").build());
        when(qualityService.getAssessmentForVersion(any(), eq(100L), eq(2)))
                .thenReturn(ResumeQualityAssessmentProfileDto.builder().overallScore(85).ruleSetVersion("v18").build());

        ResumeVersionComparisonResultDto result = comparisonService.compareVersions(testPrincipal, 100L, 1, 2);

        assertNotNull(result);
        assertEquals(100L, result.getRootDocumentId());
        assertTrue(result.getComparisonDirection().contains("v1 -> v2"));

        // Verify Skill changes
        List<SkillChangeDto> skillChanges = result.getSkillChanges();
        assertEquals(3, skillChanges.size());

        SkillChangeDto addedSkill = skillChanges.stream()
                .filter(s -> s.getChangeCategory() == ChangeCategory.ADDED)
                .findFirst().orElse(null);
        assertNotNull(addedSkill);
        assertEquals("Spring Boot", addedSkill.getSkillName());
        assertEquals(30L, addedSkill.getCanonicalSkillId());

        // Verify Quality delta
        assertNotNull(result.getQualityComparison());
        assertTrue(result.getQualityComparison().isComparable());
        assertEquals(13, result.getQualityComparison().getScoreDelta());

        // Verify Summary
        assertEquals(1, result.getSummary().getAddedCount());
        assertTrue(result.getSummary().getTotalChanges() >= 1);
    }

    @Test
    @DisplayName("Compare Versions: Detects employment promotion and updated responsibilities")
    void testCompareVersions_EmploymentChangesDetected() {
        when(userDocumentRepository.findById(100L)).thenReturn(Optional.of(testDoc));
        when(resumeVersionRepository.findByRootDocumentIdAndVersionNumber(100L, 1)).thenReturn(Optional.of(version1));
        when(resumeVersionRepository.findByRootDocumentIdAndVersionNumber(100L, 2)).thenReturn(Optional.of(version2));

        when(resumeVersionService.getVersionByNumber(any(), eq(100L), eq(1)))
                .thenReturn(ResumeVersionDto.builder().versionNumber(1).build());
        when(resumeVersionService.getVersionByNumber(any(), eq(100L), eq(2)))
                .thenReturn(ResumeVersionDto.builder().versionNumber(2).build());

        when(experienceServiceProvider.getIfAvailable()).thenReturn(experienceService);

        ExtractedExperienceProfileDto exp1 = ExtractedExperienceProfileDto.builder()
                .records(List.of(
                        ExtractedExperienceRecordDto.builder()
                                .recordId("rec-1")
                                .companyName("Acme Corp")
                                .jobTitle("Software Engineer")
                                .rawDateRange("2021 - 2023")
                                .description("Backend API development")
                                .build()
                )).build();

        ExtractedExperienceProfileDto exp2 = ExtractedExperienceProfileDto.builder()
                .records(List.of(
                        ExtractedExperienceRecordDto.builder()
                                .recordId("rec-1")
                                .companyName("Acme Corp")
                                .jobTitle("Senior Software Engineer")
                                .rawDateRange("2021 - Present")
                                .description("Architecting distributed services")
                                .isCurrent(true)
                                .build(),
                        ExtractedExperienceRecordDto.builder()
                                .recordId("rec-2")
                                .companyName("Startup Labs")
                                .jobTitle("Lead Architect")
                                .rawDateRange("2024 - Present")
                                .isCurrent(true)
                                .build()
                )).build();

        when(experienceService.getExperienceForVersion(any(), eq(100L), eq(1))).thenReturn(exp1);
        when(experienceService.getExperienceForVersion(any(), eq(100L), eq(2))).thenReturn(exp2);

        ResumeVersionComparisonResultDto result = comparisonService.compareVersions(testPrincipal, 100L, 1, 2);

        assertNotNull(result);
        List<EmploymentChangeDto> empChanges = result.getEmploymentChanges();
        assertEquals(2, empChanges.size());

        EmploymentChangeDto modified = empChanges.stream()
                .filter(e -> e.getChangeCategory() == ChangeCategory.MODIFIED)
                .findFirst().orElse(null);
        assertNotNull(modified);
        assertEquals("Acme Corp", modified.getCompanyName());
        assertEquals("Software Engineer", modified.getBaselineJobTitle());
        assertEquals("Senior Software Engineer", modified.getComparisonJobTitle());

        EmploymentChangeDto added = empChanges.stream()
                .filter(e -> e.getChangeCategory() == ChangeCategory.ADDED)
                .findFirst().orElse(null);
        assertNotNull(added);
        assertEquals("Startup Labs", added.getCompanyName());
    }

    @Test
    @DisplayName("Compare Versions: Detects identical checksum and reports EXTRACTION_CHANGED if parser variances exist")
    void testCompareVersions_IdenticalChecksum_ReportsExtractionChanged() {
        // v2 has identical checksum and size
        ResumeVersion v2Identical = ResumeVersion.builder()
                .id(3L)
                .candidateId(42L)
                .documentId(102L)
                .rootDocumentId(100L)
                .versionNumber(2)
                .fileName("Alice_Resume_v2.pdf")
                .fileSize(100000L)
                .fileChecksum("checksum_v1") // same as v1
                .processingStatus(ProcessingStatus.PARSED)
                .build();

        when(userDocumentRepository.findById(100L)).thenReturn(Optional.of(testDoc));
        when(resumeVersionRepository.findByRootDocumentIdAndVersionNumber(100L, 1)).thenReturn(Optional.of(version1));
        when(resumeVersionRepository.findByRootDocumentIdAndVersionNumber(100L, 2)).thenReturn(Optional.of(v2Identical));

        when(resumeVersionService.getVersionByNumber(any(), eq(100L), eq(1)))
                .thenReturn(ResumeVersionDto.builder().versionNumber(1).build());
        when(resumeVersionService.getVersionByNumber(any(), eq(100L), eq(2)))
                .thenReturn(ResumeVersionDto.builder().versionNumber(2).build());

        // Skills differ because parser version was upgraded
        when(skillServiceProvider.getIfAvailable()).thenReturn(skillService);
        ResumeSkillCanonicalizationProfileDto skillsV1 = ResumeSkillCanonicalizationProfileDto.builder()
                .canonicalSkills(List.of(
                        CanonicalSkillMatchDto.builder().canonicalSkillId(10L).canonicalName("Java").build()
                )).build();
        ResumeSkillCanonicalizationProfileDto skillsV2 = ResumeSkillCanonicalizationProfileDto.builder()
                .canonicalSkills(List.of(
                        CanonicalSkillMatchDto.builder().canonicalSkillId(10L).canonicalName("Java").build(),
                        CanonicalSkillMatchDto.builder().canonicalSkillId(50L).canonicalName("Hibernate").build()
                )).build();
        when(skillService.getSkillsForVersion(any(), eq(100L), eq(1))).thenReturn(skillsV1);
        when(skillService.getSkillsForVersion(any(), eq(100L), eq(2))).thenReturn(skillsV2);

        ResumeVersionComparisonResultDto result = comparisonService.compareVersions(testPrincipal, 100L, 1, 2);

        assertNotNull(result);
        assertTrue(result.getDiagnosticsComparison().isContentIdentical());

        // The newly detected skill should be categorized as EXTRACTION_CHANGED rather than a true document addition
        SkillChangeDto hibernateSkill = result.getSkillChanges().stream()
                .filter(s -> "Hibernate".equals(s.getSkillName()))
                .findFirst().orElse(null);
        assertNotNull(hibernateSkill);
        assertEquals(ChangeCategory.EXTRACTION_CHANGED, hibernateSkill.getChangeCategory());
        assertTrue(hibernateSkill.getProvenanceNote().contains("without underlying document change"));
    }

    @Test
    @DisplayName("Compare Versions: Detects education and certification changes")
    void testCompareVersions_EducationAndCertificationsChangesDetected() {
        when(userDocumentRepository.findById(100L)).thenReturn(Optional.of(testDoc));
        when(resumeVersionRepository.findByRootDocumentIdAndVersionNumber(100L, 1)).thenReturn(Optional.of(version1));
        when(resumeVersionRepository.findByRootDocumentIdAndVersionNumber(100L, 2)).thenReturn(Optional.of(version2));

        when(resumeVersionService.getVersionByNumber(any(), eq(100L), eq(1)))
                .thenReturn(ResumeVersionDto.builder().versionNumber(1).build());
        when(resumeVersionService.getVersionByNumber(any(), eq(100L), eq(2)))
                .thenReturn(ResumeVersionDto.builder().versionNumber(2).build());

        when(qualificationsServiceProvider.getIfAvailable()).thenReturn(qualificationsService);

        ExtractedQualificationsProfileDto qualV1 = ExtractedQualificationsProfileDto.builder()
                .educationRecords(List.of(
                        ExtractedEducationRecordDto.builder()
                                .institution("National Institute of Technology")
                                .qualification("B.Tech")
                                .fieldOfStudy("Computer Science")
                                .rawDateText("2017 - 2021")
                                .build()
                ))
                .certifications(new ArrayList<>())
                .build();

        ExtractedQualificationsProfileDto qualV2 = ExtractedQualificationsProfileDto.builder()
                .educationRecords(List.of(
                        ExtractedEducationRecordDto.builder()
                                .institution("National Institute of Technology")
                                .qualification("B.Tech")
                                .fieldOfStudy("Computer Science")
                                .rawDateText("2017 - 2021")
                                .grade("8.8 CGPA")
                                .build(),
                        ExtractedEducationRecordDto.builder()
                                .institution("Georgia Tech")
                                .qualification("M.S.")
                                .fieldOfStudy("Computer Science")
                                .rawDateText("2023 - 2025")
                                .build()
                ))
                .certifications(List.of(
                        ExtractedCertificationRecordDto.builder()
                                .name("AWS Certified Solutions Architect")
                                .issuingOrganization("Amazon Web Services")
                                .issueDate("2024")
                                .build()
                ))
                .build();

        when(qualificationsService.getQualificationsForVersion(any(), eq(100L), eq(1))).thenReturn(qualV1);
        when(qualificationsService.getQualificationsForVersion(any(), eq(100L), eq(2))).thenReturn(qualV2);

        ResumeVersionComparisonResultDto result = comparisonService.compareVersions(testPrincipal, 100L, 1, 2);

        assertNotNull(result);
        assertEquals(2, result.getEducationChanges().size());
        assertEquals(1, result.getCertificationChanges().size());

        CertificationChangeDto cert = result.getCertificationChanges().get(0);
        assertEquals(ChangeCategory.ADDED, cert.getChangeCategory());
        assertEquals("AWS Certified Solutions Architect", cert.getName());
    }

    @Test
    @DisplayName("Compare Versions: AccessDeniedException when candidate does not own the resume document")
    void testCompareVersions_UnauthorizedCandidateFails() {
        UserDocument otherUserDoc = UserDocument.builder()
                .id(200L)
                .userId(999L) // Different candidate
                .build();

        when(userDocumentRepository.findById(200L)).thenReturn(Optional.of(otherUserDoc));

        assertThrows(AccessDeniedException.class, () ->
                comparisonService.compareVersions(testPrincipal, 200L, 1, 2));
    }

    @Test
    @DisplayName("Compare Versions: ResourceNotFoundException when non-existent version is requested")
    void testCompareVersions_NonExistentVersionThrows() {
        when(userDocumentRepository.findById(100L)).thenReturn(Optional.of(testDoc));
        when(resumeVersionRepository.findByRootDocumentIdAndVersionNumber(100L, 1)).thenReturn(Optional.of(version1));
        when(resumeVersionRepository.findByRootDocumentIdAndVersionNumber(100L, 99)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                comparisonService.compareVersions(testPrincipal, 100L, 1, 99));
    }

    @Test
    @DisplayName("List Eligible Versions: Returns all versions for authorized candidate")
    void testListEligibleVersions_ReturnsAllVersions() {
        when(userDocumentRepository.findById(100L)).thenReturn(Optional.of(testDoc));
        when(resumeVersionService.listVersionsForResume(testPrincipal, 100L)).thenReturn(List.of(
                ResumeVersionDto.builder().versionNumber(1).build(),
                ResumeVersionDto.builder().versionNumber(2).build()
        ));

        List<ResumeVersionDto> versions = comparisonService.listEligibleVersions(testPrincipal, 100L);
        assertNotNull(versions);
        assertEquals(2, versions.size());
    }
}

