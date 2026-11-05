package com.hyrrapp.search.querybuilder;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.search.booleanquery.BooleanSearchService;
import com.hyrrapp.search.booleanquery.ast.AndNode;
import com.hyrrapp.search.booleanquery.ast.BooleanExpressionNode;
import com.hyrrapp.search.booleanquery.ast.OrNode;
import com.hyrrapp.search.model.SavedSearchQuery;
import com.hyrrapp.search.repository.SavedSearchQueryRepository;
import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 63 — Advanced Search Query Builder and Saved Query Expressions")
class AdvancedSearchQueryBuilderTest {

    @Mock
    private SearchAuthorizationService authorizationService;

    @Mock
    private SavedSearchQueryRepository savedSearchQueryRepository;

    private BooleanSearchService booleanSearchService;
    private QueryBuilderFieldRegistry fieldRegistry;
    private QueryBuilderCompilerAndValidator compilerAndValidator;
    private DefaultSavedSearchQueryService savedSearchQueryService;
    private ObjectMapper objectMapper;

    private SearchPrincipal recruiterPrincipal;
    private SearchPrincipal memberPrincipal;
    private SearchPrincipal otherTenantPrincipal;

    @BeforeEach
    void setUp() {
        booleanSearchService = new BooleanSearchService();
        fieldRegistry = new QueryBuilderFieldRegistry(authorizationService);
        compilerAndValidator = new QueryBuilderCompilerAndValidator(fieldRegistry, booleanSearchService);
        objectMapper = new ObjectMapper();

        savedSearchQueryService = new DefaultSavedSearchQueryService(
                savedSearchQueryRepository,
                compilerAndValidator,
                fieldRegistry,
                authorizationService,
                null,
                null,
                null,
                objectMapper
        );

        recruiterPrincipal = SearchPrincipal.of(101L, "recruiter@acme.com", "RECRUITER", 1000L);
        memberPrincipal = SearchPrincipal.of(201L, "candidate@acme.com", "CANDIDATE", 1000L);
        otherTenantPrincipal = SearchPrincipal.of(301L, "other@tenant2.com", "RECRUITER", 2000L);
    }

    @Nested
    @DisplayName("1. Searchable Field Registry & Role Access")
    class FieldRegistryTests {

        @Test
        @DisplayName("AC-03: Recruiter can access candidate, job, and company fields")
        void recruiterCanAccessAllFields() {
            when(authorizationService.isRecruiterOrAdmin(recruiterPrincipal)).thenReturn(true);

            List<SearchableFieldDescriptorDto> jobFields = fieldRegistry.getAuthorizedFields("JOB", recruiterPrincipal);
            assertThat(jobFields).isNotEmpty();
            assertThat(jobFields.stream().map(SearchableFieldDescriptorDto::getField))
                    .contains("skills", "title", "company", "location", "experience");

            List<SearchableFieldDescriptorDto> candidateFields = fieldRegistry.getAuthorizedFields("CANDIDATE", recruiterPrincipal);
            assertThat(candidateFields).isNotEmpty();
            assertThat(candidateFields.stream().map(SearchableFieldDescriptorDto::getField))
                    .contains("skills", "title", "headline", "currentCompany", "experience");
        }

        @Test
        @DisplayName("AC-03: General candidate member cannot access restricted candidate search fields")
        void memberCannotAccessRestrictedCandidateFields() {
            when(authorizationService.isRecruiterOrAdmin(memberPrincipal)).thenReturn(false);

            List<SearchableFieldDescriptorDto> candidateFields = fieldRegistry.getAuthorizedFields("CANDIDATE", memberPrincipal);
            assertThat(candidateFields).isEmpty(); // All candidate fields require recruiter/admin
        }
    }

    @Nested
    @DisplayName("2. Condition Building, Compilation & Preview")
    class ConditionBuildingTests {

