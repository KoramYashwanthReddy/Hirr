package com.hyrrapp.search.dynamicfilter;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.FacetResponse;
import com.hyrrapp.search.dto.GlobalSearchResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.service.SearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Production implementation of {@link DynamicFilterService} (Module 65).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultDynamicFilterService implements DynamicFilterService {

    private final DynamicFilterMetadataRegistry metadataRegistry;
    private final DynamicFilterCompositionEngine compositionEngine;
    private final SearchService searchService;

    @Override
    public List<DynamicFilterDefinitionDto> getFilterDefinitions(SearchEntityType domain, SearchPrincipal principal) {
        SearchEntityType effectiveDomain = domain != null ? domain : SearchEntityType.JOB;
        return metadataRegistry.getDefinitions(effectiveDomain, principal);
    }

    @Override
    public DynamicFilterPreviewDto validate(DynamicFilterRequest request, SearchPrincipal principal) {
        return compositionEngine.validateAndPreview(request, principal);
    }

    @Override
    public DynamicFilterPreviewDto preview(DynamicFilterRequest request, SearchPrincipal principal) {
        return compositionEngine.validateAndPreview(request, principal);
    }

    @Override
    public GlobalSearchResponse execute(DynamicFilterRequest request, SearchPrincipal principal) {
        DynamicFilterPreviewDto preview = compositionEngine.validateAndPreview(request, principal);
        if (!preview.isValid()) {
            throw new IllegalArgumentException("Dynamic filter validation failed: " +
                    String.join("; ", preview.getValidationMessages()));
        }

        String finalQuery = compositionEngine.composeFinalQuery(
                request.getRawQuery(),
                preview.getCompiledBooleanFilter()
        );

        SearchEntityType domain = request.getDomain();
        String cat = null;
        if (domain != null) {
            cat = switch (domain) {
                case JOB -> "JOBS";
                case COMPANY -> "COMPANIES";
                case CANDIDATE -> "CANDIDATES";
                case DOCUMENT -> "DOCUMENTS";
                default -> "ALL";
            };
        }

        int page = request.getPage() != null ? request.getPage() : 0;
        int size = request.getSize() != null ? request.getSize() : 20;
        String sort = request.getSort() != null ? request.getSort() : "relevance";

        log.debug("Executing dynamic filter search: domain={}, finalQuery={}, page={}, size={}",
                domain, finalQuery, page, size);

        return searchService.searchGlobal(
                finalQuery,
                cat,
                null, // location already encoded in compiled Boolean expression if filtered
                null, // workMode
                null, // employmentType
                null, // experienceLevel
                null, // salaryMin
                null, // salaryMax
                null, // skills
                null, // company
                page,
                size,
                sort,
                principal
        );
    }

    @Override
    public List<DynamicFacetResultDto> getFacets(DynamicFilterRequest request, SearchPrincipal principal) {
        Long companyId = (principal != null) ? principal.getCompanyId() : null;
        FacetResponse facetResponse = searchService.getFacets(companyId);

        List<DynamicFacetResultDto> result = new ArrayList<>();
        if (facetResponse == null) {
            return result;
        }

        SearchEntityType domain = request != null ? request.getDomain() : null;

        if (domain == null || domain == SearchEntityType.JOB) {
            if (facetResponse.getWorkModes() != null && !facetResponse.getWorkModes().isEmpty()) {
                result.add(DynamicFacetResultDto.builder()
                        .field("workMode")
                        .displayName("Work Mode")
                        .buckets(facetResponse.getWorkModes())
                        .build());
            }
            if (facetResponse.getEmploymentTypes() != null && !facetResponse.getEmploymentTypes().isEmpty()) {
                result.add(DynamicFacetResultDto.builder()
                        .field("employmentType")
                        .displayName("Employment Type")
                        .buckets(facetResponse.getEmploymentTypes())
                        .build());
            }
            if (facetResponse.getExperienceLevels() != null && !facetResponse.getExperienceLevels().isEmpty()) {
                result.add(DynamicFacetResultDto.builder()
                        .field("experienceLevel")
                        .displayName("Experience Level")
                        .buckets(facetResponse.getExperienceLevels())
                        .build());
            }
            if (facetResponse.getLocations() != null && !facetResponse.getLocations().isEmpty()) {
                result.add(DynamicFacetResultDto.builder()
                        .field("location")
                        .displayName("Location")
                        .buckets(facetResponse.getLocations())
                        .build());
            }
            if (facetResponse.getDepartments() != null && !facetResponse.getDepartments().isEmpty()) {
                result.add(DynamicFacetResultDto.builder()
                        .field("department")
                        .displayName("Department")
                        .buckets(facetResponse.getDepartments())
                        .build());
            }
            if (facetResponse.getCompanies() != null && !facetResponse.getCompanies().isEmpty()) {
                result.add(DynamicFacetResultDto.builder()
                        .field("company")
                        .displayName("Company")
                        .buckets(facetResponse.getCompanies())
                        .build());
            }
        } else if (domain == SearchEntityType.COMPANY) {
            if (facetResponse.getIndustries() != null && !facetResponse.getIndustries().isEmpty()) {
                result.add(DynamicFacetResultDto.builder()
                        .field("industry")
                        .displayName("Industry")
                        .buckets(facetResponse.getIndustries())
                        .build());
            }
            if (facetResponse.getLocations() != null && !facetResponse.getLocations().isEmpty()) {
                result.add(DynamicFacetResultDto.builder()
                        .field("location")
                        .displayName("Location")
                        .buckets(facetResponse.getLocations())
                        .build());
            }
        } else if (domain == SearchEntityType.CANDIDATE) {
            if (facetResponse.getLocations() != null && !facetResponse.getLocations().isEmpty()) {
                result.add(DynamicFacetResultDto.builder()
                        .field("location")
                        .displayName("Location")
                        .buckets(facetResponse.getLocations())
                        .build());
            }
            if (facetResponse.getExperienceLevels() != null && !facetResponse.getExperienceLevels().isEmpty()) {
                result.add(DynamicFacetResultDto.builder()
                        .field("experienceLevel")
                        .displayName("Experience Level")
                        .buckets(facetResponse.getExperienceLevels())
                        .build());
            }
        }

        return result;
    }
}
