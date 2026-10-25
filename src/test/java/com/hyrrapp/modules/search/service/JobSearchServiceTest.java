package com.hyrrapp.modules.search.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.recommendation.entity.UserSavedJob;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.dto.JobSearchFilterSummaryDto;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.dto.JobSearchSuggestionDto;
import com.hyrrapp.modules.search.service.impl.JobSearchServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobSearchServiceTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserSavedJobRepository userSavedJobRepository;

    @InjectMocks
    private JobSearchServiceImpl jobSearchService;

    private JobPosting sampleJob1;
    private JobPosting sampleJob2;

    @BeforeEach
    void setUp() {
        sampleJob1 = JobPosting.builder()
                .id(1L)
                .title("Senior Java Backend Engineer")
                .company("Google")
                .location("Bengaluru, Remote")
                .employmentType("Full-time")
                .department("Engineering")
                .experienceLevel("Mid-Senior level")
                .skills("Java, Spring Boot, PostgreSQL, Redis")
                .status("ACTIVE")
                .applicationsCount(5)
                .createdAt(LocalDateTime.now().minusDays(2))
                .build();

        sampleJob2 = JobPosting.builder()
                .id(2L)
                .title("Frontend Developer React")
                .company("Stripe")
                .location("Hyderabad, On-site")
                .employmentType("Full-time")
                .department("Engineering")
                .experienceLevel("Entry-level")
                .skills("JavaScript, React, CSS")
                .status("ACTIVE")
                .applicationsCount(15)
                .createdAt(LocalDateTime.now().minusDays(10))
                .build();
    }

    @Test
    @DisplayName("Should execute keyword search and return mapped DTOs with relevance scores")
    void testSearchJobs_Success() {
        Page<JobPosting> page = new PageImpl<>(List.of(sampleJob1, sampleJob2));
        when(jobPostingRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);
        when(userSavedJobRepository.findJobIdsByUserId(eq(100L))).thenReturn(List.of(1L));

        JobSearchCriteria criteria = JobSearchCriteria.builder()
                .query("Java Spring")
                .sort("RELEVANCE")
                .build();

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(criteria, 100L);

        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(2);

        JobSearchResultDto first = response.getContent().get(0);
        assertThat(first.getId()).isEqualTo(1L);
        assertThat(first.getTitle()).isEqualTo("Senior Java Backend Engineer");
        assertThat(first.getCompanyClass()).isEqualTo("google");
        assertThat(first.getWorkplaceType()).isEqualTo("Remote");
        assertThat(first.getIsSaved()).isTrue();
        assertThat(first.getEarlyApplicant()).isTrue(); // < 10 applicants
        assertThat(first.getRelevanceScore()).isGreaterThan(0);
    }

    @Test
    @DisplayName("Should retrieve autocomplete suggestions matching query prefix")
    void testGetSuggestions() {
        when(jobPostingRepository.findActiveJobs()).thenReturn(List.of(sampleJob1, sampleJob2));

        List<JobSearchSuggestionDto> suggestions = jobSearchService.getSuggestions("Java", 10);

        assertThat(suggestions).isNotEmpty();
        boolean hasJava = suggestions.stream().anyMatch(s -> s.getText().contains("Java"));
        assertThat(hasJava).isTrue();
    }

    @Test
    @DisplayName("Should compute filter summary facets correctly")
    void testGetFilterSummary() {
        when(jobPostingRepository.findActiveJobs()).thenReturn(List.of(sampleJob1, sampleJob2));

        JobSearchFilterSummaryDto summary = jobSearchService.getFilterSummary(null);

        assertThat(summary).isNotNull();
        assertThat(summary.getTotalActiveJobs()).isEqualTo(2);
        assertThat(summary.getWorkplaceCounts().get("Remote")).isEqualTo(1);
        assertThat(summary.getWorkplaceCounts().get("On-site")).isEqualTo(1);
    }

    @Test
    @DisplayName("Should save a job for user idempotently")
    void testSaveJob() {
        when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(sampleJob1));
        when(userSavedJobRepository.existsByUserIdAndJobId(100L, 1L)).thenReturn(false);

        boolean result = jobSearchService.saveJob(1L, 100L);

        assertThat(result).isTrue();
        verify(userSavedJobRepository, times(1)).save(any(UserSavedJob.class));
    }

    @Test
    @DisplayName("Should unsave a job successfully")
    void testUnsaveJob() {
        UserSavedJob saved = UserSavedJob.builder().id(10L).userId(100L).jobId(1L).build();
        when(userSavedJobRepository.findByUserIdAndJobId(100L, 1L)).thenReturn(Optional.of(saved));
        when(jobPostingRepository.findById(1L)).thenReturn(Optional.of(sampleJob1));

        boolean result = jobSearchService.unsaveJob(1L, 100L);

        assertThat(result).isTrue();
        verify(userSavedJobRepository, times(1)).delete(saved);
    }

    @Test
    @DisplayName("Should retrieve saved jobs for user")
    void testGetSavedJobs() {
        UserSavedJob saved = UserSavedJob.builder().id(10L).userId(100L).jobId(1L).build();
        Page<UserSavedJob> savedPage = new PageImpl<>(List.of(saved));
        when(userSavedJobRepository.findByUserId(eq(100L), any(Pageable.class))).thenReturn(savedPage);
        when(jobPostingRepository.findAllById(List.of(1L))).thenReturn(List.of(sampleJob1));

        PageResponse<JobSearchResultDto> response = jobSearchService.getSavedJobs(100L, 0, 10);

        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getId()).isEqualTo(1L);
        assertThat(response.getContent().get(0).getIsSaved()).isTrue();
    }
}