        @Test
        @DisplayName("AC-04, AC-05, AC-09: Compiles simple conjunction: Skills CONTAINS ALL (Java, Spring Boot) AND Location = Hyderabad")
        void testSimpleConjunctionCompilation() {
            ConditionRuleDto skillsCond = ConditionRuleDto.builder()
                    .field("skills")
                    .operator(QueryBuilderOperator.CONTAINS_ALL)
                    .value(List.of("Java", "Spring Boot"))
                    .build();

            ConditionRuleDto locCond = ConditionRuleDto.builder()
                    .field("location")
                    .operator(QueryBuilderOperator.EQUALS)
                    .value("Hyderabad")
                    .build();

            ConditionGroupDto rootGroup = ConditionGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .conditions(List.of(skillsCond, locCond))
                    .build();

            StructuredQueryBuilderRequest req = StructuredQueryBuilderRequest.builder()
                    .domain("JOB")
                    .rootGroup(rootGroup)
                    .build();

            QueryBuilderPreviewDto preview = compilerAndValidator.preview(req, recruiterPrincipal);
            assertThat(preview.isValid()).isTrue();
            assertThat(preview.getHumanReadable()).contains("Required Skills CONTAINS ALL (Java, Spring Boot)");
            assertThat(preview.getHumanReadable()).contains("AND Location = Hyderabad");

            assertThat(preview.getCompiledBooleanQuery())
                    .isEqualTo("(skills:\"Java\" AND skills:\"Spring Boot\") AND location:\"Hyderabad\"");
        }

        @Test
        @DisplayName("AC-06, AC-07, AC-10: Nested Boolean groups: (Java OR Kotlin) AND Experience >= 3")
        void testNestedGroupsAndAstIntegration() {
            // Nested Group: Java OR Kotlin
            ConditionRuleDto javaCond = ConditionRuleDto.builder()
                    .field("skills")
                    .operator(QueryBuilderOperator.EQUALS)
                    .value("Java")
                    .build();

            ConditionRuleDto kotlinCond = ConditionRuleDto.builder()
                    .field("skills")
                    .operator(QueryBuilderOperator.EQUALS)
                    .value("Kotlin")
                    .build();

            ConditionGroupDto skillGroup = ConditionGroupDto.builder()
                    .combinator(LogicalCombinator.OR)
                    .conditions(List.of(javaCond, kotlinCond))
                    .build();

            // Sibling condition: Experience >= 3
            ConditionRuleDto expCond = ConditionRuleDto.builder()
                    .field("experience")
                    .operator(QueryBuilderOperator.GREATER_THAN_OR_EQUAL)
                    .value(3)
                    .build();

            ConditionGroupDto rootGroup = ConditionGroupDto.builder()
                    .combinator(LogicalCombinator.AND)
                    .groups(List.of(skillGroup))
                    .conditions(List.of(expCond))
                    .build();

            StructuredQueryBuilderRequest req = StructuredQueryBuilderRequest.builder()
                    .domain("JOB")
                    .rootGroup(rootGroup)
                    .build();

            QueryBuilderPreviewDto preview = compilerAndValidator.preview(req, recruiterPrincipal);
            assertThat(preview.isValid()).isTrue();
            assertThat(preview.getCompiledBooleanQuery())
                    .isEqualTo("experience:>=3 AND (skills:\"Java\" OR skills:\"Kotlin\")");

            // Verify compilation directly into Module 61 AST
            BooleanExpressionNode ast = compilerAndValidator.compileToAst(rootGroup, "JOB");
            assertThat(ast).isNotNull();
            assertThat(ast).isInstanceOf(AndNode.class);

            AndNode andNode = (AndNode) ast;
            assertThat(andNode.getRight()).isNotNull();
        }

        @Test
        @DisplayName("AC-07: Negated condition rule: NOT (Android)")
        void testNegatedConditionRule() {
            ConditionRuleDto androidCond = ConditionRuleDto.builder()
                    .field("skills")
                    .operator(QueryBuilderOperator.EQUALS)
                    .value("Android")
                    .negated(true)
                    .build();

            ConditionGroupDto rootGroup = ConditionGroupDto.builder()
                    .conditions(List.of(androidCond))
                    .build();

            String compiled = compilerAndValidator.compileToBooleanQuery(rootGroup, "JOB");
            assertThat(compiled).isEqualTo("NOT (skills:\"Android\")");
        }
    }

