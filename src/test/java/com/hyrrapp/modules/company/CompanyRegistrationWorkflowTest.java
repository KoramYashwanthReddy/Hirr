package com.hyrrapp.modules.company;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.service.CompanyRegistrationWorkflowService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class CompanyRegistrationWorkflowTest {

    @Autowired
    private CompanyRegistrationWorkflowService registrationWorkflowService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private com.hyrrapp.modules.company.repository.VerificationStageRepository stageRepository;

    @Test
    @DisplayName("Should successfully submit registration and create verification case under UNDER_VERIFICATION status")
    public void testSubmitRegistrationCreatesVerificationCase() {
        OwnerAccountRequest ownerReq = OwnerAccountRequest.builder()
                .firstName("TestOwner")
                .lastName("Admin")
                .workEmail("owner@acmetest.com")
                .phone("+1-555-0199")
                .title("VP of Talent")
                .password("StrongPassword123!")
                .confirmPassword("StrongPassword123!")
                .termsAccepted(true)
                .privacyAccepted(true)
                .build();

        CompanyProfileRequest companyReq = CompanyProfileRequest.builder()
                .legalName("Acme Technologies Inc")
                .displayName("Acme")
                .companyType(CompanyType.PRIVATE_COMPANY)
                .industry("Software")
                .website("https://acmetest.com")
                .country("United States")
                .state("California")
                .city("San Francisco")
                .postalCode("94105")
                .registrationNumber("REG-99123")
                .taxId("12-3456789")
                .description("Cloud software solutions")
                .build();

        BusinessProfileRequest businessReq = BusinessProfileRequest.builder()
                .annualHiringVolume("11-50")
                .expectedRecruiters(2)
                .expectedHiringManagers(5)
                .expectedInterviewers(10)
                .primaryHiringRegions(List.of(HiringRegion.NORTH_AMERICA))
                .primaryHiringModel(HiringModel.HYBRID)
                .primaryJobCategories(List.of(JobCategory.TECHNOLOGY))
                .build();

        RegistrationSubmissionRequest submitReq = RegistrationSubmissionRequest.builder()
                .ownerAccount(ownerReq)
                .companyProfile(companyReq)
                .businessProfile(businessReq)
                .confirmedAuthorized(true)
                .build();

        Map<String, Object> response = registrationWorkflowService.submitRegistration(submitReq);

        assertNotNull(response);
        assertNotNull(response.get("token"));
        assertNotNull(response.get("caseNumber"));
        assertTrue(response.get("caseNumber").toString().startsWith("HIRR-VER-"));

        // Verify Owner User
        User user = userRepository.findByEmail("owner@acmetest.com").orElse(null);
        assertNotNull(user);
        assertEquals(Role.COMPANY_OWNER, user.getRole());

        // Verify Company
        Company company = companyRepository.findById((Long) response.get("companyId")).orElse(null);
        assertNotNull(company);
        assertEquals("UNDER_VERIFICATION", company.getStatus());

        // Verify Case & Stages
        CompanyVerificationCase vCase = caseRepository.findById((Long) response.get("caseId")).orElse(null);
        assertNotNull(vCase);
        assertEquals(VerificationCaseStatus.SUBMITTED, vCase.getStatus());

        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());
        assertEquals(6, stages.size());
    }
}
