package com.hyrrapp.modules.recruitment.talentpool;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recruitment.talentpool.dto.*;
import com.hyrrapp.modules.recruitment.talentpool.entity.*;
import com.hyrrapp.modules.recruitment.talentpool.repository.*;
import com.hyrrapp.modules.recruitment.talentpool.service.RecruiterTalentPoolServiceImpl;
import com.hyrrapp.modules.user.entity.ProfileVisibilityMode;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserProfilePrivacy;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecruiterTalentPoolsTest {

    @Mock
    private TalentPoolRepository talentPoolRepository;
    @Mock
    private TalentPoolMemberRepository talentPoolMemberRepository;
    @Mock
    private TalentPoolMemberTagRepository talentPoolMemberTagRepository;
    @Mock
    private RecruiterCandidateNoteRepository recruiterCandidateNoteRepository;
    @Mock
    private SavedCandidateCohortRepository savedCandidateCohortRepository;
    @Mock
    private TalentPoolActivityLogRepository talentPoolActivityLogRepository;

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private UserProfilePrivacyRepository userProfilePrivacyRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private UserSkillRepository userSkillRepository;
    @Mock
    private UserExperienceRepository userExperienceRepository;
    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private FeatureEntitlementMatrixService featureEntitlementMatrixService;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private RecruiterTalentPoolServiceImpl service;

    private User recruiter;
    private User candidateUser;
    private CompanyMember recruiterMembership;
    private Long companyId = 100L;
    private Long otherCompanyId = 200L;

    @BeforeEach
    void setUp() {
        recruiter = User.builder()
                .id(1L)
                .email("recruiter@company.com")
                .name("Alex Recruiter")
                .role(Role.USER)
                .build();

        candidateUser = User.builder()
                .id(2L)
                .email("candidate@example.com")
                .name("Sam Engineer")
                .role(Role.USER)
                .build();

        Company company = Company.builder().id(companyId).name("Acme Corp").build();

        recruiterMembership = CompanyMember.builder()
                .id(10L)
                .company(company)
                .user(recruiter)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
    }

    private void mockRecruiterAuth() {
        when(companyMemberRepository.findByUserIdAndCompanyId(recruiter.getId(), companyId))
                .thenReturn(Optional.of(recruiterMembership));
    }

    @Test
    @DisplayName("Create Pool - Success when authorized recruiter within quota")
    void createPool_Success_WhenAuthorizedRecruiter() {
        mockRecruiterAuth();
        when(talentPoolRepository.countByCompanyIdAndStatus(companyId, TalentPoolStatus.ACTIVE)).thenReturn(1L);
        when(featureEntitlementMatrixService.evaluateAccess(eq(recruiter), eq("TALENT_POOLS"), eq(companyId), isNull(), eq(1L)))
                .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());
        when(talentPoolRepository.findByCompanyIdAndNameIgnoreCaseAndStatus(companyId, "Cloud Architects", TalentPoolStatus.ACTIVE))
                .thenReturn(Optional.empty());

        when(talentPoolRepository.save(any(TalentPool.class))).thenAnswer(invocation -> {
            TalentPool p = invocation.getArgument(0);
            p.setId(50L);
            p.setCreatedAt(LocalDateTime.now());
            p.setUpdatedAt(LocalDateTime.now());
            return p;
        });

        TalentPoolCreateRequest req = TalentPoolCreateRequest.builder()
                .name("Cloud Architects")
                .category("ENGINEERING")
                .description("Top cloud infrastructure talent")
                .sharingScope(TalentPoolSharingScope.TEAM)
                .build();

        TalentPoolResponse res = service.createPool(companyId, req, recruiter);

        assertNotNull(res);
        assertEquals("Cloud Architects", res.getName());
        assertEquals(50L, res.getId());
        assertEquals("ENGINEERING", res.getCategory());
        verify(talentPoolActivityLogRepository, times(1)).save(any(TalentPoolActivityLog.class));
    }

    @Test
    @DisplayName("Create Pool - Throws BadRequestException when quota limit exceeded")
    void createPool_ThrowsException_WhenQuotaExceeded() {
        mockRecruiterAuth();
        when(talentPoolRepository.countByCompanyIdAndStatus(companyId, TalentPoolStatus.ACTIVE)).thenReturn(3L);
        when(featureEntitlementMatrixService.evaluateAccess(eq(recruiter), eq("TALENT_POOLS"), eq(companyId), isNull(), eq(3L)))
                .thenReturn(FeatureAccessEvaluationDto.builder()
                        .overallAllowed(false)
                        .denialReason("Talent pool limit of 3 reached on Free plan. Upgrade to unlock.")
                        .build());

        TalentPoolCreateRequest req = TalentPoolCreateRequest.builder()
                .name("Mobile Leads")
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () -> service.createPool(companyId, req, recruiter));
        assertTrue(ex.getMessage().contains("Talent pool limit"));
        verify(talentPoolRepository, never()).save(any());
    }

    @Test
    @DisplayName("Create Pool - Throws BadRequestException when duplicate active name in company")
    void createPool_ThrowsException_WhenDuplicateActiveNameInCompany() {
        mockRecruiterAuth();
        when(talentPoolRepository.countByCompanyIdAndStatus(companyId, TalentPoolStatus.ACTIVE)).thenReturn(1L);
        when(featureEntitlementMatrixService.evaluateAccess(eq(recruiter), eq("TALENT_POOLS"), eq(companyId), isNull(), eq(1L)))
                .thenReturn(FeatureAccessEvaluationDto.builder().overallAllowed(true).build());
        when(talentPoolRepository.findByCompanyIdAndNameIgnoreCaseAndStatus(companyId, "Existing Pool", TalentPoolStatus.ACTIVE))
                .thenReturn(Optional.of(TalentPool.builder().id(99L).name("Existing Pool").build()));

        TalentPoolCreateRequest req = TalentPoolCreateRequest.builder().name("Existing Pool").build();

        assertThrows(BadRequestException.class, () -> service.createPool(companyId, req, recruiter));
        verify(talentPoolRepository, never()).save(any());
    }

    @Test
    @DisplayName("Get Pools - Enforces tenant isolation")
    void getPools_EnforcesTenantIsolation() {
        mockRecruiterAuth();

        TalentPool p1 = TalentPool.builder()
                .id(1L)
                .companyId(companyId)
                .name("Frontend Devs")
                .sharingScope(TalentPoolSharingScope.TEAM)
                .status(TalentPoolStatus.ACTIVE)
                .createdByUserId(recruiter.getId())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(talentPoolRepository.findByCompanyIdAndStatusOrderByUpdatedAtDesc(companyId, TalentPoolStatus.ACTIVE))
                .thenReturn(List.of(p1));
        when(talentPoolMemberRepository.countByPoolIdAndStatus(1L, MemberStatus.ACTIVE)).thenReturn(5L);
        when(userRepository.findById(recruiter.getId())).thenReturn(Optional.of(recruiter));

        List<TalentPoolResponse> pools = service.getPools(companyId, recruiter);

        assertEquals(1, pools.size());
        assertEquals("Frontend Devs", pools.get(0).getName());
        assertEquals(5L, pools.get(0).getMemberCount());
    }

    @Test
    @DisplayName("Add Member To Pool - Success when candidate is eligible (Open Recruiter Signal)")
    void addMemberToPool_Success_WhenCandidateIsEligible() {
        mockRecruiterAuth();
        Long poolId = 10L;

        TalentPool pool = TalentPool.builder()
                .id(poolId)
                .companyId(companyId)
                .name("Core Backend")
                .status(TalentPoolStatus.ACTIVE)
                .build();

        when(talentPoolRepository.findByIdAndCompanyId(poolId, companyId)).thenReturn(Optional.of(pool));

        // Candidate privacy allows: recruiter signal is true, not private
        when(jobApplicationRepository.existsByUserIdAndCompanyId(candidateUser.getId(), companyId)).thenReturn(false);
        UserProfilePrivacy priv = UserProfilePrivacy.builder()
                .visibilityMode(ProfileVisibilityMode.PUBLIC)
                .recruiterSignal(true)
                .showEmail(false)
                .showPhone(false)
                .showResumes(true)
                .build();
        when(userProfilePrivacyRepository.findByUserId(candidateUser.getId())).thenReturn(Optional.of(priv));
        when(userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(candidateUser.getId()))
                .thenReturn(Optional.of(com.hyrrapp.modules.user.entity.UserDocument.builder()
                        .id(501L).user(candidateUser).storageReference("users/101/private-resume.pdf").build()));

        when(talentPoolMemberRepository.findByPoolIdAndCandidateUserIdAndStatus(poolId, candidateUser.getId(), MemberStatus.ACTIVE))
                .thenReturn(Optional.empty());

        when(talentPoolMemberRepository.save(any(TalentPoolMember.class))).thenAnswer(invocation -> {
            TalentPoolMember m = invocation.getArgument(0);
            m.setId(101L);
            m.setAddedAt(LocalDateTime.now());
            return m;
        });

        when(userRepository.findById(candidateUser.getId())).thenReturn(Optional.of(candidateUser));
        when(talentPoolMemberTagRepository.findByPoolMemberId(101L)).thenReturn(Collections.emptyList());
        when(recruiterCandidateNoteRepository.findByCompanyIdAndCandidateUserIdOrderByCreatedAtDesc(companyId, candidateUser.getId()))
                .thenReturn(Collections.emptyList());

        AddPoolMemberRequest req = AddPoolMemberRequest.builder()
                .candidateUserId(candidateUser.getId())
                .inclusionReason("Great candidate from public search")
                .tags(List.of("java", "distributed-systems"))
                .source(MemberSource.REDISCOVERY)
                .build();

        TalentPoolMemberResponse res = service.addMemberToPool(companyId, poolId, req, recruiter);

        assertNotNull(res);
        assertEquals(candidateUser.getId(), res.getCandidateUserId());
        assertTrue(res.isContactMasked()); // email was restricted
        assertTrue(res.isHasResume());
        assertNull(res.getResumeUrl());
        verify(talentPoolMemberTagRepository, times(2)).save(any(TalentPoolMemberTag.class));
        verify(talentPoolActivityLogRepository, times(1)).save(any(TalentPoolActivityLog.class));
    }

    @Test
    @DisplayName("Add Member To Pool - Throws BadRequestException when candidate privacy is restricted")
    void addMemberToPool_ThrowsException_WhenCandidateRestrictedByPrivacy() {
        mockRecruiterAuth();
        Long poolId = 10L;

        TalentPool pool = TalentPool.builder()
                .id(poolId)
                .companyId(companyId)
                .name("Core Backend")
                .status(TalentPoolStatus.ACTIVE)
                .build();
        when(talentPoolRepository.findByIdAndCompanyId(poolId, companyId)).thenReturn(Optional.of(pool));

        // Candidate privacy: PRIVATE and no prior application to company
        when(jobApplicationRepository.existsByUserIdAndCompanyId(candidateUser.getId(), companyId)).thenReturn(false);
        UserProfilePrivacy priv = UserProfilePrivacy.builder()
                .visibilityMode(ProfileVisibilityMode.PRIVATE)
                .recruiterSignal(false)
                .build();
        when(userProfilePrivacyRepository.findByUserId(candidateUser.getId())).thenReturn(Optional.of(priv));

        AddPoolMemberRequest req = AddPoolMemberRequest.builder()
                .candidateUserId(candidateUser.getId())
                .build();

        assertThrows(BadRequestException.class, () -> service.addMemberToPool(companyId, poolId, req, recruiter));
        verify(talentPoolMemberRepository, never()).save(any());
    }

    @Test
    @DisplayName("Add Member To Pool - Throws BadRequestException when candidate already active member")
    void addMemberToPool_ThrowsException_WhenDuplicateActiveMembership() {
        mockRecruiterAuth();
        Long poolId = 10L;

        TalentPool pool = TalentPool.builder()
                .id(poolId)
                .companyId(companyId)
                .name("Core Backend")
                .status(TalentPoolStatus.ACTIVE)
                .build();
        when(talentPoolRepository.findByIdAndCompanyId(poolId, companyId)).thenReturn(Optional.of(pool));

        when(jobApplicationRepository.existsByUserIdAndCompanyId(candidateUser.getId(), companyId)).thenReturn(true);
        when(userProfilePrivacyRepository.findByUserId(candidateUser.getId())).thenReturn(Optional.empty());

        TalentPoolMember existingMember = TalentPoolMember.builder()
                .id(55L)
                .pool(pool)
                .candidateUserId(candidateUser.getId())
                .status(MemberStatus.ACTIVE)
                .build();
        when(talentPoolMemberRepository.findByPoolIdAndCandidateUserIdAndStatus(poolId, candidateUser.getId(), MemberStatus.ACTIVE))
                .thenReturn(Optional.of(existingMember));

        AddPoolMemberRequest req = AddPoolMemberRequest.builder().candidateUserId(candidateUser.getId()).build();

        assertThrows(BadRequestException.class, () -> service.addMemberToPool(companyId, poolId, req, recruiter));
    }

    @Test
    @DisplayName("Remove Member From Pool - Sets status to REMOVED and audits remover")
    void removeMemberFromPool_Success_SetsRemovedStatusAndAudit() {
        mockRecruiterAuth();
        Long poolId = 10L;

        TalentPool pool = TalentPool.builder().id(poolId).companyId(companyId).build();
        when(talentPoolRepository.findByIdAndCompanyId(poolId, companyId)).thenReturn(Optional.of(pool));

        TalentPoolMember member = TalentPoolMember.builder()
                .id(99L)
                .pool(pool)
                .candidateUserId(candidateUser.getId())
                .companyId(companyId)
                .status(MemberStatus.ACTIVE)
                .build();

        when(talentPoolMemberRepository.findByPoolIdAndCandidateUserIdAndStatus(poolId, candidateUser.getId(), MemberStatus.ACTIVE))
                .thenReturn(Optional.of(member));

        service.removeMemberFromPool(companyId, poolId, candidateUser.getId(), recruiter);

        assertEquals(MemberStatus.REMOVED, member.getStatus());
        assertEquals(recruiter.getId(), member.getRemovedByUserId());
        assertNotNull(member.getRemovedAt());
        verify(talentPoolMemberRepository, times(1)).save(member);
        verify(talentPoolActivityLogRepository, times(1)).save(any(TalentPoolActivityLog.class));
    }

    @Test
    @DisplayName("Add Tag - Normalizes tag name and avoids duplicate")
    void addTagToMember_NormalizesAndAvoidsDuplicates() {
        mockRecruiterAuth();
        Long poolId = 10L;
        Long memberId = 20L;

        TalentPool pool = TalentPool.builder().id(poolId).companyId(companyId).build();
        TalentPoolMember member = TalentPoolMember.builder().id(memberId).pool(pool).candidateUserId(2L).build();

        when(talentPoolMemberRepository.findByIdAndCompanyId(memberId, companyId)).thenReturn(Optional.of(member));
        when(talentPoolMemberTagRepository.findByPoolMemberIdAndTagNameIgnoreCase(memberId, "high-priority"))
                .thenReturn(Optional.empty());

        service.addTagToMember(companyId, poolId, memberId, "  High-Priority  ", recruiter);

        verify(talentPoolMemberTagRepository, times(1)).save(argThat(tag ->
                "high-priority".equals(tag.getTagName()) && tag.getMember().getId().equals(memberId)
        ));
    }

    @Test
    @DisplayName("Recruiter Notes - Enforces PRIVATE vs TEAM visibility")
    void recruiterNotes_EnforcesPrivateVsTeamVisibility() {
        mockRecruiterAuth();

        RecruiterCandidateNote teamNote = RecruiterCandidateNote.builder()
                .id(1L)
                .companyId(companyId)
                .candidateUserId(candidateUser.getId())
                .authorUserId(999L) // other recruiter
                .noteContent("Solid communications")
                .visibility(NoteVisibility.TEAM)
                .createdAt(LocalDateTime.now())
                .build();

        RecruiterCandidateNote privateNote = RecruiterCandidateNote.builder()
                .id(2L)
                .companyId(companyId)
                .candidateUserId(candidateUser.getId())
                .authorUserId(recruiter.getId()) // caller
                .noteContent("Personal compensation notes")
                .visibility(NoteVisibility.PRIVATE)
                .createdAt(LocalDateTime.now())
                .build();

        when(recruiterCandidateNoteRepository.findVisibleNotes(companyId, candidateUser.getId(), recruiter.getId()))
                .thenReturn(List.of(teamNote, privateNote));
        when(userRepository.findById(999L)).thenReturn(Optional.empty());
        when(userRepository.findById(recruiter.getId())).thenReturn(Optional.of(recruiter));

        List<RecruiterCandidateNoteResponse> notes = service.getCandidateNotes(companyId, candidateUser.getId(), recruiter);

        assertEquals(2, notes.size());
        assertFalse(notes.get(0).isCanEdit()); // not authored by caller
        assertTrue(notes.get(1).isCanEdit());  // authored by caller
    }

    @Test
    @DisplayName("Unauthorized User - Non-recruiter throws UnauthorizedException")
    void unauthorizedUser_ThrowsUnauthorizedException() {
        User regularUser = User.builder().id(500L).role(Role.USER).build();
        when(companyMemberRepository.findByUserIdAndCompanyId(regularUser.getId(), companyId))
                .thenReturn(Optional.empty());

        TalentPoolCreateRequest req = TalentPoolCreateRequest.builder().name("Test").build();

        assertThrows(UnauthorizedException.class, () -> service.createPool(companyId, req, regularUser));
    }
}
