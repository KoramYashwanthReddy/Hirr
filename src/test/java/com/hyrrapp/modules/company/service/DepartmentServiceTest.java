package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.CreateDepartmentRequest;
import com.hyrrapp.modules.company.dto.DepartmentResponse;
import com.hyrrapp.modules.company.entity.Department;
import com.hyrrapp.modules.company.entity.DepartmentStatus;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.WorkMode;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.DepartmentRepository;
import com.hyrrapp.modules.company.service.impl.DepartmentServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepartmentServiceTest {

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @InjectMocks
    private DepartmentServiceImpl departmentService;

    private Company testCompany;
    private User testHead;
    private Department testDept;

    @BeforeEach
    void setUp() {
        testCompany = Company.builder()
                .id(10L)
                .name("Google")
                .domain("google.com")
                .status("ACTIVE")
                .build();

        testHead = User.builder()
                .id(100L)
                .name("Koram Bhupal Reddy")
                .email("head@google.com")
                .build();

        testDept = Department.builder()
                .id(1L)
                .company(testCompany)
                .name("Engineering & Technology")
                .code("ENG")
                .description("Core software engineering")
                .division("Software")
                .costCenter("CC-102")
                .departmentHead(testHead)
                .status(DepartmentStatus.ACTIVE)
                .hiringQuota(20)
                .budgetCode("BUD-2026")
                .workMode(WorkMode.HYBRID)
                .visibleToTeamMembers(true)
                .restrictJobCreation(false)
                .build();

    }

    @Test
    @DisplayName("createDepartment - Successfully builds and persists new department")
    void testCreateDepartmentSuccess() {
        CreateDepartmentRequest req = CreateDepartmentRequest.builder()
                .name("Engineering & Technology")
                .code("ENG")
                .description("Core software engineering")
                .division("Software")
                .costCenter("CC-102")
                .departmentHeadId(100L)
                .status(DepartmentStatus.ACTIVE)
                .hiringQuota(20)
                .budgetCode("BUD-2026")
                .workMode(WorkMode.HYBRID)
                .visibleToTeamMembers(true)
                .restrictJobCreation(false)
                .build();

        when(companyRepository.findById(10L)).thenReturn(Optional.of(testCompany));
        when(departmentRepository.existsByCompanyIdAndCodeIgnoreCase(10L, "ENG")).thenReturn(false);
        when(departmentRepository.existsByCompanyIdAndNameIgnoreCase(10L, "Engineering & Technology")).thenReturn(false);
        when(userRepository.findById(100L)).thenReturn(Optional.of(testHead));
        when(companyMemberRepository.findByCompanyIdAndUserId(10L, 100L)).thenReturn(Optional.of(CompanyMember.builder()
                .company(testCompany).user(testHead).role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build()));
        when(departmentRepository.save(any(Department.class))).thenReturn(testDept);
        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of());
        when(companyMemberRepository.findByCompanyId(10L)).thenReturn(List.of());

        DepartmentResponse resp = departmentService.createDepartment(10L, req);

        assertNotNull(resp);
        assertEquals(1L, resp.getId());
        assertEquals("Engineering & Technology", resp.getName());
        assertEquals("ENG", resp.getCode());
        assertEquals("Koram Bhupal Reddy", resp.getDepartmentHeadName());
        assertEquals(20, resp.getHiringQuota());
        verify(departmentRepository, times(1)).save(any(Department.class));
    }

    @Test
    @DisplayName("createDepartment - Rejects a department head without active company membership")
    void testCreateDepartmentRejectsCrossCompanyDepartmentHead() {
        CreateDepartmentRequest request = CreateDepartmentRequest.builder()
                .name("Engineering").code("ENG").departmentHeadId(100L).build();
        when(companyRepository.findById(10L)).thenReturn(Optional.of(testCompany));
        when(departmentRepository.existsByCompanyIdAndCodeIgnoreCase(10L, "ENG")).thenReturn(false);
        when(departmentRepository.existsByCompanyIdAndNameIgnoreCase(10L, "Engineering")).thenReturn(false);
        when(userRepository.findById(100L)).thenReturn(Optional.of(testHead));
        when(companyMemberRepository.findByCompanyIdAndUserId(10L, 100L)).thenReturn(Optional.empty());

        assertThrows(BadRequestException.class, () -> departmentService.createDepartment(10L, request));
        verify(departmentRepository, never()).save(any(Department.class));
    }

    @Test
    @DisplayName("createDepartment - Throws BadRequestException when department code is duplicate")
    void testCreateDepartmentDuplicateCodeThrowsException() {
        CreateDepartmentRequest req = CreateDepartmentRequest.builder()
                .name("Engineering")
                .code("ENG")
                .build();

        when(companyRepository.findById(10L)).thenReturn(Optional.of(testCompany));
        when(departmentRepository.existsByCompanyIdAndCodeIgnoreCase(10L, "ENG")).thenReturn(true);

        BadRequestException ex = assertThrows(BadRequestException.class, () -> departmentService.createDepartment(10L, req));
        assertTrue(ex.getMessage().contains("already in use"));
    }

    @Test
    @DisplayName("getDepartmentById - Returns department when exists")
    void testGetDepartmentByIdSuccess() {
        when(departmentRepository.findByIdAndCompanyId(1L, 10L)).thenReturn(Optional.of(testDept));
        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of());
        when(companyMemberRepository.findByCompanyId(10L)).thenReturn(List.of());

        DepartmentResponse resp = departmentService.getDepartmentById(10L, 1L);

        assertNotNull(resp);
        assertEquals("ENG", resp.getCode());
        assertEquals("Google", resp.getCompanyName());
    }

    @Test
    @DisplayName("getDepartmentById - Throws ResourceNotFoundException when non-existent")
    void testGetDepartmentByIdNotFound() {
        when(departmentRepository.findByIdAndCompanyId(99L, 10L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> departmentService.getDepartmentById(10L, 99L));
    }

    @Test
    @DisplayName("getCompanyDepartments - Returns list of company departments")
    void testGetCompanyDepartments() {
        when(departmentRepository.findByCompanyId(10L)).thenReturn(List.of(testDept));
        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of());
        when(companyMemberRepository.findByCompanyId(10L)).thenReturn(List.of());

        List<DepartmentResponse> list = departmentService.getCompanyDepartments(10L, null);

        assertEquals(1, list.size());
        assertEquals("Engineering & Technology", list.get(0).getName());
    }

    @Test
    @DisplayName("checkCodeAvailable - Returns true if code is unused")
    void testCheckCodeAvailable() {
        when(departmentRepository.existsByCompanyIdAndCodeIgnoreCase(10L, "NEW")).thenReturn(false);

        assertTrue(departmentService.checkCodeAvailable(10L, "NEW", null));
    }
}
