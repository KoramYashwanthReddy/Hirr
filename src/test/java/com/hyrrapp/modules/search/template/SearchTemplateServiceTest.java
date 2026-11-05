package com.hyrrapp.modules.search.template;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CandidateSearchResponse;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CategorySearchResult;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.CreateSavedSearchRequest;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.SavedSearchCriteriaDto;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.SavedSearchDto;
import com.hyrrapp.modules.search.saved.service.SavedSearchService;
import com.hyrrapp.modules.search.service.CandidateSearchService;
import com.hyrrapp.modules.search.template.dto.SearchTemplateDtos.*;
import com.hyrrapp.modules.search.template.entity.SearchTemplate;
import com.hyrrapp.modules.search.template.repository.SearchTemplateRepository;
import com.hyrrapp.modules.search.template.service.impl.SearchTemplateServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * HirrApp Unified Search Platform (HUSP) — Module 73
 * Unit Tests for Search Template Management Engine
 */
@ExtendWith(MockitoExtension.class)
class SearchTemplateServiceTest {

    @Mock
    private SearchTemplateRepository templateRepository;

    @Mock
    private CandidateSearchService candidateSearchService;

    @Mock
    private SavedSearchService savedSearchService;

    @InjectMocks
    private SearchTemplateServiceImpl searchTemplateService;

    private UserPrincipal testUser;

    @BeforeEach
    void setUp() {
        testUser = UserPrincipal.builder()
                .id(101L)
                .email("recruiter@hirrapp.com")
                .role(com.hyrrapp.modules.auth.entity.Role.RECRUITER)
                .build();

        ReflectionTestUtils.setField(searchTemplateService, "savedSearchService", savedSearchService);
    }

    @Test
    @DisplayName("Create Search Template — Saves Valid Template with Default Version 1")
    void testCreateSearchTemplate_Success() {
        CreateSearchTemplateRequest request = CreateSearchTemplateRequest.builder()
                .name("Senior Java Engineer Requisition")
                .description("Reusable search template for staffing Java backend teams")
                .category("ENGINEERING")
                .domain("CANDIDATE")
                .tags(List.of("java", "spring-boot", "backend"))
                .criteria(SavedSearchCriteriaDto.builder()
                        .query("Java Spring Boot")
                        .domain("CANDIDATE")
                        .location("Bengaluru")
                        .skills(List.of("Java", "Spring Boot", "PostgreSQL"))
                        .build())
                .build();

        when(templateRepository.save(any(SearchTemplate.class))).thenAnswer(invocation -> {
            SearchTemplate t = invocation.getArgument(0);
            t.setId(1L);
            t.setTemplateId("tmpl_12345678");
            return t;
        });

        SearchTemplateDto result = searchTemplateService.createTemplate(testUser, request);

        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo("Senior Java Engineer Requisition");
        assertThat(result.getCategory()).isEqualTo("ENGINEERING");
        assertThat(result.getDomain()).isEqualTo("CANDIDATE");
        assertThat(result.getUserId()).isEqualTo(101L);

        verify(templateRepository, times(1)).save(any(SearchTemplate.class));
    }

