package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.CompanyAccessPolicyDto;
import com.hyrrapp.modules.company.dto.VerificationArchitectureOverviewDto;
import com.hyrrapp.modules.company.dto.VerificationStageCatalogDto;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.junit.jupiter.api.AfterEach;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class CompanyAccessPolicyServiceTest {

    @Autowired
    private CompanyAccessPolicyService accessPolicyService;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository memberRepository;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private UserRepository userRepository;

    private User ownerUser;
    private User outsiderUser;
    private Company pendingCompany;
    private Company approvedCompany;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @BeforeEach
    public void setup() {
        ownerUser = userRepository.save(User.builder()
                .firstName("Owner")
                .lastName("Test")
                .name("Owner Test")
                .email("owner-" + UUID.randomUUID() + "@corp.com")
                .password("hash")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        outsiderUser = userRepository.save(User.builder()
                .firstName("Outsider")
                .lastName("User")
                .name("Outsider User")
                .email("outsider-" + UUID.randomUUID() + "@other.com")
                .password("hash")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        pendingCompany = companyRepository.save(Company.builder()
                .name("Pending Corp " + UUID.randomUUID().toString().substring(0, 6))
                .legalRegisteredName("Pending Corp Inc.")
                .domain("pendingcorp.com")
                .status("UNDER_VERIFICATION")
                .verification("PENDING")
                .verificationStatus("UNDER_REVIEW")
                .build());

        memberRepository.save(CompanyMember.builder()
                .company(pendingCompany)
                .user(ownerUser)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        approvedCompany = companyRepository.save(Company.builder()
                .name("Approved Corp " + UUID.randomUUID().toString().substring(0, 6))
                .legalRegisteredName("Approved Corp Inc.")
                .domain("approvedcorp.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        memberRepository.save(CompanyMember.builder()
                .company(approvedCompany)
                .user(ownerUser)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
    }

    @Test
    @DisplayName("Pre-Approval Restriction: UNDER_REVIEW company has recruitment features locked")
    public void testEvaluatePolicy_UnderReviewCompany_RestrictsRecruitmentFeatures() {
        CompanyAccessPolicyDto policy = accessPolicyService.evaluateCompanyAccess(pendingCompany.getId(), ownerUser.getEmail());

        assertNotNull(policy);
        assertEquals("UNDER_REVIEW", policy.getVerificationStatus());
        assertFalse(policy.isRecruitmentAccessGranted(), "Recruitment access must be false when company is under review");
        assertTrue(policy.isPortalAccessGranted(), "Verification portal access must be true for owner");
        assertFalse(policy.getFeatures().get("POST_JOBS"), "Posting jobs must be false when under review");
        assertFalse(policy.getFeatures().get("SEND_OFFERS"), "Sending offers must be false when under review");
        assertTrue(policy.getLockedFeatures().size() > 0, "Locked features list must not be empty");
        assertTrue(policy.getRestrictions().size() > 0, "Restrictions list must not be empty");
    }

    @Test
    @DisplayName("Post-Approval Access: APPROVED company has all recruitment features unlocked")
    public void testEvaluatePolicy_ApprovedCompany_UnlocksAllRecruitmentFeatures() {
        CompanyAccessPolicyDto policy = accessPolicyService.evaluateCompanyAccess(approvedCompany.getId(), ownerUser.getEmail());

        assertNotNull(policy);
        assertEquals("APPROVED", policy.getVerificationStatus());
        assertTrue(policy.isRecruitmentAccessGranted(), "Recruitment access must be true for approved company");
        assertTrue(policy.getFeatures().get("POST_JOBS"), "Posting jobs must be unlocked for approved company");
        assertTrue(policy.getFeatures().get("VIEW_APPLICATIONS"), "Viewing applications must be unlocked for approved company");
        assertTrue(policy.getFeatures().get("SCHEDULE_INTERVIEWS"), "Interview scheduling must be unlocked for approved company");
        assertTrue(policy.getFeatures().get("SEND_OFFERS"), "Sending job offers must be unlocked for approved company");
        assertEquals(0, policy.getLockedFeatures().size(), "Approved company must have 0 locked recruitment features");
    }

    @Test
    @DisplayName("Enforce Recruitment Access: Throws BadRequestException for unapproved company")
    public void testEnforceRecruitmentAccess_UnapprovedCompany_ThrowsBadRequestException() {
        BadRequestException ex = assertThrows(BadRequestException.class, () -> {
            accessPolicyService.enforceRecruitmentAccess(pendingCompany.getId());
        });

        assertTrue(ex.getMessage().contains("Recruitment actions restricted"));
        assertTrue(ex.getMessage().contains("UNDER_REVIEW"));
    }

    @Test
    @DisplayName("Enforce Recruitment Access: Succeeds without exception for approved company")
    public void testEnforceRecruitmentAccess_ApprovedCompany_SucceedsWithoutException() {
        assertDoesNotThrow(() -> {
            accessPolicyService.enforceRecruitmentAccess(approvedCompany.getId());
        });
    }

    @Test
    @DisplayName("Suspended company cannot recruit even when its verification is approved")
    public void testEnforceRecruitmentAccess_SuspendedCompany_IsRejected() {
        approvedCompany.setStatus("SUSPENDED");
        companyRepository.save(approvedCompany);

        assertThrows(BadRequestException.class,
                () -> accessPolicyService.enforceRecruitmentAccess(approvedCompany.getId()));
        CompanyAccessPolicyDto policy = accessPolicyService.evaluateCompanyAccess(approvedCompany.getId(), ownerUser.getEmail());
        assertFalse(policy.isRecruitmentAccessGranted());
    }

    @Test
    @DisplayName("Multi-Tenant Isolation: User not authorized for company receives UnauthorizedException")
    public void testEvaluateCompanyAccess_UnauthorizedUser_ThrowsUnauthorizedException() {
        assertThrows(UnauthorizedException.class, () -> {
            accessPolicyService.evaluateCompanyAccess(pendingCompany.getId(), outsiderUser.getEmail());
        });
    }

    @Test
    @DisplayName("Company access rejects a non-active membership")
    public void testEvaluateCompanyAccess_SuspendedMembership_IsRejected() {
        CompanyMember ownerMembership = memberRepository.findByCompanyIdAndUserId(pendingCompany.getId(), ownerUser.getId()).orElseThrow();
        ownerMembership.setStatus(CompanyMemberStatus.SUSPENDED);
        memberRepository.save(ownerMembership);

        assertThrows(UnauthorizedException.class,
                () -> accessPolicyService.evaluateCompanyAccess(pendingCompany.getId(), ownerUser.getEmail()));
    }

    @Test
    @DisplayName("Company-scoped authorization rejects another company's ID")
    public void testCompanyMembershipAuthorization_IsTenantScoped() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(ownerUser.getEmail(), "", List.of()));

        assertDoesNotThrow(() -> accessPolicyService.enforceCompanyMembership(
                pendingCompany.getId(), CompanyRole.COMPANY_OWNER));
        assertThrows(UnauthorizedException.class, () -> accessPolicyService.enforceCompanyMembership(
                pendingCompany.getId() + 9999, CompanyRole.COMPANY_OWNER));
    }

    @Test
    @DisplayName("Missing company ID cannot bypass recruitment eligibility")
    public void testEnforceRecruitmentAccess_MissingCompany_IsRejected() {
        assertThrows(BadRequestException.class, () -> accessPolicyService.enforceRecruitmentAccess(null));
    }

    @Test
    @DisplayName("Verification Stages Catalog: Returns all 6 canonical progressive stages in order")
    public void testStageCatalog_ReturnsSixOrderedProgressiveStages() {
        List<VerificationStageCatalogDto> catalog = accessPolicyService.getStageCatalog();

        assertNotNull(catalog);
        assertEquals(6, catalog.size(), "Catalog must have exactly 6 progressive stages");

        assertEquals(1, catalog.get(0).getSequence());
        assertEquals(VerificationStageType.REGISTRATION, catalog.get(0).getStageType());

        assertEquals(2, catalog.get(1).getSequence());
        assertEquals(VerificationStageType.COMPANY_INFORMATION, catalog.get(1).getStageType());

        assertEquals(3, catalog.get(2).getSequence());
        assertEquals(VerificationStageType.BUSINESS_PROFILE, catalog.get(2).getStageType());

        assertEquals(4, catalog.get(3).getSequence());
        assertEquals(VerificationStageType.DOCUMENT_VERIFICATION, catalog.get(3).getStageType());

        assertEquals(5, catalog.get(4).getSequence());
        assertEquals(VerificationStageType.DOMAIN_VERIFICATION, catalog.get(4).getStageType());

        assertEquals(6, catalog.get(5).getSequence());
        assertEquals(VerificationStageType.FINAL_REVIEW, catalog.get(5).getStageType());
    }

    @Test
    @DisplayName("Architecture Overview: Returns Module 1 foundation and audit deliverables")
    public void testArchitectureOverview_ReturnsCompleteMetricsAndAuditState() {
        VerificationArchitectureOverviewDto overview = accessPolicyService.getArchitectureOverview();

        assertNotNull(overview);
        assertEquals("Module 1", overview.getModuleNumber());
        assertEquals("FOUNDATION_ESTABLISHED", overview.getArchitectureStatus());
        assertNotNull(overview.getDomainAggregates());
        assertTrue(overview.getDomainAggregates().size() >= 8);
        assertNotNull(overview.getSecurityBoundaries());
        assertTrue(overview.getSecurityBoundaries().size() >= 5);
        assertNotNull(overview.getReusedComponents());
        assertTrue(overview.getReusedComponents().size() >= 5);
        assertNotNull(overview.getIdentifiedGaps());
        assertTrue(overview.getSystemMetrics().containsKey("totalCompanies"));
    }

    @Test
    @DisplayName("Simulation / Hypothetical Policy Evaluation across States")
    public void testEvaluatePolicyForStatus_Simulation() {
        CompanyAccessPolicyDto draftPolicy = accessPolicyService.evaluatePolicyForStatus("DRAFT", "COMPANY_OWNER");
        assertFalse(draftPolicy.isRecruitmentAccessGranted());

        CompanyAccessPolicyDto approvedPolicy = accessPolicyService.evaluatePolicyForStatus("APPROVED", "COMPANY_OWNER");
        assertTrue(approvedPolicy.isRecruitmentAccessGranted());

        CompanyAccessPolicyDto rejectedPolicy = accessPolicyService.evaluatePolicyForStatus("REJECTED", "COMPANY_OWNER");
        assertFalse(rejectedPolicy.isRecruitmentAccessGranted());
    }
}
