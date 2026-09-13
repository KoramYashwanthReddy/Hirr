package com.hyrrapp.modules.search.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.search.criteria.ApplicationSearchCriteria;
import com.hyrrapp.modules.search.service.impl.ApplicationSearchServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationSearchServiceTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ApplicationSearchServiceImpl applicationSearchService;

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
                .jobTitle("Senior Software Engineer")
                .location("Mountain View, CA")
                .employmentType(EmploymentType.FULL_TIME)
                .salary(new BigDecimal("180000.00"))
                .appliedDate(LocalDate.now().minusDays(5))
                .status(ApplicationStatus.INTERVIEW)
                .notes("Strong system design interview preparation")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Should execute search with keyword and status filters")
    void testSearchWithFilters() {
        ApplicationSearchCriteria criteria = ApplicationSearchCriteria.builder()
                .keyword("engineer")
                .status(ApplicationStatus.INTERVIEW)
                .page(0)
                .size(10)
                .sortBy("appliedDate")
                .sortDirection("desc")
                .build();

        Page<JobApplication> page = new PageImpl<>(List.of(sampleApplication));

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        PageResponse<JobApplicationResponse> response = applicationSearchService.searchApplications(criteria, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getCompanyName()).isEqualTo("Google");
        assertThat(response.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should execute search with date range and salary bounds")
    void testSearchWithDateAndSalaryBounds() {
        ApplicationSearchCriteria criteria = ApplicationSearchCriteria.builder()
                .fromDate(LocalDate.now().minusDays(10))
                .toDate(LocalDate.now())
                .minSalary(new BigDecimal("150000"))
                .maxSalary(new BigDecimal("200000"))
                .page(0)
                .size(10)
                .build();

        Page<JobApplication> page = new PageImpl<>(List.of(sampleApplication));

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        PageResponse<JobApplicationResponse> response = applicationSearchService.searchApplications(criteria, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(1);
    }

    @Test
    @DisplayName("Should return empty page response when no applications match criteria")
    void testEmptySearchResults() {
        ApplicationSearchCriteria criteria = ApplicationSearchCriteria.builder()
                .keyword("nonexistent")
                .page(0)
                .size(10)
                .build();

        Page<JobApplication> emptyPage = new PageImpl<>(List.of());

        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));
        when(jobApplicationRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(emptyPage);

        PageResponse<JobApplicationResponse> response = applicationSearchService.searchApplications(criteria, "jane.doe@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getContent()).isEmpty();
        assertThat(response.getTotalElements()).isEqualTo(0);
    }

    @Test
    @DisplayName("Should reject invalid page index (< 0) with 400 Bad Request")
    void testInvalidPage() {
        ApplicationSearchCriteria criteria = ApplicationSearchCriteria.builder().page(-1).size(10).build();
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> applicationSearchService.searchApplications(criteria, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Page index must not be less than zero");
    }

    @Test
    @DisplayName("Should reject invalid page size (> 50 or < 1) with 400 Bad Request")
    void testInvalidSize() {
        ApplicationSearchCriteria criteriaOver = ApplicationSearchCriteria.builder().page(0).size(100).build();
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> applicationSearchService.searchApplications(criteriaOver, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Page size must be between 1 and 50");
    }

    @Test
    @DisplayName("Should reject fromDate after toDate with 400 Bad Request")
    void testInvalidDateRange() {
        ApplicationSearchCriteria criteria = ApplicationSearchCriteria.builder()
                .fromDate(LocalDate.of(2026, 9, 10))
                .toDate(LocalDate.of(2026, 9, 1))
                .build();
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> applicationSearchService.searchApplications(criteria, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("fromDate");
    }

    @Test
    @DisplayName("Should reject minSalary greater than maxSalary with 400 Bad Request")
    void testInvalidSalaryRange() {
        ApplicationSearchCriteria criteria = ApplicationSearchCriteria.builder()
                .minSalary(new BigDecimal("200000"))
                .maxSalary(new BigDecimal("100000"))
                .build();
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> applicationSearchService.searchApplications(criteria, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("minSalary");
    }

    @Test
    @DisplayName("Should reject invalid sort field with 400 Bad Request")
    void testInvalidSortField() {
        ApplicationSearchCriteria criteria = ApplicationSearchCriteria.builder()
                .sortBy("secretColumn")
                .build();
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> applicationSearchService.searchApplications(criteria, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid sort field");
    }

    @Test
    @DisplayName("Should reject invalid sort direction with 400 Bad Request")
    void testInvalidSortDirection() {
        ApplicationSearchCriteria criteria = ApplicationSearchCriteria.builder()
                .sortDirection("diagonal")
                .build();
        when(userRepository.findByEmail("jane.doe@example.com")).thenReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> applicationSearchService.searchApplications(criteria, "jane.doe@example.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid sort direction");
    }
}