    @Nested
    @DisplayName("3. Query Builder Validation & Guardrails")
    class ValidationGuardrailsTests {

        @Test
        @DisplayName("AC-08: Rejects empty query without conditions")
        void rejectsEmptyConditions() {
            ConditionGroupDto emptyGroup = ConditionGroupDto.builder().build();
            StructuredQueryBuilderRequest req = StructuredQueryBuilderRequest.builder()
                    .domain("JOB")
                    .rootGroup(emptyGroup)
                    .build();

            assertThatThrownBy(() -> compilerAndValidator.validate(req, recruiterPrincipal))
                    .isInstanceOf(QueryBuilderValidationException.class)
                    .hasMessageContaining("at least one condition");
        }

        @Test
        @DisplayName("AC-08: Rejects unsupported field name")
        void rejectsUnsupportedField() {
            ConditionRuleDto badFieldCond = ConditionRuleDto.builder()
                    .field("unsupportedFieldXYZ")
                    .operator(QueryBuilderOperator.EQUALS)
                    .value("test")
                    .build();

            ConditionGroupDto rootGroup = ConditionGroupDto.builder()
                    .conditions(List.of(badFieldCond))
                    .build();

            StructuredQueryBuilderRequest req = StructuredQueryBuilderRequest.builder()
                    .domain("JOB")
                    .rootGroup(rootGroup)
                    .build();

            assertThatThrownBy(() -> compilerAndValidator.validate(req, recruiterPrincipal))
                    .isInstanceOf(QueryBuilderValidationException.class)
                    .hasMessageContaining("Unsupported field 'unsupportedFieldXYZ'");
        }

        @Test
        @DisplayName("AC-08: Rejects incompatible operator for field type")
        void rejectsIncompatibleOperator() {
            // "title" is TEXT type, does not support BETWEEN operator
            ConditionRuleDto invalidOpCond = ConditionRuleDto.builder()
                    .field("title")
                    .operator(QueryBuilderOperator.BETWEEN)
                    .value("A")
                    .secondaryValue("Z")
                    .build();

            ConditionGroupDto rootGroup = ConditionGroupDto.builder()
                    .conditions(List.of(invalidOpCond))
                    .build();

            StructuredQueryBuilderRequest req = StructuredQueryBuilderRequest.builder()
                    .domain("JOB")
                    .rootGroup(rootGroup)
                    .build();

            assertThatThrownBy(() -> compilerAndValidator.validate(req, recruiterPrincipal))
                    .isInstanceOf(QueryBuilderValidationException.class)
                    .hasMessageContaining("Operator 'BETWEEN' is not supported for field 'title'");
        }

        @Test
        @DisplayName("AC-08: Rejects empty value on non-boolean condition")
        void rejectsEmptyValue() {
            ConditionRuleDto emptyValCond = ConditionRuleDto.builder()
                    .field("title")
                    .operator(QueryBuilderOperator.EQUALS)
                    .value("   ")
                    .build();

            ConditionGroupDto rootGroup = ConditionGroupDto.builder()
                    .conditions(List.of(emptyValCond))
                    .build();

            StructuredQueryBuilderRequest req = StructuredQueryBuilderRequest.builder()
                    .domain("JOB")
                    .rootGroup(rootGroup)
                    .build();

            assertThatThrownBy(() -> compilerAndValidator.validate(req, recruiterPrincipal))
                    .isInstanceOf(QueryBuilderValidationException.class)
                    .hasMessageContaining("Value cannot be empty for field 'title'");
        }

