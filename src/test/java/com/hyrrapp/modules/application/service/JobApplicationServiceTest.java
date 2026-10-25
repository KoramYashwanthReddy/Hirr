package com.hyrrapp.modules.application.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.JobApplicationCreateRequest;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.dto.JobApplicationUpdateRequest;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.service.impl.JobApplicationServiceImpl;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobApplicationServiceTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository statusHistoryRepository;

    @Mock
    private com.hyrrapp.modules.application.repository.JobApplicationSubmissionLedgerRepository submissionLedgerRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private com.hyrrapp.modules.automation.event.DomainEventPublisher domainEventPublisher;

    @InjectMocks
    private JobApplicationServiceImpl jobApplicationService;

    private User sampleUser;
    private JobApplication sampleApplication;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(1L)
                .name("Jane Doe")
                .email("jane.doe@example.com")
                .role(Role.USER)
                .active(true)
                .build();

        sampleApplication = JobApplication.builder()
                .id(100L)
                .user(sampleUser)
                .companyName("Google")
                .jobTitle("Software Engineer")
                .jobUrl("https://careers.google.com/jobs/123")
                .location("Bangalore")
                .employmentType(EmploymentType.FULL_TIME)
                .salary(new BigDecimal("1500000.00"))
                .appliedDate(LocalDate.of(2026, 9, 1))
                .status(ApplicationStatus.APPLIED)
                .notes("Applied via company portal")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Should create job application with APPLIED status for authenticated user")
    void testCreateApplicationSuccess() {
        JobApplicationCreateRequest request = JobApplicationCreateRequest.builder()
                .companyName("Google")
                .jobTitle("Software Engineer")
                .jobUrl("https://careers.google.com/jobs/123")
                .location("Bangalore")
                .employmentType(EmploymentType.FULL_TIME)
                .salary(new BigDecimal("1500000.00"))
                .appliedDate(LocalDate.of(2026, 9, 1))
                .notes("Applied via company portal")
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.save(any(JobApplication.class))).thenReturn(sampleApplication);

        JobApplicationResponse response = jobApplicationService.createApplication(request, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getCompanyName()).isEqualTo("Google");
        assertThat(response.getJobTitle()).isEqualTo("Software Engineer");
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        verify(jobApplicationRepository).save(any(JobApplication.class));
    }

    @Test
    @DisplayName("Should retrieve only authenticated user's applications with pagination")
    void testGetMyApplications() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<JobApplication> page = new PageImpl<>(List.of(sampleApplication), pageable, 1);

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByUserId(any(Long.class), any(Pageable.class))).thenReturn(page);

        PageResponse<JobApplicationResponse> response = jobApplicationService.getMyApplications("jane.doe@example.com", pageable);

        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getCompanyName()).isEqualTo("Google");
        assertThat(response.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should retrieve own application by ID")
    void testGetMyApplicationByIdSuccess() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));

        JobApplicationResponse response = jobApplicationService.getMyApplicationById(100L, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getCompanyName()).isEqualTo("Google");
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when application belongs to another user or doesn't exist")
    void testGetMyApplicationByIdNotFound() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(999L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> jobApplicationService.getMyApplicationById(999L, "jane.doe@example.com"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("JobApplication not found");
    }

    @Test
    @DisplayName("Should update own application successfully")
    void testUpdateMyApplicationSuccess() {
        JobApplicationUpdateRequest updateRequest = JobApplicationUpdateRequest.builder()
                .companyName("Alphabet")
                .jobTitle("Senior Software Engineer")
                .jobUrl("https://careers.google.com/jobs/456")
                .location("Hyderabad")
                .employmentType(EmploymentType.FULL_TIME)
                .salary(new BigDecimal("2000000.00"))
                .appliedDate(LocalDate.of(2026, 9, 2))
                .notes("Updated notes")
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));
        when(jobApplicationRepository.save(any(JobApplication.class))).thenAnswer(invocation -> invocation.getArgument(0));

        JobApplicationResponse response = jobApplicationService.updateMyApplication(100L, updateRequest, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getCompanyName()).isEqualTo("Alphabet");
        assertThat(response.getJobTitle()).isEqualTo("Senior Software Engineer");
        assertThat(response.getLocation()).isEqualTo("Hyderabad");
        assertThat(response.getSalary()).isEqualTo(new BigDecimal("2000000.00"));
        verify(jobApplicationRepository).save(sampleApplication);
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when updating application of another user")
    void testUpdateMyApplicationNotOwned() {
        JobApplicationUpdateRequest updateRequest = JobApplicationUpdateRequest.builder()
                .companyName("Alphabet")
                .jobTitle("Senior Software Engineer")
                .appliedDate(LocalDate.of(2026, 9, 2))
                .build();

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> jobApplicationService.updateMyApplication(100L, updateRequest, "jane.doe@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Should delete own application successfully")
    void testDeleteMyApplicationSuccess() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(sampleApplication));

        jobApplicationService.deleteMyApplication(100L, "jane.doe@example.com");

        verify(jobApplicationRepository).delete(sampleApplication);
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when deleting application of another user")
    void testDeleteMyApplicationNotOwned() {
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> jobApplicationService.deleteMyApplication(100L, "jane.doe@example.com"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Should retrieve all applications across users for admin")
    void testGetAllApplicationsForAdmin() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<JobApplication> page = new PageImpl<>(List.of(sampleApplication), pageable, 1);

        when(jobApplicationRepository.findAll(any(Pageable.class))).thenReturn(page);

        PageResponse<JobApplicationResponse> response = jobApplicationService.getAllApplicationsForAdmin(pageable);

        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getTotalElements()).isEqualTo(1);
    }
}
