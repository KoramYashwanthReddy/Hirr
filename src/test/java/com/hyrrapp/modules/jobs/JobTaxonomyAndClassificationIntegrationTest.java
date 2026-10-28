package com.hyrrapp.modules.jobs;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.service.impl.JobManagementServiceImpl;
import com.hyrrapp.modules.jobs.taxonomy.controller.AdminTaxonomyController;
import com.hyrrapp.modules.jobs.taxonomy.controller.ReferenceDataController;
import com.hyrrapp.modules.jobs.taxonomy.dto.*;
import com.hyrrapp.modules.jobs.taxonomy.entity.JobCategoryEntity;
import com.hyrrapp.modules.jobs.taxonomy.entity.LocationReference;
import com.hyrrapp.modules.jobs.taxonomy.entity.SkillAlias;
import com.hyrrapp.modules.jobs.taxonomy.enums.*;
import com.hyrrapp.modules.jobs.taxonomy.repository.JobCategoryRepository;
import com.hyrrapp.modules.jobs.taxonomy.repository.LocationReferenceRepository;
import com.hyrrapp.modules.jobs.taxonomy.repository.SkillAliasRepository;
import com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService;
import com.hyrrapp.modules.jobs.taxonomy.service.TaxonomyValidationService;
import com.hyrrapp.modules.jobs.taxonomy.service.impl.JobTaxonomyServiceImpl;
import com.hyrrapp.modules.jobs.taxonomy.service.impl.TaxonomyValidationServiceImpl;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.specification.JobSearchSpecification;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.repository.SkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.security.Principal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 20: Job Categories, Skills Taxonomy, Location & Employment Classification Suite")
public class JobTaxonomyAndClassificationIntegrationTest {

    @Mock
    private JobCategoryRepository categoryRepository;

    @Mock
    private SkillRepository skillRepository;

    @Mock
    private SkillAliasRepository aliasRepository;

    @Mock
    private LocationReferenceRepository locationRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider;

    @Mock
    private ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    private JobTaxonomyServiceImpl taxonomyService;
    private TaxonomyValidationServiceImpl validationService;
    private ReferenceDataController referenceDataController;
    private AdminTaxonomyController adminTaxonomyController;
    private JobManagementServiceImpl jobManagementService;

    @BeforeEach
    void setUp() {
        when(auditLogServiceProvider.getIfAvailable()).thenReturn(auditLogService);
        when(cacheInvalidationServiceProvider.getIfAvailable()).thenReturn(cacheInvalidationService);

        taxonomyService = new JobTaxonomyServiceImpl(
                categoryRepository,
                skillRepository,
                aliasRepository,
                locationRepository,
                cacheInvalidationServiceProvider,
                auditLogServiceProvider
        );

        validationService = new TaxonomyValidationServiceImpl(
                categoryRepository,
                locationRepository,
                taxonomyService
        );

        referenceDataController = new ReferenceDataController(taxonomyService);
        adminTaxonomyController = new AdminTaxonomyController(taxonomyService);

        jobManagementService = new JobManagementServiceImpl(
                jobPostingRepository,
                companyRepository,
                null,
                null,
                null,
                null,
                null,
                cacheInvalidationServiceProvider,
                auditLogServiceProvider,
                null
        );
        jobManagementService.setTaxonomyValidationService(validationService);
    }

    // =========================================================================
    // SECTION A: HIERARCHICAL JOB CATEGORIES
    // =========================================================================
    @Nested
    @DisplayName("Category Hierarchy, Slug Generation & Cycle Prevention")
    class CategoryHierarchyTests {