        @Test
        @DisplayName("AC-08: Rejects nesting depth exceeding maximum limit (> 5)")
        void rejectsExcessiveNestingDepth() {
            // Build 6 levels of nesting
            ConditionGroupDto level6 = ConditionGroupDto.builder()
                    .conditions(List.of(ConditionRuleDto.builder().field("title").operator(QueryBuilderOperator.EQUALS).value("Dev").build()))
                    .build();
            ConditionGroupDto level5 = ConditionGroupDto.builder().groups(List.of(level6)).build();
            ConditionGroupDto level4 = ConditionGroupDto.builder().groups(List.of(level5)).build();
            ConditionGroupDto level3 = ConditionGroupDto.builder().groups(List.of(level4)).build();
            ConditionGroupDto level2 = ConditionGroupDto.builder().groups(List.of(level3)).build();
            ConditionGroupDto level1 = ConditionGroupDto.builder().groups(List.of(level2)).build();

            StructuredQueryBuilderRequest req = StructuredQueryBuilderRequest.builder()
                    .domain("JOB")
                    .rootGroup(level1)
                    .build();

            assertThatThrownBy(() -> compilerAndValidator.validate(req, recruiterPrincipal))
                    .isInstanceOf(QueryBuilderValidationException.class)
                    .hasMessageContaining("exceeds maximum allowed nesting depth of 5");
        }
    }

    @Nested
    @DisplayName("4. Saved Query Expressions & Lifecycle")
    class SavedQueryLifecycleTests {

        @Test
        @DisplayName("AC-12: Successfully persists new saved query expression")
        void testSaveQuery() {
            ConditionRuleDto rule = ConditionRuleDto.builder()
                    .field("skills")
                    .operator(QueryBuilderOperator.CONTAINS)
                    .value("Java")
                    .build();
            ConditionGroupDto group = ConditionGroupDto.builder().conditions(List.of(rule)).build();

            SaveSearchQueryCommand cmd = SaveSearchQueryCommand.builder()
                    .name("Java Developers in BLR")
                    .description("Core pipeline query")
                    .domain("JOB")
                    .rootGroup(group)
                    .visibility("PRIVATE")
                    .labels(List.of("Backend", "Priority"))
                    .build();

            when(savedSearchQueryRepository.save(any(SavedSearchQuery.class))).thenAnswer(invocation -> {
                SavedSearchQuery entity = invocation.getArgument(0);
                entity.setId(1L);
                return entity;
            });

            SavedSearchQueryDto dto = savedSearchQueryService.saveQuery(recruiterPrincipal, cmd);
            assertThat(dto).isNotNull();
            assertThat(dto.getQueryId()).isNotBlank();
            assertThat(dto.getName()).isEqualTo("Java Developers in BLR");
            assertThat(dto.getOwnerUserId()).isEqualTo(101L);
            assertThat(dto.getTenantId()).isEqualTo(1000L);
            assertThat(dto.getCompiledBooleanQuery()).isEqualTo("skills:Java");
        }

        @Test
        @DisplayName("AC-14: Successfully duplicates saved query with (Copy) appended")
        void testDuplicateQuery() {
            SavedSearchQuery original = SavedSearchQuery.builder()
                    .id(1L)
                    .queryId("orig-123")
                    .name("Original Search")
                    .domain("JOB")
                    .ownerUserId(101L)
                    .tenantId(1000L)
                    .queryDefinitionJson("{\"combinator\":\"AND\",\"conditions\":[{\"field\":\"title\",\"operator\":\"EQUALS\",\"value\":\"Engineer\"}]}")
                    .compiledBooleanQuery("title:\"Engineer\"")
                    .schemaVersion(1)
                    .visibility("PRIVATE")
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            when(savedSearchQueryRepository.findByQueryId("orig-123")).thenReturn(Optional.of(original));
            when(savedSearchQueryRepository.save(any(SavedSearchQuery.class))).thenAnswer(inv -> inv.getArgument(0));

            SavedSearchQueryDto duplicate = savedSearchQueryService.duplicateSavedQuery(recruiterPrincipal, "orig-123", null);
            assertThat(duplicate).isNotNull();
            assertThat(duplicate.getName()).isEqualTo("Original Search (Copy)");
            assertThat(duplicate.getQueryId()).isNotEqualTo("orig-123");
        }

