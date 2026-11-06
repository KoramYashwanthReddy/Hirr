package com.hyrrapp.modules.resumeintelligence.skills.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.taxonomy.entity.SkillAlias;
import com.hyrrapp.modules.jobs.taxonomy.repository.JobCategoryRepository;
import com.hyrrapp.modules.jobs.taxonomy.repository.SkillAliasRepository;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
import com.hyrrapp.modules.resumeintelligence.section.service.ResumeSectionRecognitionService;
import com.hyrrapp.modules.resumeintelligence.skills.dto.SkillReviewResolveRequest;
import com.hyrrapp.modules.resumeintelligence.skills.engine.ResumeSkillCanonicalizationEngine;
import com.hyrrapp.modules.resumeintelligence.skills.entity.SkillReviewItemEntity;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewStatus;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewType;
import com.hyrrapp.modules.resumeintelligence.skills.repository.ResumeSkillCanonicalizationRepository;
import com.hyrrapp.modules.resumeintelligence.skills.repository.SkillReviewItemRepository;
import com.hyrrapp.modules.resumeintelligence.skills.service.impl.ResumeSkillCanonicalizationServiceImpl;
import com.hyrrapp.modules.resumeintelligence.skills.service.impl.TaxonomyAdministrationServiceImpl;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeParsingResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.SkillRepository;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 10: Resume Skill Canonicalization & Taxonomy Security Tests")
class ResumeSkillCanonicalizationSecurityTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserDocumentRepository documentRepository;

    @Mock
    private ResumeVersionRepository versionRepository;

    @Mock
    private ResumeVersionService resumeVersionService;

    @Mock
    private ResumeFormatCompatibilityService layoutService;

    @Mock
    private ResumeSectionRecognitionService sectionRecognitionService;

    @Mock
    private ObjectProvider<ResumeQualificationsExtractionService> qualificationsServiceProvider;

    @Mock
    private ResumeSkillCanonicalizationEngine canonicalizationEngine;

    @Mock
    private ResumeSkillCanonicalizationRepository skillCanonicalizationRepository;

    @Mock
    private ResumeParsingResultRepository parsingResultRepository;

    @Mock
    private SkillReviewItemRepository reviewItemRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private SkillAliasRepository skillAliasRepository;

    @Mock
    private JobCategoryRepository jobCategoryRepository;

    private ResumeSkillCanonicalizationService canonicalizationService;
    private TaxonomyAdministrationService taxonomyAdminService;

    private User candidateUser;
    private User attackerUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal attackerPrincipal;
    private UserDocument testDocument;
    private ResumeVersion testVersion;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();

        canonicalizationService = new ResumeSkillCanonicalizationServiceImpl(
                userRepository,
                documentRepository,
                versionRepository,
                resumeVersionService,
                layoutService,
                sectionRecognitionService,
                qualificationsServiceProvider,
                canonicalizationEngine,
                skillCanonicalizationRepository,
                parsingResultRepository,
                objectMapper
        );

        taxonomyAdminService = new TaxonomyAdministrationServiceImpl(
                skillRepository,
                skillAliasRepository,
                jobCategoryRepository,
                reviewItemRepository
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
                .build();

        testVersion = ResumeVersion.builder()
                .id(10L)
                .documentId(500L)
                .candidate(candidateUser)
                .versionNumber(1)
                .current(true)
                .build();
    }

    @Test
    @DisplayName("1. IDOR Prevention: Candidate cannot access skills of another user's resume")
    void testIdorAccessDenied() {
        when(userRepository.findById(999L)).thenReturn(Optional.of(attackerUser));
        when(documentRepository.findById(500L)).thenReturn(Optional.of(testDocument));

        assertThrows(AccessDeniedException.class, () ->
                canonicalizationService.getSkillsForDocument(attackerPrincipal, 500L)
        );

        assertThrows(AccessDeniedException.class, () ->
                canonicalizationService.canonicalizeSkills(attackerPrincipal, 500L)
        );

        assertThrows(AccessDeniedException.class, () ->
                canonicalizationService.getSkillsForVersion(attackerPrincipal, 500L, 1)
        );
    }

    @Test
    @DisplayName("2. Security Quarantine: Block canonicalization on infected or quarantined documents")
    void testBlockedOnQuarantinedDocument() {
        UserDocument infectedDoc = UserDocument.builder()
                .id(500L)
                .user(candidateUser)
                .originalFilename("resume.pdf")
                .scanStatus("QUARANTINED")
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(documentRepository.findById(500L)).thenReturn(Optional.of(infectedDoc));

        assertThrows(BadRequestException.class, () ->
                canonicalizationService.canonicalizeSkills(candidatePrincipal, 500L)
        );
    }

    @Test
    @DisplayName("3. Resource Not Found: Missing document throws ResourceNotFoundException")
    void testDocumentNotFound() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(documentRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                canonicalizationService.getSkillsForDocument(candidatePrincipal, 404L)
        );
    }

    @Test
    @DisplayName("4. Admin Taxonomy: Deprecating a skill marks it as deprecated and links replacement")
    void testDeprecateSkill() {
        Skill skill = new Skill();
        skill.setId(10L);
        skill.setName("CoffeeScript");
        skill.setIsDeprecated(false);

        Skill replacement = new Skill();
        replacement.setId(20L);
        replacement.setName("TypeScript");

        when(skillRepository.findById(10L)).thenReturn(Optional.of(skill));
        when(skillRepository.findById(20L)).thenReturn(Optional.of(replacement));
        when(skillRepository.save(any(Skill.class))).thenAnswer(inv -> inv.getArgument(0));

        taxonomyAdminService.deprecateSkill(10L, true, 20L, "admin@hyrrapp.com");

        assertTrue(skill.getIsDeprecated());
        assertEquals(20L, skill.getParentSkillId());
        verify(skillRepository).save(argThat(s -> s.getIsDeprecated() && s.getParentSkillId().equals(20L)));
    }

    @Test
    @DisplayName("5. Admin Taxonomy: Adding an alias checks for duplicate conflict")
    void testAddAliasConflictDetection() {
        Skill skill = new Skill();
        skill.setId(10L);
        skill.setName("PostgreSQL");

        SkillAlias existingAlias = SkillAlias.builder()
                .id(99L)
                .skillId(20L) // belongs to another skill
                .alias("postgres")
                .normalizedAlias("postgres")
                .build();

        when(skillRepository.findById(10L)).thenReturn(Optional.of(skill));
        when(skillAliasRepository.findByNormalizedAlias("postgres")).thenReturn(Optional.of(existingAlias));

        assertThrows(BadRequestException.class, () ->
                taxonomyAdminService.addAlias(10L, "postgres", "admin@hyrrapp.com")
        );
    }

    @Test
    @DisplayName("6. Admin Taxonomy: Resolving review item maps as alias")
    void testResolveReviewItemAsAlias() {
        SkillReviewItemEntity item = new SkillReviewItemEntity();
        item.setId(55L);
        item.setTerm("k8s");
        item.setNormalizedTerm("k8s");
        item.setReviewType(SkillReviewType.AMBIGUOUS);
        item.setStatus(SkillReviewStatus.PENDING);

        Skill target = new Skill();
        target.setId(1L);
        target.setName("Kubernetes");

        when(reviewItemRepository.findById(55L)).thenReturn(Optional.of(item));
        when(skillRepository.findById(1L)).thenReturn(Optional.of(target));
        when(skillAliasRepository.findByNormalizedAlias("k8s")).thenReturn(Optional.empty());
        when(skillAliasRepository.save(any(SkillAlias.class))).thenAnswer(inv -> inv.getArgument(0));
        when(reviewItemRepository.save(any(SkillReviewItemEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SkillReviewResolveRequest request = SkillReviewResolveRequest.builder()
                .resolutionMode("MAP_ALIAS")
                .targetSkillId(1L)
                .build();

        var result = taxonomyAdminService.resolveReviewItem(55L, request, "admin@hyrrapp.com");

        assertEquals(SkillReviewStatus.MAPPED_AS_ALIAS, result.getStatus());
        assertEquals(1L, result.getResolvedSkillId());
        assertEquals("Kubernetes", result.getResolvedSkillName());
        verify(skillAliasRepository).save(any(SkillAlias.class));
    }
}
