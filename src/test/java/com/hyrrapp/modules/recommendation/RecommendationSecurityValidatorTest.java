package com.hyrrapp.modules.recommendation;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Recommendation Engine - Module 04: Security & Exclusion Enforcement Tests")
class RecommendationSecurityValidatorTest {

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    private RecommendationSecurityValidator securityValidator;

    @BeforeEach
    void setUp() {
        securityValidator = new RecommendationSecurityValidator(companyMemberRepository);
    }

    private UserPrincipal createPrincipal(Long id, Role role) {
        return UserPrincipal.builder()
                .id(id)
                .email("user" + id + "@example.com")
                .role(role)
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + role.name())))
                .build();
    }

    @Nested
    @DisplayName("Administrative Exclusion Policy")
    class AdminExclusionTests {

        @Test
        @DisplayName("Should forbid ADMIN from accessing personalized feeds")
        void shouldForbidAdminRole() {
            UserPrincipal admin = createPrincipal(1L, Role.ADMIN);

            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    securityValidator.assertUserNotAdmin(admin));

            assertTrue(ex.getMessage().contains("Administrative accounts"));
            assertFalse(securityValidator.isCategoryPermittedForUser(RecommendationCategory.JOBS, admin));
        }

        @Test
        @DisplayName("Should forbid SUPER_ADMIN from accessing personalized feeds")
        void shouldForbidSuperAdminRole() {
            UserPrincipal superAdmin = createPrincipal(2L, Role.SUPER_ADMIN);

            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    securityValidator.assertUserNotAdmin(superAdmin));

            assertTrue(ex.getMessage().contains("Administrative accounts"));
            assertFalse(securityValidator.isCategoryPermittedForUser(RecommendationCategory.COMPANIES, superAdmin));
        }

        @Test
        @DisplayName("Should allow regular USER and company roles to access non-admin feeds")
        void shouldAllowRegularUser() {
            UserPrincipal user = createPrincipal(3L, Role.USER);
            assertDoesNotThrow(() -> securityValidator.assertUserNotAdmin(user));
            assertTrue(securityValidator.isCategoryPermittedForUser(RecommendationCategory.JOBS, user));
        }
    }

    @Nested
    @DisplayName("Role-Based Category Permissions")
    class CategoryPermissionTests {

        @Test
        @DisplayName("Should allow standard user to access JOBS and SIMILAR_JOBS")
        void shouldAllowUserToAccessJobCategories() {
            UserPrincipal user = createPrincipal(4L, Role.USER);

            assertDoesNotThrow(() -> securityValidator.assertCategoryPermittedForRole(RecommendationCategory.JOBS, user));
            assertDoesNotThrow(() -> securityValidator.assertCategoryPermittedForRole(RecommendationCategory.SIMILAR_JOBS, user));
            assertDoesNotThrow(() -> securityValidator.assertCategoryPermittedForRole(RecommendationCategory.SKILLS, user));
        }

        @Test
        @DisplayName("Should forbid standard USER from accessing CANDIDATES category")
        void shouldForbidUserFromAccessingCandidates() {
            UserPrincipal user = createPrincipal(5L, Role.USER);

            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, user));

            assertTrue(ex.getMessage().contains("restricted to authorized company recruiters"));
            assertFalse(securityValidator.isCategoryPermittedForUser(RecommendationCategory.CANDIDATES, user));
        }

        @Test
        @DisplayName("Should allow RECRUITER and HIRING_MANAGER to access CANDIDATES and HIRING_ACTIONS")
        void shouldAllowRecruiterToAccessCandidates() {
            UserPrincipal recruiter = createPrincipal(6L, Role.RECRUITER);
            UserPrincipal hiringManager = createPrincipal(7L, Role.HIRING_MANAGER);

            assertDoesNotThrow(() -> securityValidator.assertCategoryPermittedForRole(RecommendationCategory.CANDIDATES, recruiter));
            assertDoesNotThrow(() -> securityValidator.assertCategoryPermittedForRole(RecommendationCategory.HIRING_ACTIONS, hiringManager));

            assertTrue(securityValidator.isCategoryPermittedForUser(RecommendationCategory.CANDIDATES, recruiter));
            assertTrue(securityValidator.isCategoryPermittedForUser(RecommendationCategory.HIRING_ACTIONS, hiringManager));
        }
    }

    @Nested
    @DisplayName("Tenant Isolation & Configuration Access")
    class TenantIsolationTests {

        @Test
        @DisplayName("Should allow SUPER_ADMIN platform oversight to tenant settings")
        void shouldAllowSuperAdminTenantAccess() {
            UserPrincipal superAdmin = createPrincipal(8L, Role.SUPER_ADMIN);
            assertDoesNotThrow(() -> securityValidator.assertCompanyTenantAccess(superAdmin, 999L));
        }

        @Test
        @DisplayName("Should allow COMPANY_ADMIN and COMPANY_OWNER who are active members")
        void shouldAllowActiveCompanyAdmin() {
            UserPrincipal owner = createPrincipal(9L, Role.COMPANY_OWNER);
            CompanyMember member = CompanyMember.builder()
                    .company(Company.builder().id(500L).build())
                    .user(User.builder().id(9L).build())
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(500L, 9L)).thenReturn(Optional.of(member));

            assertDoesNotThrow(() -> securityValidator.assertCompanyTenantAccess(owner, 500L));
        }

        @Test
        @DisplayName("Should reject user who is not a member of target company")
        void shouldRejectNonMember() {
            UserPrincipal user = createPrincipal(10L, Role.USER);
            when(companyMemberRepository.findByCompanyIdAndUserId(500L, 10L)).thenReturn(Optional.empty());

            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    securityValidator.assertCompanyTenantAccess(user, 500L));

            assertTrue(ex.getMessage().contains("not have access"));
        }

        @Test
        @DisplayName("Should reject company member with non-administrative role (e.g. INTERVIEWER)")
        void shouldRejectInterviewerFromManagingTenantConfig() {
            UserPrincipal interviewer = createPrincipal(11L, Role.INTERVIEWER);
            CompanyMember member = CompanyMember.builder()
                    .company(Company.builder().id(500L).build())
                    .user(User.builder().id(11L).build())
                    .role(CompanyRole.INTERVIEWER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();

            when(companyMemberRepository.findByCompanyIdAndUserId(500L, 11L)).thenReturn(Optional.of(member));

            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    securityValidator.assertCompanyTenantAccess(interviewer, 500L));

            assertTrue(ex.getMessage().contains("Only Company Owners and Company Admins"));
        }
    }
}
