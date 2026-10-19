package com.hyrrapp.modules.profile;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 02: Canonical Personal Profile, Company Profile, and Membership Data Architecture Tests")
class CanonicalProfileDataArchitectureTest {

    @Test
    @DisplayName("1. User has a single canonical personal profile with authoritative fields")
    void userHasSingleCanonicalPersonalProfile() {
        User user = User.builder()
                .id(101L)
                .email("alex.candidate@example.com")
                .firstName("Alex")
                .lastName("Taylor")
                .role(Role.USER)
                .active(true)
                .build();

        UserProfile personalProfile = UserProfile.builder()
                .id(501L)
                .user(user)
                .firstName("Alex")
                .lastName("Taylor")
                .headline("Staff Cloud Architect | Kubernetes & Distributed Systems")
                .aboutSummary("Dedicated architect with 10+ years scaling cloud platforms.")
                .country("United States")
                .state("California")
                .city("San Francisco")
                .currentStatus(UserStatus.WORKING_PROFESSIONAL)
                .customUrl("alex-taylor-cloud")
                .publicVisibility(true)
                .shareUpdates(false)
                .recruiterSignal(true)
                .build();

        user.setUserProfile(personalProfile);

        assertNotNull(user.getUserProfile());
        assertEquals(user.getId(), user.getUserProfile().getUserId());
        assertEquals("alex-taylor-cloud", user.getUserProfile().getCustomUrl());
        assertEquals("Staff Cloud Architect | Kubernetes & Distributed Systems", user.getUserProfile().getHeadline());
        assertTrue(user.getUserProfile().getPublicVisibility());
        assertFalse(user.getUserProfile().getShareUpdates());
    }

    @Test
    @DisplayName("2. User can belong to multiple companies with distinct company-scoped roles and statuses")
    void userCanBelongToMultipleCompanies() {
        User user = User.builder()
                .id(102L)
                .email("sarah.leader@techcorp.com")
                .firstName("Sarah")
                .lastName("Connor")
                .role(Role.USER) // Global role remains USER
                .build();

        Company alphaCorp = Company.builder()
                .id(201L)
                .name("Alpha Technologies")
                .domain("alphatech.io")
                .tagline("Pioneering Intelligence")
                .build();

        Company betaHoldings = Company.builder()
                .id(202L)
                .name("Beta Holdings")
                .domain("betaholdings.com")
                .tagline("Strategic Growth Capital")
                .build();

        CompanyMember membershipAlpha = CompanyMember.builder()
                .id(1001L)
                .user(user)
                .company(alphaCorp)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .title("Co-Founder & VP Engineering")
                .department("Executive Leadership")
                .location("San Francisco, CA")
                .build();

        CompanyMember membershipBeta = CompanyMember.builder()
                .id(1002L)
                .user(user)
                .company(betaHoldings)
                .role(CompanyRole.HIRING_MANAGER)
                .status(CompanyMemberStatus.ACTIVE)
                .title("Technical Advisor & Hiring Panelist")
                .department("Technical Advisory")
                .location("Remote - US")
                .build();

        List<CompanyMember> memberships = new ArrayList<>();
        memberships.add(membershipAlpha);
        memberships.add(membershipBeta);

        assertEquals(2, memberships.size());
        assertEquals(CompanyRole.COMPANY_OWNER, memberships.get(0).getRole());
        assertEquals(CompanyRole.HIRING_MANAGER, memberships.get(1).getRole());
        assertNotEquals(memberships.get(0).getCompany().getId(), memberships.get(1).getCompany().getId());
    }

    @Test
    @DisplayName("3. Updating work profile in Company A does not overwrite Company B or personal profile")
    void updatingCompanyWorkProfileDoesNotOverwriteOtherCompanyOrPersonalProfile() {
        User user = User.builder()
                .id(103L)
                .email("david.eng@example.com")
                .firstName("David")
                .lastName("Miller")
                .build();

        UserProfile personalProfile = UserProfile.builder()
                .id(503L)
                .user(user)
                .firstName("David")
                .lastName("Miller")
                .headline("Passionate Software Engineer & Open Source Advocate")
                .build();
        user.setUserProfile(personalProfile);

        Company companyA = Company.builder().id(301L).name("Acme Cloud").domain("acme.com").build();
        Company companyB = Company.builder().id(302L).name("DevGlobal").domain("devglobal.io").build();

        CompanyMember memberA = CompanyMember.builder()
                .id(2001L)
                .user(user)
                .company(companyA)
                .role(CompanyRole.RECRUITER)
                .title("Senior Tech Recruiter")
                .department("Talent Acquisition")
                .phone("+1-555-0101")
                .build();

        CompanyMember memberB = CompanyMember.builder()
                .id(2002L)
                .user(user)
                .company(companyB)
                .role(CompanyRole.INTERVIEWER)
                .title("External Engineering Interviewer")
                .department("Contract Assessment")
                .phone("+1-555-0999")
                .build();

        // Mutate Company A work profile
        memberA.setTitle("Head of Global Recruiting");
        memberA.setDepartment("Executive Talent");
        memberA.setPhone("+1-555-9999");

        // Verify Company B work profile was NOT mutated
        assertEquals("External Engineering Interviewer", memberB.getTitle());
        assertEquals("Contract Assessment", memberB.getDepartment());
        assertEquals("+1-555-0999", memberB.getPhone());

        // Verify personal profile headline was NOT mutated
        assertEquals("Passionate Software Engineer & Open Source Advocate", user.getUserProfile().getHeadline());
    }

