package com.hyrrapp.modules.application.mapper;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JobApplicationMapperTest {

    @Test
    @DisplayName("Should map JobApplication entity to JobApplicationResponse with all fields")
    void testToResponse() {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = LocalDate.now();

        JobApplication application = JobApplication.builder()
                .id(101L)
                .companyName("Google")
                .jobTitle("Software Engineer")
                .jobUrl("https://careers.google.com/jobs/123")
                .location("Bangalore")
                .employmentType(EmploymentType.FULL_TIME)
                .salary(new BigDecimal("1500000.00"))
                .appliedDate(today)
                .status(ApplicationStatus.APPLIED)
                .notes("Referred by Alice")
                .createdAt(now)
                .updatedAt(now)
                .build();

        JobApplicationResponse response = JobApplicationMapper.toResponse(application);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(101L);
        assertThat(response.getCompanyName()).isEqualTo("Google");
        assertThat(response.getJobTitle()).isEqualTo("Software Engineer");
        assertThat(response.getJobUrl()).isEqualTo("https://careers.google.com/jobs/123");
        assertThat(response.getLocation()).isEqualTo("Bangalore");
        assertThat(response.getEmploymentType()).isEqualTo(EmploymentType.FULL_TIME);
        assertThat(response.getSalary()).isEqualTo(new BigDecimal("1500000.00"));
        assertThat(response.getAppliedDate()).isEqualTo(today);
        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(response.getNotes()).isEqualTo("Referred by Alice");
        assertThat(response.getCreatedAt()).isEqualTo(now);
        assertThat(response.getUpdatedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("Should return null when JobApplication is null")
    void testToResponse_Null() {
        assertThat(JobApplicationMapper.toResponse(null)).isNull();
    }

    @Test
    @DisplayName("Should map list of JobApplication entities to list of JobApplicationResponse")
    void testToResponseList() {
        JobApplication app1 = JobApplication.builder().id(1L).companyName("A").jobTitle("Eng").build();
        JobApplication app2 = JobApplication.builder().id(2L).companyName("B").jobTitle("Dev").build();

        List<JobApplicationResponse> responses = JobApplicationMapper.toResponseList(Arrays.asList(app1, app2));

        assertThat(responses).hasSize(2);
        assertThat(responses.get(0).getId()).isEqualTo(1L);
        assertThat(responses.get(1).getId()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Should return empty list for null or empty application list")
    void testToResponseList_EmptyOrNull() {
        assertThat(JobApplicationMapper.toResponseList(null)).isEmpty();
        assertThat(JobApplicationMapper.toResponseList(Collections.emptyList())).isEmpty();
    }

    @Test
    @DisplayName("Should map Page of JobApplication entities to PageResponse")
    void testToPageResponse() {
        JobApplication app1 = JobApplication.builder().id(1L).companyName("A").jobTitle("Eng").build();
        Page<JobApplication> page = new PageImpl<>(List.of(app1), PageRequest.of(0, 10), 1);

        PageResponse<JobApplicationResponse> pageResponse = JobApplicationMapper.toPageResponse(page);

        assertThat(pageResponse).isNotNull();
        assertThat(pageResponse.getContent()).hasSize(1);
        assertThat(pageResponse.getTotalElements()).isEqualTo(1);
        assertThat(pageResponse.isFirst()).isTrue();
    }

    @Test
    @DisplayName("Should return empty PageResponse when page is null")
    void testToPageResponse_Null() {
        PageResponse<JobApplicationResponse> pageResponse = JobApplicationMapper.toPageResponse(null);

        assertThat(pageResponse).isNotNull();
        assertThat(pageResponse.getContent()).isEmpty();
        assertThat(pageResponse.getTotalElements()).isEqualTo(0);
    }
}