        @Test
        @DisplayName("AC-15: Successfully deletes saved query when caller is owner")
        void testDeleteQuery() {
            SavedSearchQuery query = SavedSearchQuery.builder()
                    .id(1L)
                    .queryId("del-123")
                    .name("To Delete")
                    .ownerUserId(101L)
                    .tenantId(1000L)
                    .build();

            when(savedSearchQueryRepository.findByQueryId("del-123")).thenReturn(Optional.of(query));

            savedSearchQueryService.deleteSavedQuery(recruiterPrincipal, "del-123");
            verify(savedSearchQueryRepository, times(1)).delete(query);
        }
    }

    @Nested
    @DisplayName("5. Security, Ownership & Tenant Isolation")
    class SecurityAndTenantIsolationTests {

        @Test
        @DisplayName("AC-16: Rejects update or delete by non-owner user")
        void rejectsModificationByNonOwner() {
            SavedSearchQuery query = SavedSearchQuery.builder()
                    .id(1L)
                    .queryId("sec-123")
                    .name("Owner's Query")
                    .ownerUserId(101L) // Owned by user 101
                    .tenantId(1000L)
                    .visibility("PRIVATE")
                    .build();

            when(savedSearchQueryRepository.findByQueryId("sec-123")).thenReturn(Optional.of(query));
            when(authorizationService.isPlatformAdmin(memberPrincipal)).thenReturn(false);

            // Member is user 201
            assertThatThrownBy(() -> savedSearchQueryService.deleteSavedQuery(memberPrincipal, "sec-123"))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Only the owner or an administrator can modify or delete");
        }

        @Test
        @DisplayName("AC-17: Rejects cross-tenant access to saved query")
        void rejectsCrossTenantAccess() {
            SavedSearchQuery tenant1Query = SavedSearchQuery.builder()
                    .id(1L)
                    .queryId("tenant-1-query")
                    .name("Acme Confidential")
                    .ownerUserId(101L)
                    .tenantId(1000L) // Tenant 1000
                    .visibility("SHARED_ORGANIZATION")
                    .build();

            when(savedSearchQueryRepository.findByQueryId("tenant-1-query")).thenReturn(Optional.of(tenant1Query));

            // Caller is in Tenant 2000
            assertThatThrownBy(() -> savedSearchQueryService.getSavedQuery(otherTenantPrincipal, "tenant-1-query"))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Query does not belong to your organization tenant");
        }

        @Test
        @DisplayName("AC-18: Execution revalidation rejects queries containing newly restricted fields")
        void executionRevalidatesPermissions() {
            // A query saved when user was recruiter, now user is candidate
            SavedSearchQuery candidateQuery = SavedSearchQuery.builder()
                    .id(1L)
                    .queryId("cand-qry")
                    .name("Restricted Talent Query")
                    .domain("CANDIDATE")
                    .ownerUserId(201L)
                    .tenantId(1000L)
                    .queryDefinitionJson("{\"combinator\":\"AND\",\"conditions\":[{\"field\":\"skills\",\"operator\":\"CONTAINS\",\"value\":\"Java\"}]}")
                    .compiledBooleanQuery("skills:Java")
                    .schemaVersion(1)
                    .visibility("PRIVATE")
                    .build();

            when(savedSearchQueryRepository.findByQueryId("cand-qry")).thenReturn(Optional.of(candidateQuery));
            when(authorizationService.isRecruiterOrAdmin(memberPrincipal)).thenReturn(false);

            assertThatThrownBy(() -> savedSearchQueryService.executeSavedQueryAsGlobal(memberPrincipal, "cand-qry", 0, 20, "relevance"))
                    .isInstanceOf(QueryBuilderValidationException.class)
                    .hasMessageContaining("Access restricted: field 'skills' requires recruiter or administrator authorization");
        }
    }
}