        @Test
        @DisplayName("Should create root category with generated slug and active status")
        void testCreateRootCategory() {
            CategoryCreateUpdateRequest req = CategoryCreateUpdateRequest.builder()
                    .name("Software Engineering")
                    .description("Core engineering roles")
                    .displayOrder(1)
                    .build();

            when(categoryRepository.existsBySlug("software-engineering")).thenReturn(false);
            when(categoryRepository.save(any(JobCategoryEntity.class))).thenAnswer(inv -> {
                JobCategoryEntity c = inv.getArgument(0);
                c.setId(10L);
                return c;
            });

            JobCategoryDto dto = taxonomyService.createCategory(req, "admin@hyrrapp.com");

            assertThat(dto).isNotNull();
            assertThat(dto.getId()).isEqualTo(10L);
            assertThat(dto.getName()).isEqualTo("Software Engineering");
            assertThat(dto.getSlug()).isEqualTo("software-engineering");
            assertThat(dto.getIsActive()).isTrue();
            verify(categoryRepository).save(any(JobCategoryEntity.class));
            verify(cacheInvalidationService, atLeastOnce()).clearSpringCache(anyString());
        }

        @Test
        @DisplayName("Should create subcategory linked to parent category")
        void testCreateSubCategory() {
            JobCategoryEntity parent = JobCategoryEntity.builder()
                    .id(1L)
                    .name("Software Engineering")
                    .slug("software-engineering")
                    .isActive(true)
                    .build();
            when(categoryRepository.findById(1L)).thenReturn(Optional.of(parent));

            CategoryCreateUpdateRequest req = CategoryCreateUpdateRequest.builder()
                    .name("Backend Development")
                    .parentId(1L)
                    .displayOrder(2)
                    .build();

            when(categoryRepository.existsBySlug("backend-development")).thenReturn(false);
            when(categoryRepository.save(any(JobCategoryEntity.class))).thenAnswer(inv -> {
                JobCategoryEntity c = inv.getArgument(0);
                c.setId(20L);
                return c;
            });

            JobCategoryDto dto = taxonomyService.createCategory(req, "admin@hyrrapp.com");

            assertThat(dto).isNotNull();
            assertThat(dto.getId()).isEqualTo(20L);
            assertThat(dto.getParentId()).isEqualTo(1L);
            assertThat(dto.getSlug()).isEqualTo("backend-development");
        }