    @Test
    @DisplayName("Update Search Template — Updates Fields Successfully")
    void testUpdateSearchTemplate_Success() {
        SearchTemplate existing = SearchTemplate.builder()
                .id(100L)
                .templateId("tmpl_100")
                .name("Staff Architect Template")
                .category("ENGINEERING")
                .domain("CANDIDATE")
                .schemaVersion(1)
                .usageCount(3)
                .userId(101L)
                .tenantId(0L)
                .queryDefinitionJson("{\"query\":\"Architect\"}")
                .build();

        when(templateRepository.findByTemplateIdAndUserId("tmpl_100", 101L)).thenReturn(Optional.of(existing));
        when(templateRepository.save(any(SearchTemplate.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateSearchTemplateRequest updateReq = UpdateSearchTemplateRequest.builder()
                .name("Staff Distributed Systems Architect Template")
                .category("ENGINEERING")
                .domain("CANDIDATE")
                .tags(List.of("distributed-systems", "architecture"))
                .criteria(SavedSearchCriteriaDto.builder().query("Staff Architect Distributed").build())
                .build();

        SearchTemplateDto updated = searchTemplateService.updateTemplate(testUser, "tmpl_100", updateReq);

        assertThat(updated.getName()).isEqualTo("Staff Distributed Systems Architect Template");
        verify(templateRepository, times(1)).save(any(SearchTemplate.class));
    }

    @Test
    @DisplayName("Duplicate Search Template — Appends Copy and Resets Telemetry")
    void testDuplicateSearchTemplate_CreatesCopy() {
        SearchTemplate original = SearchTemplate.builder()
                .id(200L)
                .templateId("tmpl_orig")
                .name("Product Manager Search")
                .description("PM search across network")
                .category("PRODUCT")
                .domain("CANDIDATE")
                .tagsJson("[\"product\", \"roadmap\"]")
                .schemaVersion(1)
                .usageCount(12)
                .userId(101L)
                .tenantId(0L)
                .queryDefinitionJson("{\"query\":\"Product Manager\"}")
                .build();

        when(templateRepository.findByTemplateIdAndUserId("tmpl_orig", 101L)).thenReturn(Optional.of(original));
        when(templateRepository.save(any(SearchTemplate.class))).thenAnswer(invocation -> {
            SearchTemplate t = invocation.getArgument(0);
            t.setId(201L);
            t.setTemplateId("tmpl_copy_123");
            return t;
        });

        SearchTemplateDto copy = searchTemplateService.duplicateTemplate(testUser, "tmpl_orig", null);

        assertThat(copy.getName()).isEqualTo("Product Manager Search (Copy)");
        assertThat(copy.getUsageCount()).isEqualTo(0);
        assertThat(copy.getTemplateId()).isNotEqualTo("tmpl_orig");
    }

    @Test
    @DisplayName("Execute Search Template — Updates Usage Stats and Runs Search")
    void testExecuteSearchTemplate_IncrementsUsageCount() {
        SearchTemplate template = SearchTemplate.builder()
                .id(300L)
                .templateId("tmpl_exec_1")
                .name("Staff DevOps Template")
                .category("ENGINEERING")
                .domain("JOB")
                .usageCount(4)
                .userId(101L)
                .tenantId(0L)
                .queryDefinitionJson("{\"query\":\"DevOps Kubernetes\",\"domain\":\"JOB\",\"location\":\"Remote\"}")
                .build();

        when(templateRepository.findByTemplateIdAndUserId("tmpl_exec_1", 101L)).thenReturn(Optional.of(template));
        when(templateRepository.save(any(SearchTemplate.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CandidateSearchResponse searchResp = CandidateSearchResponse.builder()
                .query("DevOps Kubernetes")
                .totalCount(10L)
                .categories(Map.of("jobs", CategorySearchResult.builder().items(List.of()).total(10L).build()))
                .build();

        when(candidateSearchService.search(
                eq("DevOps Kubernetes"), eq("JOB"), anyInt(), anyInt(),
                anyString(), eq("Remote"), any(), any(), any(),
                any(), any(), any(), any()
        )).thenReturn(searchResp);

        TemplateExecutionResultDto result = searchTemplateService.executeTemplate(testUser, "tmpl_exec_1", PageRequest.of(0, 20));

        assertThat(result).isNotNull();
        assertThat(result.getTotalMatches()).isEqualTo(10);
        assertThat(template.getUsageCount()).isEqualTo(5);
        assertThat(template.getLastUsedAt()).isNotNull();

        verify(templateRepository, times(1)).save(template);
    }

    @Test
    @DisplayName("Create Saved Search From Template — Bridges to Module 72 Saved Searches")
    void testCreateSavedSearchFromTemplate_BridgesToModule72() {
        SearchTemplate template = SearchTemplate.builder()
                .id(400L)
                .templateId("tmpl_bridge_1")
                .name("Backend Hiring Requisition")
                .description("Template for hiring backend talent")
                .category("ENGINEERING")
                .domain("CANDIDATE")
                .userId(101L)
                .tenantId(0L)
                .queryDefinitionJson("{\"query\":\"Backend Lead\",\"domain\":\"CANDIDATE\",\"location\":\"Bengaluru\"}")
                .build();

        when(templateRepository.findByTemplateIdAndUserId("tmpl_bridge_1", 101L)).thenReturn(Optional.of(template));

        SavedSearchDto savedSearchDto = SavedSearchDto.builder()
                .id(9999L)
                .name("Backend Hiring Requisition (Alert)")
                .ownerUserId(101L)
                .alertEnabled(true)
                .build();

        when(savedSearchService.createSavedSearch(eq(testUser), any(CreateSavedSearchRequest.class)))
                .thenReturn(savedSearchDto);

        CreateSavedSearchFromTemplateRequest request = CreateSavedSearchFromTemplateRequest.builder()
                .name("Backend Hiring Requisition (Alert)")
                .alertEnabled(true)
                .alertFrequency("DAILY")
                .build();

        SavedSearchDto bridged = searchTemplateService.createSavedSearchFromTemplate(
                testUser, "tmpl_bridge_1", request
        );

        assertThat(bridged).isNotNull();
        assertThat(bridged.getId()).isEqualTo(9999L);
        assertThat(bridged.isAlertEnabled()).isTrue();

        ArgumentCaptor<CreateSavedSearchRequest> captor = ArgumentCaptor.forClass(CreateSavedSearchRequest.class);
        verify(savedSearchService, times(1)).createSavedSearch(eq(testUser), captor.capture());
        CreateSavedSearchRequest sentReq = captor.getValue();
        assertThat(sentReq.getName()).isEqualTo("Backend Hiring Requisition (Alert)");
        assertThat(sentReq.getAlertEnabled()).isTrue();
        assertThat(sentReq.getAlertFrequency()).isEqualTo("DAILY");
        assertThat(sentReq.getCriteria().getQuery()).isEqualTo("Backend Lead");
    }

    @Test
    @DisplayName("Delete Search Template — Scoped to Authenticated User")
    void testDeleteSearchTemplate_EnforcesOwnership() {
        searchTemplateService.deleteTemplate(testUser, "tmpl_del_1");
        verify(templateRepository, times(1)).deleteByTemplateIdAndUserId("tmpl_del_1", 101L);
    }

    @Test
    @DisplayName("Validate Search Template Criteria — Validates Template Definition")
    void testValidateSearchTemplate_ValidatesCriteria() {
        SearchTemplate validTemplate = SearchTemplate.builder()
                .id(500L)
                .templateId("tmpl_val_1")
                .name("Valid Template")
                .category("ENGINEERING")
                .domain("CANDIDATE")
                .schemaVersion(1)
                .userId(101L)
                .queryDefinitionJson("{\"query\":\"Java\",\"domain\":\"CANDIDATE\"}")
                .build();

        when(templateRepository.findByTemplateIdAndUserId("tmpl_val_1", 101L)).thenReturn(Optional.of(validTemplate));

        TemplateValidationResultDto result = searchTemplateService.validateTemplate(testUser, "tmpl_val_1");

        assertThat(result.isValid()).isTrue();
        assertThat(result.getErrors()).isEmpty();
    }
}