    @Test
    @DisplayName("4. Canonical organization identity remains distinct from member identity")
    void companyOrganizationIdentityRemainsDistinctFromMemberIdentity() {
        Company enterprise = Company.builder()
                .id(401L)
                .name("Nexus Innovations Inc")
                .legalRegisteredName("Nexus Innovations Global Delaware LLC")
                .domain("nexusinnovations.com")
                .tagline("Empowering Enterprise Transformation")
                .industry("Enterprise Software")
                .companySize("501-1000")
                .logoUrl("https://storage.hyrrapp.com/logos/nexus-brand.png")
                .bannerUrl("https://storage.hyrrapp.com/banners/nexus-cover.png")
                .socialLinkedin("https://linkedin.com/company/nexus-innovations")
                .socialTwitter("https://twitter.com/nexusinnovations")
                .socialInstagram("https://instagram.com/nexusinnovations")
                .socialYoutube("https://youtube.com/@nexusinnovations")
                .build();

        User employee = User.builder()
                .id(104L)
                .email("jane.dev@nexusinnovations.com")
                .firstName("Jane")
                .lastName("Doe")
                .build();

        CompanyMember member = CompanyMember.builder()
                .id(3001L)
                .user(employee)
                .company(enterprise)
                .role(CompanyRole.HIRING_MANAGER)
                .title("Director of Engineering")
                .department("Engineering Operations")
                .build();

        // Brand attributes belong to Company, not to CompanyMember
        assertEquals("Empowering Enterprise Transformation", enterprise.getTagline());
        assertEquals("https://storage.hyrrapp.com/banners/nexus-cover.png", enterprise.getBannerUrl());
        assertEquals("https://instagram.com/nexusinnovations", enterprise.getSocialInstagram());
        assertEquals("https://youtube.com/@nexusinnovations", enterprise.getSocialYoutube());

        // Member has scoped workplace identity
        assertEquals("Director of Engineering", member.getTitle());
        assertEquals("Engineering Operations", member.getDepartment());
        assertNotEquals(enterprise.getName(), member.getTitle());
    }

    @Test
    @DisplayName("5. Global account role is separated from company-scoped membership roles")
    void globalRoleIsDistinctFromCompanyScopedRole() {
        User user = User.builder()
                .id(105L)
                .email("system.user@example.com")
                .role(Role.USER) // Global platform role is USER
                .build();

        Company company = Company.builder().id(501L).name("Apex Labs").domain("apexlabs.com").build();

        CompanyMember ownerMember = CompanyMember.builder()
                .id(4001L)
                .user(user)
                .company(company)
                .role(CompanyRole.COMPANY_OWNER) // Company-scoped role is COMPANY_OWNER
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        // The global role is not escalated to ADMIN or SUPER_ADMIN
        assertEquals(Role.USER, user.getRole());
        assertEquals(CompanyRole.COMPANY_OWNER, ownerMember.getRole());
        assertNotEquals(user.getRole().name(), ownerMember.getRole().name());
    }

    @Test
    @DisplayName("6. Membership lifecycle statuses do not corrupt personal profile")
    void membershipLifecycleStatusDoesNotCorruptPersonalProfile() {
        User user = User.builder()
                .id(106L)
                .email("freelancer@example.com")
                .firstName("Chris")
                .lastName("Pine")
                .active(true)
                .build();

        UserProfile profile = UserProfile.builder()
                .id(506L)
                .user(user)
                .currentStatus(UserStatus.CAREER_SWITCHER)
                .headline("Independent Cloud Consultant")
                .build();
        user.setUserProfile(profile);

        Company oldCompany = Company.builder().id(601L).name("Legacy Corp").domain("legacy.io").build();

        CompanyMember deactivatedMember = CompanyMember.builder()
                .id(5001L)
                .user(user)
                .company(oldCompany)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.REMOVED)
                .removedAt(LocalDateTime.now())
                .build();

        // Account and personal profile remain active and untouched
        assertTrue(user.isActive());
        assertEquals(UserStatus.CAREER_SWITCHER, user.getUserProfile().getCurrentStatus());
        assertEquals("Independent Cloud Consultant", user.getUserProfile().getHeadline());
        assertEquals(CompanyMemberStatus.REMOVED, deactivatedMember.getStatus());
    }

    @Test
    @DisplayName("7. Bidirectional mapping between User and UserProfile maintains referential integrity")
    void bidirectionalMappingMaintainsReferentialIntegrity() {
        User user = User.builder()
                .id(107L)
                .email("integrity.test@example.com")
                .firstName("Morgan")
                .lastName("Freeman")
                .build();

        UserProfile profile = UserProfile.builder()
                .id(507L)
                .user(user)
                .firstName("Morgan")
                .lastName("Freeman")
                .headline("Voice Actor & Creative Director")
                .country("United States")
                .state("California")
                .city("Los Angeles")
                .currentStatus(UserStatus.WORKING_PROFESSIONAL)
                .build();

        user.setUserProfile(profile);

        assertThat(user.getUserProfile()).isNotNull();
        assertThat(user.getUserProfile().getUser()).isEqualTo(user);
        assertThat(user.getUserProfile().getUserId()).isEqualTo(107L);
    }
}