        @Test
        @DisplayName("Should reject self-parenting (circular hierarchy prevention)")
        void testRejectSelfParenting() {
            JobCategoryEntity existing = JobCategoryEntity.builder()
                    .id(5L)
                    .name("Cloud Architecture")
                    .slug("cloud-architecture")
                    .isActive(true)
                    .build();
            when(categoryRepository.findById(5L)).thenReturn(Optional.of(existing));

            CategoryCreateUpdateRequest req = CategoryCreateUpdateRequest.builder()
                    .name("Cloud Architecture")
                    .parentId(5L)
                    .build();

            assertThatThrownBy(() -> taxonomyService.updateCategory(5L, req, "admin@hyrrapp.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("cannot be its own parent");
        }

        @Test
        @DisplayName("Should reject indirect circular loop in hierarchy (A -> B -> A)")
        void testRejectIndirectCircularLoop() {
            JobCategoryEntity catA = JobCategoryEntity.builder().id(1L).name("Category A").slug("cat-a").isActive(true).build();
            JobCategoryEntity catB = JobCategoryEntity.builder().id(2L).name("Category B").slug("cat-b").parentId(1L).isActive(true).build();

            when(categoryRepository.findById(1L)).thenReturn(Optional.of(catA));
            when(categoryRepository.findById(2L)).thenReturn(Optional.of(catB));

            CategoryCreateUpdateRequest req = CategoryCreateUpdateRequest.builder()
                    .name("Category A")
                    .parentId(2L)
                    .build();

            assertThatThrownBy(() -> taxonomyService.updateCategory(1L, req, "admin@hyrrapp.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Circular hierarchy loop detected");
        }

        @Test
        @DisplayName("Should safely deactivate category while preserving existing job references")
        void testSafeCategoryDeactivation() {
            JobCategoryEntity cat = JobCategoryEntity.builder()
                    .id(8L)
                    .name("Legacy Web 1.0")
                    .slug("legacy-web-1-0")
                    .isActive(true)
                    .build();
            when(categoryRepository.findById(8L)).thenReturn(Optional.of(cat));
            when(categoryRepository.save(any(JobCategoryEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            taxonomyService.setCategoryActive(8L, false, "admin@hyrrapp.com");

            // Verify validation service rejects assignment to new jobs when inactive
            assertThatThrownBy(() -> validationService.validateCategoryId(8L, true))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("is inactive and cannot be assigned to new jobs");

            // But reading for existing jobs (checkActive = false) succeeds
            JobCategoryEntity readForExisting = validationService.validateCategoryId(8L, false);
            assertThat(readForExisting).isNotNull();
            assertThat(readForExisting.getId()).isEqualTo(8L);
        }
    }

    // =========================================================================
    // SECTION B: CENTRALIZED SKILLS TAXONOMY & ALIAS RESOLUTION
    // =========================================================================
    @Nested
    @DisplayName("Skills Taxonomy, Search & Alias Resolution")
    class SkillTaxonomyTests {

        @Test
        @DisplayName("Should search canonical skills with case-insensitivity and whitespace normalization")
        void testCanonicalSkillLookup() {
            Skill k8s = Skill.builder().id(101L).name("Kubernetes").searchKey("kubernetes").isActive(true).build();
            when(skillRepository.searchActiveSkills("kubernetes")).thenReturn(List.of(k8s));
            when(aliasRepository.searchAliases("kubernetes")).thenReturn(Collections.emptyList());

            List<SkillSearchResultDto> results = taxonomyService.searchSkills("   kUbErNeTeS   ", 10);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).getName()).isEqualTo("Kubernetes");
            assertThat(results.get(0).getIsAliasMatch()).isFalse();
        }

        @Test
        @DisplayName("Should resolve known skill aliases to canonical skills")
        void testSkillAliasResolution() {
            Skill canonical = Skill.builder().id(101L).name("Kubernetes").searchKey("kubernetes").isActive(true).build();
            SkillAlias alias = SkillAlias.builder().id(1L).alias("k8s").normalizedAlias("k8s").skillId(101L).build();

            when(skillRepository.findByNameIgnoreCase("k8s")).thenReturn(Optional.empty());
            when(aliasRepository.findByNormalizedAlias("k8s")).thenReturn(Optional.of(alias));
            when(skillRepository.findById(101L)).thenReturn(Optional.of(canonical));

            String resolved = taxonomyService.resolveSkillAlias("  k8s  ");

            assertThat(resolved).isEqualTo("Kubernetes");
        }

        @Test
        @DisplayName("Should normalize and canonicalize skills list and comma-separated string")
        void testNormalizeAndCanonicalizeSkillsList() {
            Skill k8s = Skill.builder().id(101L).name("Kubernetes").searchKey("kubernetes").isActive(true).build();
            Skill pg = Skill.builder().id(102L).name("PostgreSQL").searchKey("postgresql").isActive(true).build();

            when(aliasRepository.findByNormalizedAlias("k8s")).thenReturn(Optional.of(SkillAlias.builder().alias("k8s").skillId(101L).build()));
            when(aliasRepository.findByNormalizedAlias("postgres")).thenReturn(Optional.of(SkillAlias.builder().alias("postgres").skillId(102L).build()));
            when(skillRepository.findById(101L)).thenReturn(Optional.of(k8s));
            when(skillRepository.findById(102L)).thenReturn(Optional.of(pg));
            when(skillRepository.findByNameIgnoreCase("Java 21")).thenReturn(Optional.of(Skill.builder().name("Java 21").build()));

            String canonicalString = validationService.normalizeAndCanonicalizeSkills("k8s, postgres; Java 21, k8s");

            assertThat(canonicalString).contains("Kubernetes");
            assertThat(canonicalString).contains("PostgreSQL");
            assertThat(canonicalString).contains("Java 21");
            // k8s duplicate was merged
            assertThat(canonicalString.indexOf("Kubernetes")).isEqualTo(canonicalString.lastIndexOf("Kubernetes"));
        }

        @Test
        @DisplayName("Should reject ambiguous or duplicate canonical skill creation")
        void testPreventDuplicateCanonicalSkill() {
            when(skillRepository.existsByNameIgnoreCase("Python")).thenReturn(true);
            when(skillRepository.findByNameIgnoreCase("Python")).thenReturn(Optional.of(Skill.builder().name("Python").build()));

            SkillCreateUpdateRequest req = SkillCreateUpdateRequest.builder()
                    .name("Python")
                    .build();

            assertThatThrownBy(() -> taxonomyService.createSkill(req, "admin@hyrrapp.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("already exists");
        }
    }

    // =========================================================================
    // SECTION C: STRUCTURED LOCATION REFERENCES
    // =========================================================================
    @Nested
    @DisplayName("Location Reference Data & Hierarchy")
    class LocationReferenceTests {

        @Test
        @DisplayName("Should retrieve location hierarchy and validate location relationships")
        void testLocationHierarchy() {
            LocationReference india = LocationReference.builder().id(1L).name("India").code("IN").type(LocationType.COUNTRY).isActive(true).build();
            LocationReference karnataka = LocationReference.builder().id(2L).name("Karnataka").code("KA").parentId(1L).type(LocationType.STATE).isActive(true).build();
            LocationReference bengaluru = LocationReference.builder().id(3L).name("Bengaluru").parentId(2L).type(LocationType.CITY).isActive(true).build();

            when(locationRepository.findByTypeAndIsActiveTrueOrderByDisplayOrderAscNameAsc(LocationType.COUNTRY)).thenReturn(List.of(india));
            when(locationRepository.findByParentIdAndIsActiveTrueOrderByDisplayOrderAscNameAsc(1L)).thenReturn(List.of(karnataka));
            when(locationRepository.findByParentIdAndIsActiveTrueOrderByDisplayOrderAscNameAsc(2L)).thenReturn(List.of(bengaluru));

            List<LocationReferenceDto> hierarchy = taxonomyService.getLocationHierarchy(true);

            assertThat(hierarchy).hasSize(1);
            assertThat(hierarchy.get(0).getName()).isEqualTo("India");
            assertThat(hierarchy.get(0).getChildren()).hasSize(1);
            assertThat(hierarchy.get(0).getChildren().get(0).getName()).isEqualTo("Karnataka");
            assertThat(hierarchy.get(0).getChildren().get(0).getChildren().get(0).getName()).isEqualTo("Bengaluru");
        }

        @Test
        @DisplayName("Should validate active location and reject inactive location")
        void testLocationValidation() {
            LocationReference activeLoc = LocationReference.builder().id(5L).name("Hyderabad").isActive(true).build();
            LocationReference inactiveLoc = LocationReference.builder().id(6L).name("Old Campus").isActive(false).build();

            when(locationRepository.findById(5L)).thenReturn(Optional.of(activeLoc));
            when(locationRepository.findById(6L)).thenReturn(Optional.of(inactiveLoc));

            LocationReference valid = validationService.validateLocationId(5L);
            assertThat(valid).isNotNull();
            assertThat(valid.getName()).isEqualTo("Hyderabad");

            assertThatThrownBy(() -> validationService.validateLocationId(6L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("is inactive");
        }
    }

    // =========================================================================
    // SECTION D: STANDARDIZED EMPLOYMENT & WORKPLACE CLASSIFICATION
    // =========================================================================
    @Nested
    @DisplayName("Employment Type & Workplace Arrangement Enums")
    class ClassificationEnumTests {

        @Test
        @DisplayName("Should normalize employment types and workplace arrangements")
        void testEnumClassificationNormalizer() {
            assertThat(EmploymentTypeClassification.fromString("full-time")).isEqualTo(EmploymentTypeClassification.FULL_TIME);
            assertThat(EmploymentTypeClassification.fromString("FULL_TIME")).isEqualTo(EmploymentTypeClassification.FULL_TIME);
            assertThat(EmploymentTypeClassification.fromString("Part-time")).isEqualTo(EmploymentTypeClassification.PART_TIME);
            assertThat(EmploymentTypeClassification.fromString("contract")).isEqualTo(EmploymentTypeClassification.CONTRACT);
            assertThat(EmploymentTypeClassification.fromString("internship")).isEqualTo(EmploymentTypeClassification.INTERNSHIP);
            assertThat(EmploymentTypeClassification.fromString("freelance")).isEqualTo(EmploymentTypeClassification.FREELANCE);

            assertThat(WorkplaceArrangementClassification.fromString("on-site")).isEqualTo(WorkplaceArrangementClassification.ON_SITE);
            assertThat(WorkplaceArrangementClassification.fromString("ONSITE")).isEqualTo(WorkplaceArrangementClassification.ON_SITE);
            assertThat(WorkplaceArrangementClassification.fromString("Hybrid")).isEqualTo(WorkplaceArrangementClassification.HYBRID);
            assertThat(WorkplaceArrangementClassification.fromString("remote")).isEqualTo(WorkplaceArrangementClassification.REMOTE);
        }

        @Test
        @DisplayName("Should reject invalid employment type or workplace arrangement")
        void testRejectInvalidEnums() {
            assertThatThrownBy(() -> validationService.validateEmploymentType("invalid_type"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Invalid employment type");

            assertThatThrownBy(() -> validationService.validateWorkMode("invalid_mode"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Invalid work mode");
        }
    }

    // =========================================================================
    // SECTION E: REFERENCE DATA BUNDLE API
    // =========================================================================
    @Nested
    @DisplayName("Public Reference Data Bundle & Autocomplete Endpoints")
    class ReferenceDataBundleTests {

        @Test
        @DisplayName("Should return full reference data bundle in single round-trip")
        void testGetBundle() {
            JobCategoryEntity cat = JobCategoryEntity.builder().id(1L).name("Engineering").slug("engineering").isActive(true).build();
            when(categoryRepository.findByParentIdIsNullAndIsActiveTrueOrderByDisplayOrderAscNameAsc()).thenReturn(List.of(cat));
            when(locationRepository.findByTypeAndIsActiveTrueOrderByDisplayOrderAscNameAsc(LocationType.COUNTRY)).thenReturn(Collections.emptyList());

            ResponseEntity<ApiResponse<ReferenceDataBundleDto>> response = referenceDataController.getReferenceBundle();

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            ReferenceDataBundleDto bundle = response.getBody().getData();
            assertThat(bundle).isNotNull();
            assertThat(bundle.getCategories()).hasSize(1);
            assertThat(bundle.getEmploymentTypes()).isNotEmpty();
            assertThat(bundle.getWorkplaceArrangements()).isNotEmpty();
            assertThat(bundle.getExperienceLevels()).isNotEmpty();
            assertThat(bundle.getEducationLevels()).isNotEmpty();
        }
    }

    // =========================================================================
    // SECTION F: TAXONOMY ADMINISTRATION & RBAC
    // =========================================================================
    @Nested
    @DisplayName("Admin Taxonomy Management & Security Boundary")
    class AdminTaxonomySecurityTests {

        @Test
        @DisplayName("Should allow Super Admin to create new reference category")
        void testSuperAdminCanCreateCategory() {
            CategoryCreateUpdateRequest req = CategoryCreateUpdateRequest.builder()
                    .name("Data Science & AI")
                    .build();

            when(categoryRepository.existsBySlug("data-science-ai")).thenReturn(false);
            when(categoryRepository.save(any(JobCategoryEntity.class))).thenAnswer(inv -> {
                JobCategoryEntity c = inv.getArgument(0);
                c.setId(44L);
                return c;
            });

            Principal principal = () -> "superadmin@hyrrapp.com";
            ResponseEntity<ApiResponse<JobCategoryDto>> response = adminTaxonomyController.createCategory(req, principal);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody().getData().getName()).isEqualTo("Data Science & AI");
            verify(categoryRepository).save(any(JobCategoryEntity.class));
        }
    }

    // =========================================================================
    // SECTION G: JOB DISCOVERY & SEARCH FILTER INTEGRATION
    // =========================================================================
    @Nested
    @DisplayName("Search Criteria & Specification Integration")
    class SearchIntegrationTests {

        @Test
        @DisplayName("Should build JPA criteria specification with categoryId and locationId predicates")
        void testJobSearchSpecificationWithTaxonomy() {
            JobSearchCriteria criteria = JobSearchCriteria.builder()
                    .categoryId(10L)
                    .locationId(5L)
                    .query("Senior Engineer")
                    .build();

            Specification<JobPosting> spec = JobSearchSpecification.build(criteria);
            assertThat(spec).isNotNull();
        }
    }
}
