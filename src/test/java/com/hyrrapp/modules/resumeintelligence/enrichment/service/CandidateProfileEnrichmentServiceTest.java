package com.hyrrapp.modules.resumeintelligence.enrichment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateProfileDto;
import com.hyrrapp.modules.candidate.dto.CandidateSkillDto;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.resumeintelligence.enrichment.dto.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.engine.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.entity.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.repository.*;
import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import com.hyrrapp.modules.resumeintelligence.review.repository.ResumeExtractionStagingRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.user.entity.UserDocument;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CandidateProfileEnrichmentServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResumeExtractionStagingRepository stagingRepository;

    @Mock
    private CandidateProfileService candidateProfileService;

    @Mock
    private ProfileEnrichmentPolicyEngine policyEngine;

    @Mock
    private ProfileEnrichmentOperationRepository operationRepository;

    @Mock
    private ProfileEnrichmentFieldChangeRepository fieldChangeRepository;

    @Mock
    private ProfileEnrichmentConflictRepository conflictRepository;

    @Mock
    private ProfileEnrichmentAuditEventRepository auditEventRepository;

    private ObjectMapper objectMapper;
    private CandidateProfileEnrichmentServiceImpl enrichmentService;

    private User candidateUser;
    private UserPrincipal candidatePrincipal;
    private ResumeExtractionStagingEntity approvedStaging;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        enrichmentService = new CandidateProfileEnrichmentServiceImpl(
                userRepository,
                stagingRepository,
                candidateProfileService,
                policyEngine,
                operationRepository,
                fieldChangeRepository,
                conflictRepository,
                auditEventRepository,
                objectMapper
        );

        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();

        candidatePrincipal = UserPrincipal.create(candidateUser);

        UserDocument doc = UserDocument.builder().id(201L).build();
        ResumeVersion version = ResumeVersion.builder().id(301L).build();

        approvedStaging = ResumeExtractionStagingEntity.builder()
                .id(501L)
                .stagingKey("stg-approved-001")
                .candidate(candidateUser)
                .document(doc)
                .resumeVersion(version)
                .status(ReviewWorkflowStatus.APPROVED)
                .revisionNumber(2)
                .approvedDataJson("{\"personalInfo\":{\"headline\":\"Senior Cloud Architect\"}}")
                .build();

        when(userRepository.findById(101L)).thenReturn(Optional.of(candidateUser));
        when(stagingRepository.findById(501L)).thenReturn(Optional.of(approvedStaging));
    }

    @Test
    @DisplayName("Trigger Enrichment: Successfully creates operation and applies approved changes")
    void testTriggerEnrichmentSuccess() {
        when(operationRepository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(operationRepository.save(any(ProfileEnrichmentOperationEntity.class))).thenAnswer(inv -> {
            ProfileEnrichmentOperationEntity e = inv.getArgument(0);
            if (e.getId() == null) e.setId(999L);
            return e;
        });

        CandidateProfileDto existingProfile = CandidateProfileDto.builder()
                .headline(null)
                .build();
        when(candidateProfileService.getMyProfile(candidatePrincipal)).thenReturn(existingProfile);

        EnrichmentEvaluationResult eval = EnrichmentEvaluationResult.builder()
                .fieldsExaminedCount(1)
                .fieldsAddedCount(1)
                .conflictsCount(0)
                .fieldChanges(List.of(
                        ProposedFieldChange.builder()
                                .sectionName("Personal Info")
                                .fieldIdentifier("headline")
                                .previousValue(null)
                                .proposedValue("Senior Cloud Architect")
                                .appliedValue("Senior Cloud Architect")
                                .changeType(EnrichmentChangeType.FIELD_ADDED)
                                .resolutionMethod(EnrichmentResolutionMethod.AUTOMATIC_POLICY)
                                .shouldApply(true)
                                .build()
                ))
                .conflicts(Collections.emptyList())
                .build();

        when(policyEngine.evaluate(any(), any())).thenReturn(eval);

        TriggerEnrichmentRequest request = TriggerEnrichmentRequest.builder()
                .stagingId(501L)
                .build();

        ProfileEnrichmentOperationDto result = enrichmentService.triggerEnrichment(candidatePrincipal, request);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(EnrichmentOperationStatus.COMPLETED);
        assertThat(result.getFieldsAddedCount()).isEqualTo(1);
        verify(candidateProfileService).updateMyProfile(eq(candidatePrincipal), any());
        verify(fieldChangeRepository).save(any());
        verify(operationRepository, atLeastOnce()).save(any());
    }

    @Test
    @DisplayName("Trigger Enrichment: Throws exception when staging is NOT approved")
    void testTriggerEnrichmentNotApprovedThrows() {
        approvedStaging.setStatus(ReviewWorkflowStatus.PENDING_REVIEW);

        TriggerEnrichmentRequest request = TriggerEnrichmentRequest.builder()
                .stagingId(501L)
                .build();

        assertThatThrownBy(() -> enrichmentService.triggerEnrichment(candidatePrincipal, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("must be APPROVED");
    }

    @Test
    @DisplayName("Trigger Enrichment: Throws exception when user does not own staging")
    void testTriggerEnrichmentUnauthorizedThrows() {
        User otherUser = User.builder().id(999L).build();
        approvedStaging.setCandidate(otherUser);

        TriggerEnrichmentRequest request = TriggerEnrichmentRequest.builder()
                .stagingId(501L)
                .build();

        assertThatThrownBy(() -> enrichmentService.triggerEnrichment(candidatePrincipal, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Access denied");
    }

    @Test
    @DisplayName("Trigger Enrichment: Idempotent call returns existing completed operation")
    void testTriggerEnrichmentIdempotent() {
        ProfileEnrichmentOperationEntity existingOp = ProfileEnrichmentOperationEntity.builder()
                .id(777L)
                .enrichmentKey("ENR-EXISTING")
                .idempotencyKey("enr_stg_501_rev_2")
                .candidate(candidateUser)
                .status(EnrichmentOperationStatus.COMPLETED)
                .fieldsAddedCount(3)
                .build();

        when(operationRepository.findByIdempotencyKey("enr_stg_501_rev_2")).thenReturn(Optional.of(existingOp));

        TriggerEnrichmentRequest request = TriggerEnrichmentRequest.builder()
                .stagingId(501L)
                .build();

        ProfileEnrichmentOperationDto result = enrichmentService.triggerEnrichment(candidatePrincipal, request);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(777L);
        assertThat(result.getEnrichmentKey()).isEqualTo("ENR-EXISTING");
        verify(policyEngine, never()).evaluate(any(), any());
    }

    @Test
    @DisplayName("Conflict Resolution: KEEP_EXISTING marks conflict as resolved without profile update")
    void testResolveConflictKeepExisting() {
        ProfileEnrichmentOperationEntity op = ProfileEnrichmentOperationEntity.builder().id(888L).status(EnrichmentOperationStatus.COMPLETED_WITH_CONFLICTS).build();
        ProfileEnrichmentConflictEntity conflict = ProfileEnrichmentConflictEntity.builder()
                .id(401L)
                .enrichment(op)
                .candidate(candidateUser)
                .sectionName("Personal Info")
                .fieldIdentifier("headline")
                .existingValue("Software Engineer")
                .proposedValue("Senior Principal")
                .status(EnrichmentConflictStatus.UNRESOLVED)
                .build();

        when(conflictRepository.findById(401L)).thenReturn(Optional.of(conflict));
        when(conflictRepository.save(any(ProfileEnrichmentConflictEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ResolveConflictRequest request = ResolveConflictRequest.builder()
                .action(ConflictResolutionAction.KEEP_EXISTING)
                .notes("Prefer current profile title")
                .build();

        ProfileEnrichmentConflictDto resolved = enrichmentService.resolveConflict(candidatePrincipal, 401L, request);

        assertThat(resolved.getStatus()).isEqualTo(EnrichmentConflictStatus.RESOLVED_KEEP_EXISTING);
        assertThat(resolved.getResolutionStrategy()).isEqualTo("KEEP_EXISTING");
        verify(candidateProfileService, never()).updateMyProfile(any(), any());
    }

    @Test
    @DisplayName("Conflict Resolution: ACCEPT_PROPOSED updates candidate profile")
    void testResolveConflictAcceptProposed() {
        ProfileEnrichmentOperationEntity op = ProfileEnrichmentOperationEntity.builder().id(888L).status(EnrichmentOperationStatus.COMPLETED_WITH_CONFLICTS).build();
        ProfileEnrichmentConflictEntity conflict = ProfileEnrichmentConflictEntity.builder()
                .id(402L)
                .enrichment(op)
                .candidate(candidateUser)
                .sectionName("Personal Info")
                .fieldIdentifier("headline")
                .existingValue("Software Engineer")
                .proposedValue("Senior Principal")
                .status(EnrichmentConflictStatus.UNRESOLVED)
                .build();

        when(conflictRepository.findById(402L)).thenReturn(Optional.of(conflict));
        when(conflictRepository.save(any(ProfileEnrichmentConflictEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ResolveConflictRequest request = ResolveConflictRequest.builder()
                .action(ConflictResolutionAction.ACCEPT_PROPOSED)
                .notes("Accept newer resume headline")
                .build();

        ProfileEnrichmentConflictDto resolved = enrichmentService.resolveConflict(candidatePrincipal, 402L, request);

        assertThat(resolved.getStatus()).isEqualTo(EnrichmentConflictStatus.RESOLVED_ACCEPT_PROPOSED);
        verify(candidateProfileService).updateMyProfile(eq(candidatePrincipal), any());
    }

    @Test
    @DisplayName("Summary: Aggregates metrics accurately")
    void testGetSummary() {
        ProfileEnrichmentOperationEntity op1 = ProfileEnrichmentOperationEntity.builder()
                .id(1L)
                .fieldsExaminedCount(10)
                .fieldsAddedCount(5)
                .fieldsUpdatedCount(1)
                .duplicatesSkippedCount(4)
                .status(EnrichmentOperationStatus.COMPLETED)
                .createdAt(LocalDateTime.now())
                .build();

        when(operationRepository.findByCandidateIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(op1));
        when(conflictRepository.countByCandidateIdAndStatus(101L, EnrichmentConflictStatus.UNRESOLVED)).thenReturn(2L);
        when(conflictRepository.countByCandidateIdAndStatus(101L, EnrichmentConflictStatus.RESOLVED_KEEP_EXISTING)).thenReturn(1L);
        when(conflictRepository.countByCandidateIdAndStatus(101L, EnrichmentConflictStatus.RESOLVED_ACCEPT_PROPOSED)).thenReturn(1L);

        ProfileEnrichmentSummaryDto summary = enrichmentService.getEnrichmentSummary(candidatePrincipal);

        assertThat(summary.getTotalEnrichmentsCount()).isEqualTo(1);
        assertThat(summary.getTotalFieldsExamined()).isEqualTo(10);
        assertThat(summary.getTotalFieldsAdded()).isEqualTo(5);
        assertThat(summary.getTotalDuplicatesSkipped()).isEqualTo(4);
        assertThat(summary.getUnresolvedConflictsCount()).isEqualTo(2);
        assertThat(summary.getResolvedConflictsCount()).isEqualTo(2);
    }
}

