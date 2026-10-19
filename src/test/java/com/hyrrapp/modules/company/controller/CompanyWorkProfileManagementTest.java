package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.UpdateMemberWorkProfileAdminRequest;
import com.hyrrapp.modules.company.dto.UpdateMyCompanyWorkProfileRequest;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.Department;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.DepartmentRepository;
import com.hyrrapp.modules.company.service.CompanyActivityLogService;
import com.hyrrapp.modules.company.service.impl.CompanyWorkProfileServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CompanyWorkProfileManagementTest {

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private CompanyActivityLogService activityLogService;

    @Mock
    private UserRepository userRepository;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private User currentUser;
    private UserPrincipal currentPrincipal;
    private User otherUser;
    private Company companyA;
    private Company companyB;
    private CompanyMember memberA;
    private CompanyMember memberB;
    private Department engineeringDept;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        CompanyWorkProfileServiceImpl service = new CompanyWorkProfileServiceImpl(
                companyMemberRepository,
                departmentRepository,
                userProfileRepository,
                activityLogService
        );

        CompanyWorkProfileController controller = new CompanyWorkProfileController(service, userRepository);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.hasParameterAnnotation(AuthenticationPrincipal.class)
                                && UserPrincipal.class.isAssignableFrom(parameter.getParameterType());
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter,
                                                  ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest,
                                                  WebDataBinderFactory binderFactory) {
                        return currentPrincipal;
                    }
                })
                .build();

        currentUser = User.builder()
                .id(1L)
                .name("Koram Yashwanth Reddy")
                .email("yashwanth@hirrapp.com")
                .role(Role.USER)
                .build();

        currentPrincipal = UserPrincipal.create(currentUser);

        otherUser = User.builder()
                .id(2L)
                .name("Alex Johnson")
                .email("alex@external.com")
                .role(Role.USER)
                .build();

        companyA = Company.builder()
                .id(10L)
                .name("Acme Corp")
                .build();

        companyB = Company.builder()
                .id(20L)
                .name("Beta Systems")
                .build();

        engineeringDept = Department.builder()
                .id(100L)
                .company(companyA)
                .name("Engineering")
                .code("ENG")
                .build();

        memberA = CompanyMember.builder()
                .id(101L)
                .user(currentUser)
                .company(companyA)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .title("Senior Recruiter")
                .department("Talent Acquisition")
                .workEmail("yashwanth.work@acme.com")
                .phone("+91 99999 88888")
                .location("Bangalore, India")
                .timeZone("Asia/Kolkata")
                .about("Internal TA specialist")
                .emergencyContactName("Sunil Reddy")
                .emergencyContactPhone("+91 91111 22222")
                .emergencyContactRelation("Brother")
                .joinedAt(LocalDateTime.now().minusMonths(6))
                .build();

        memberB = CompanyMember.builder()
                .id(201L)
                .user(otherUser)
                .company(companyA)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .title("VP of Engineering")
                .department("Engineering")
                .workEmail("alex@acme.com")
                .emergencyContactName("Private Contact")
                .emergencyContactPhone("+91 94444 55555")
                .build();

        lenient().when(userRepository.findById(1L)).thenReturn(Optional.of(currentUser));
        lenient().when(userProfileRepository.findByUserId(1L)).thenReturn(Optional.of(
                UserProfile.builder()
                        .user(currentUser)
                        .firstName("Koram Yashwanth")
                        .lastName("Reddy")
                        .phone("+91 12345 67890")
                        .profilePhotoUrl("https://hirrapp.com/photos/yashwanth.png")
                        .build()
        ));
    }

    @Test
    @DisplayName("GET /api/company/{companyId}/work-profile/me - Success")
    void testGetMyWorkProfile_Success() throws Exception {
        when(companyMemberRepository.findByUserIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(memberA));

        mockMvc.perform(get("/api/company/10/work-profile/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(10))
                .andExpect(jsonPath("$.data.title").value("Senior Recruiter"))
                .andExpect(jsonPath("$.data.workEmail").value("yashwanth.work@acme.com"))
                .andExpect(jsonPath("$.data.personalEmail").value("yashwanth@hirrapp.com"))
                .andExpect(jsonPath("$.data.emergencyContactName").value("Sunil Reddy"));
    }

    @Test
    @DisplayName("GET /api/company/{companyId}/work-profile/me - Inactive membership throws AccessDenied")
    void testGetMyWorkProfile_InactiveMembership_ThrowsAccessDenied() throws Exception {
        memberA.setStatus(CompanyMemberStatus.INACTIVE);
        when(companyMemberRepository.findByUserIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(memberA));

        mockMvc.perform(get("/api/company/10/work-profile/me"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/company/{companyId}/work-profile/me - Nonexistent membership throws 404")
    void testGetMyWorkProfile_NotFound_Throws404() throws Exception {
        when(companyMemberRepository.findByUserIdAndCompanyId(1L, 999L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/company/999/work-profile/me"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT /api/company/{companyId}/work-profile/me - Permitted fields update without mutating user auth email")
    void testUpdateMyWorkProfile_Success() throws Exception {
        when(companyMemberRepository.findByUserIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(memberA));
        when(companyMemberRepository.save(any(CompanyMember.class))).thenAnswer(i -> i.getArgument(0));

        UpdateMyCompanyWorkProfileRequest request = UpdateMyCompanyWorkProfileRequest.builder()
                .title("Lead Talent Partner")
                .workEmail("yashwanth.lead@acme.com")
                .workPhone("+91 88888 77777")
                .location("Hyderabad, India")
                .timeZone("Asia/Kolkata")
                .about("Scaling engineering teams across APAC")
                .skills(List.of("Tech Recruiting", "Executive Search", "Campus Hiring"))
                .build();

        mockMvc.perform(put("/api/company/10/work-profile/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Lead Talent Partner"))
                .andExpect(jsonPath("$.data.workEmail").value("yashwanth.lead@acme.com"))
                .andExpect(jsonPath("$.data.workPhone").value("+91 88888 77777"))
                .andExpect(jsonPath("$.data.location").value("Hyderabad, India"));

        // User authentication email must remain pristine
        org.junit.jupiter.api.Assertions.assertEquals("yashwanth@hirrapp.com", currentUser.getEmail());
    }

    @Test
    @DisplayName("PUT /api/company/{companyId}/work-profile/me - Department sync via departmentId")
    void testUpdateMyWorkProfile_DepartmentSync() throws Exception {
        when(companyMemberRepository.findByUserIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(memberA));
        when(departmentRepository.findByIdAndCompanyId(100L, 10L)).thenReturn(Optional.of(engineeringDept));
        when(companyMemberRepository.save(any(CompanyMember.class))).thenAnswer(i -> i.getArgument(0));

        UpdateMyCompanyWorkProfileRequest request = UpdateMyCompanyWorkProfileRequest.builder()
                .departmentId(100L)
                .title("Technical Recruiter")
                .build();

        mockMvc.perform(put("/api/company/10/work-profile/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.departmentId").value(100))
                .andExpect(jsonPath("$.data.department").value("Engineering"));
    }

    @Test
    @DisplayName("PUT /api/company/{companyId}/work-profile/me - Invalid department throws BadRequest")
    void testUpdateMyWorkProfile_InvalidDepartment() throws Exception {
        when(companyMemberRepository.findByUserIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(memberA));
        when(departmentRepository.findByIdAndCompanyId(999L, 10L)).thenReturn(Optional.empty());

        UpdateMyCompanyWorkProfileRequest request = UpdateMyCompanyWorkProfileRequest.builder()
                .departmentId(999L)
                .build();

        mockMvc.perform(put("/api/company/10/work-profile/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/company/{companyId}/members/{memberId}/work-profile - Colleague cannot view emergency contacts")
    void testGetMemberWorkProfile_ColleagueHidesEmergencyContacts() throws Exception {
        // Current user is RECRUITER in Company A
        when(companyMemberRepository.findByUserIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(memberA));
        // Viewing Alex Johnson (member 201)
        when(companyMemberRepository.findById(201L)).thenReturn(Optional.of(memberB));

        mockMvc.perform(get("/api/company/10/members/201/work-profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("VP of Engineering"))
                .andExpect(jsonPath("$.data.emergencyContactName").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/company/{companyId}/members/{memberId}/work-profile - Admin/Owner CAN view emergency contacts")
    void testGetMemberWorkProfile_AdminCanViewEmergencyContacts() throws Exception {
        // Change currentUser role in company to COMPANY_ADMIN
        memberA.setRole(CompanyRole.COMPANY_ADMIN);
        when(companyMemberRepository.findByUserIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(memberA));
        when(companyMemberRepository.findById(201L)).thenReturn(Optional.of(memberB));

        mockMvc.perform(get("/api/company/10/members/201/work-profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emergencyContactName").value("Private Contact"));
    }

    @Test
    @DisplayName("PUT /api/company/{companyId}/members/{memberId}/work-profile - Admin can update member work profile")
    void testUpdateMemberWorkProfileByAdmin_Success() throws Exception {
        memberA.setRole(CompanyRole.COMPANY_OWNER);
        when(companyMemberRepository.findByUserIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(memberA));
        when(companyMemberRepository.findById(201L)).thenReturn(Optional.of(memberB));
        when(companyMemberRepository.save(any(CompanyMember.class))).thenAnswer(i -> i.getArgument(0));

        UpdateMemberWorkProfileAdminRequest adminRequest = UpdateMemberWorkProfileAdminRequest.builder()
                .title("Chief Technology Officer")
                .employmentType("FULL_TIME")
                .role(CompanyRole.COMPANY_ADMIN)
                .build();

        mockMvc.perform(put("/api/company/10/members/201/work-profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Chief Technology Officer"))
                .andExpect(jsonPath("$.data.employmentType").value("FULL_TIME"));
    }

    @Test
    @DisplayName("PUT /api/company/{companyId}/members/{memberId}/work-profile - Non-admin throws AccessDenied")
    void testUpdateMemberWorkProfileByAdmin_NonAdmin_ThrowsAccessDenied() throws Exception {
        // Member A is just RECRUITER
        when(companyMemberRepository.findByUserIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(memberA));

        UpdateMemberWorkProfileAdminRequest adminRequest = UpdateMemberWorkProfileAdminRequest.builder()
                .title("Hacked Title")
                .build();

        mockMvc.perform(put("/api/company/10/members/201/work-profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminRequest)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("PUT /api/company/{companyId}/members/{memberId}/work-profile - Self-reporting rejected")
    void testUpdateMemberWorkProfileByAdmin_SelfReporting_ThrowsBadRequest() throws Exception {
        memberA.setRole(CompanyRole.COMPANY_ADMIN);
        when(companyMemberRepository.findByUserIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(memberA));
        when(companyMemberRepository.findById(201L)).thenReturn(Optional.of(memberB));

        UpdateMemberWorkProfileAdminRequest adminRequest = UpdateMemberWorkProfileAdminRequest.builder()
                .reportsToMemberId(201L) // reports to self
                .build();

        mockMvc.perform(put("/api/company/10/members/201/work-profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PUT /api/company/{companyId}/members/{memberId}/work-profile - Cross-company reporting rejected")
    void testUpdateMemberWorkProfileByAdmin_CrossCompanyReporting_ThrowsBadRequest() throws Exception {
        memberA.setRole(CompanyRole.COMPANY_ADMIN);
        when(companyMemberRepository.findByUserIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(memberA));
        when(companyMemberRepository.findById(201L)).thenReturn(Optional.of(memberB));

        CompanyMember companyBMember = CompanyMember.builder()
                .id(301L)
                .company(companyB) // Different company
                .user(otherUser)
                .build();

        when(companyMemberRepository.findById(301L)).thenReturn(Optional.of(companyBMember));

        UpdateMemberWorkProfileAdminRequest adminRequest = UpdateMemberWorkProfileAdminRequest.builder()
                .reportsToMemberId(301L)
                .build();

        mockMvc.perform(put("/api/company/10/members/201/work-profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminRequest)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/company/work-profiles/me - Multi-company memberships work profiles returned")
    void testGetAllMyWorkProfiles_MultiCompany() throws Exception {
        CompanyMember memberInCompB = CompanyMember.builder()
                .id(102L)
                .user(currentUser)
                .company(companyB)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .title("Technical Interviewer")
                .department("Engineering")
                .build();

        when(companyMemberRepository.findByUserId(1L)).thenReturn(List.of(memberA, memberInCompB));

        mockMvc.perform(get("/api/company/work-profiles/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].companyId").value(10))
                .andExpect(jsonPath("$.data[0].role").value("RECRUITER"))
                .andExpect(jsonPath("$.data[1].companyId").value(20))
                .andExpect(jsonPath("$.data[1].role").value("INTERVIEWER"));
    }

    @Test
    @DisplayName("GET /api/recruiter/profile - Recruiter default work profile endpoint works")
    void testGetRecruiterDefaultWorkProfile() throws Exception {
        when(companyMemberRepository.findByUserId(1L)).thenReturn(List.of(memberA));

        mockMvc.perform(get("/api/recruiter/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.role").value("RECRUITER"))
                .andExpect(jsonPath("$.data.title").value("Senior Recruiter"));
    }
}
