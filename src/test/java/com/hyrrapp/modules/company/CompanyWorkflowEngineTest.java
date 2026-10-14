package com.hyrrapp.modules.company;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.service.CompanyWorkflowEngineService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class CompanyWorkflowEngineTest {

    @Autowired
    private CompanyWorkflowEngineService workflowEngine;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    private User admin;
    private User owner;
    private Company company;
    private CompanyVerificationCase vCase;

    @BeforeEach
    public void setup() {
        admin = User.builder()
                .firstName("Super")
                .lastName("Admin")
                .name("Super Admin")
                .email("admin-" + UUID.randomUUID() + "@hyrrapp.com")
                .password("hash")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build();
        admin = userRepository.save(admin);

        owner = User.builder()
                .firstName("Owner")
                .lastName("User")
                .name("Owner User")
                .email("owner-" + UUID.randomUUID() + "@test.com")
                .password("hash")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build();
        owner = userRepository.save(owner);

        company = Company.builder()
                .name("Workflow Test Corp")
                .legalRegisteredName("Workflow Test Corp")
                .domain("workflowtest.com")
                .status("UNDER_VERIFICATION")
                .verificationStatus("SUBMITTED")
                .build();
        company = companyRepository.save(company);

        vCase = CompanyVerificationCase.builder()
                .caseNumber("HIRR-VER-TEST-" + UUID.randomUUID().toString().substring(0, 8))
                .company(company)
                .ownerUser(owner)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.COMPANY_IDENTITY)
                .build();
        vCase = caseRepository.save(vCase);
        workflowEngine.initializeDefaultStages(vCase);
    }

    @Test
    @DisplayName("Should approve stages and transition Company status to ACTIVE upon final approval")
    public void testFullStageApprovalToCompanyActivation() {
        // Approve stages sequentially
        workflowEngine.approveStage(vCase.getId(), VerificationStageType.COMPANY_IDENTITY, admin, "Valid info");
        workflowEngine.approveStage(vCase.getId(), VerificationStageType.BUSINESS_REGISTRATION, admin, "Registration verified");
        workflowEngine.approveStage(vCase.getId(), VerificationStageType.AUTHORIZED_REPRESENTATIVE, admin, "Representative verified");
        workflowEngine.approveStage(vCase.getId(), VerificationStageType.BUSINESS_ADDRESS, admin, "Address verified");
        workflowEngine.approveStage(vCase.getId(), VerificationStageType.FINAL_REVIEW, admin, "Final review approved");
        workflowEngine.approveStage(vCase.getId(), VerificationStageType.DECISION_ACTIVATION, admin, "Decision approved");

        Company updatedCompany = companyRepository.findById(company.getId()).orElse(null);
        assertNotNull(updatedCompany);
        assertEquals("ACTIVE", updatedCompany.getStatus());
        assertEquals("VERIFIED", updatedCompany.getVerification());

        CompanyVerificationCase updatedCase = caseRepository.findById(vCase.getId()).orElse(null);
        assertNotNull(updatedCase);
        assertEquals(VerificationCaseStatus.APPROVED, updatedCase.getStatus());
    }

    @Test
    @DisplayName("Should transition case to CHANGES_REQUESTED when reviewer requests changes")
    public void testRequestChanges() {
        CompanyVerificationCase updatedCase = workflowEngine.requestChanges(vCase.getId(), VerificationStageType.COMPANY_IDENTITY, admin, "Legal name mismatch", "Please fix legal name");

        assertEquals(VerificationCaseStatus.CHANGES_REQUESTED, updatedCase.getStatus());
        assertEquals(VerificationStageType.COMPANY_IDENTITY, updatedCase.getCurrentStage());

        Company updatedCompany = companyRepository.findById(company.getId()).orElse(null);
        assertNotNull(updatedCompany);
        assertEquals("CHANGES_REQUESTED", updatedCompany.getStatus());
    }
}
