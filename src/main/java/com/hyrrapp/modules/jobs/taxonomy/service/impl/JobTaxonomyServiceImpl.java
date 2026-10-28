package com.hyrrapp.modules.jobs.taxonomy.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.jobs.taxonomy.dto.*;
import com.hyrrapp.modules.jobs.taxonomy.entity.JobCategoryEntity;
import com.hyrrapp.modules.jobs.taxonomy.entity.LocationReference;
import com.hyrrapp.modules.jobs.taxonomy.entity.SkillAlias;
import com.hyrrapp.modules.jobs.taxonomy.enums.*;
import com.hyrrapp.modules.jobs.taxonomy.repository.JobCategoryRepository;
import com.hyrrapp.modules.jobs.taxonomy.repository.LocationReferenceRepository;
import com.hyrrapp.modules.jobs.taxonomy.repository.SkillAliasRepository;
import com.hyrrapp.modules.jobs.taxonomy.service.JobTaxonomyService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobTaxonomyServiceImpl implements JobTaxonomyService {

    private final JobCategoryRepository categoryRepository;
    private final SkillRepository skillRepository;
    private final SkillAliasRepository skillAliasRepository;
    private final LocationReferenceRepository locationReferenceRepository;

    private final ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;
    private final ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider;

    // =========================================================================
    // 1. CATEGORY TAXONOMY
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<JobCategoryDto> getCategoryHierarchy(boolean activeOnly) {
        List<JobCategoryEntity> roots = activeOnly
                ? categoryRepository.findByParentIdIsNullAndIsActiveTrueOrderByDisplayOrderAscNameAsc()
                : categoryRepository.findByParentIdIsNullOrderByDisplayOrderAscNameAsc();

        return roots.stream()
                .map(root -> mapToHierarchyDto(root, activeOnly))
                .collect(Collectors.toList());
    }

    private JobCategoryDto mapToHierarchyDto(JobCategoryEntity entity, boolean activeOnly) {
        JobCategoryDto dto = mapCategoryToDto(entity);
        List<JobCategoryEntity> children = activeOnly
                ? categoryRepository.findByParentIdAndIsActiveTrueOrderByDisplayOrderAscNameAsc(entity.getId())
                : categoryRepository.findByParentIdOrderByDisplayOrderAscNameAsc(entity.getId());

        dto.setChildren(children.stream()
                .map(child -> mapToHierarchyDto(child, activeOnly))
                .collect(Collectors.toList()));
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobCategoryDto> getAllCategories(boolean activeOnly) {
        List<JobCategoryEntity> list = activeOnly
                ? categoryRepository.findByIsActiveTrueOrderByDisplayOrderAscNameAsc()
                : categoryRepository.findAll();
        return list.stream().map(this::mapCategoryToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public JobCategoryDto getCategoryById(Long id) {
        JobCategoryEntity entity = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job category not found with id: " + id));
        return mapCategoryToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public JobCategoryDto getCategoryBySlug(String slug) {
        JobCategoryEntity entity = categoryRepository.findBySlug(slug)
                .orElseThrow(() -> new ResourceNotFoundException("Job category not found with slug: " + slug));
        return mapCategoryToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobCategoryDto> searchCategories(String query, boolean activeOnly) {
        if (query == null || query.trim().isBlank()) {
            return getAllCategories(activeOnly);
        }
        String q = query.trim();
        List<JobCategoryEntity> results = activeOnly
                ? categoryRepository.searchActiveCategories(q)
                : categoryRepository.searchCategories(q);
        return results.stream().map(this::mapCategoryToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public JobCategoryDto createCategory(CategoryCreateUpdateRequest request, String actor) {
        if (request == null || request.getName() == null || request.getName().trim().isBlank()) {
            throw new BadRequestException("Category name is required");
        }
        String name = request.getName().trim();
        String slug = request.getSlug() != null && !request.getSlug().trim().isBlank()
                ? toSlug(request.getSlug())
                : toSlug(name);

        if (categoryRepository.existsBySlug(slug)) {
            throw new BadRequestException("Category slug already exists: " + slug);
        }

        if (request.getParentId() != null) {
            JobCategoryEntity parent = categoryRepository.findById(request.getParentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Parent category not found with id: " + request.getParentId()));
            if (!Boolean.TRUE.equals(parent.getIsActive())) {
                throw new BadRequestException("Parent category is inactive; cannot assign child category");
            }
        }

        JobCategoryEntity entity = JobCategoryEntity.builder()
                .name(name)
                .slug(slug)
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .parentId(request.getParentId())
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .displayOrder(request.getDisplayOrder() != null ? request.getDisplayOrder() : 0)
                .build();

        JobCategoryEntity saved = categoryRepository.save(entity);
        logAudit(actor, "TAXONOMY_CATEGORY_CREATE", "Created job category " + saved.getName() + " (" + saved.getSlug() + ")");
        evictTaxonomyCache();
        return mapCategoryToDto(saved);
    }

    @Override
    @Transactional
    public JobCategoryDto updateCategory(Long id, CategoryCreateUpdateRequest request, String actor) {
        JobCategoryEntity entity = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job category not found with id: " + id));

        if (request.getName() != null && !request.getName().trim().isBlank()) {
            entity.setName(request.getName().trim());
        }

        if (request.getSlug() != null && !request.getSlug().trim().isBlank()) {
            String newSlug = toSlug(request.getSlug());
            if (!newSlug.equalsIgnoreCase(entity.getSlug()) && categoryRepository.existsBySlug(newSlug)) {
                throw new BadRequestException("Category slug already exists: " + newSlug);
            }
            entity.setSlug(newSlug);
        }

        if (request.getParentId() != null) {
            validateNoCycle(id, request.getParentId());
            JobCategoryEntity parent = categoryRepository.findById(request.getParentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Parent category not found with id: " + request.getParentId()));
            if (!Boolean.TRUE.equals(parent.getIsActive())) {
                throw new BadRequestException("Parent category is inactive; cannot reparent to inactive node");
            }
            entity.setParentId(request.getParentId());
        } else if (Boolean.TRUE.equals(request.getParentId() == null && request.getName() != null && "ROOT".equalsIgnoreCase(request.getDescription()))) {
            entity.setParentId(null);
        }

        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription().trim());
        }
        if (request.getIsActive() != null) {
            entity.setIsActive(request.getIsActive());
        }
        if (request.getDisplayOrder() != null) {
            entity.setDisplayOrder(request.getDisplayOrder());
        }

        JobCategoryEntity saved = categoryRepository.save(entity);
        logAudit(actor, "TAXONOMY_CATEGORY_UPDATE", "Updated job category id: " + id + " (" + saved.getName() + ")");
        evictTaxonomyCache();
        return mapCategoryToDto(saved);
    }

    @Override
    @Transactional
    public void setCategoryActive(Long id, boolean active, String actor) {
        JobCategoryEntity entity = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job category not found with id: " + id));
        entity.setIsActive(active);
        categoryRepository.save(entity);
        logAudit(actor, active ? "TAXONOMY_CATEGORY_ACTIVATE" : "TAXONOMY_CATEGORY_DEACTIVATE",
                (active ? "Activated" : "Deactivated") + " job category id: " + id);
        evictTaxonomyCache();
    }

    private void validateNoCycle(Long categoryId, Long targetParentId) {
        if (categoryId.equals(targetParentId)) {
            throw new BadRequestException("Category cannot be its own parent");
        }
        Long currentParent = targetParentId;
        Set<Long> visited = new HashSet<>();
        visited.add(categoryId);

        while (currentParent != null) {
            if (visited.contains(currentParent)) {
                throw new BadRequestException("Circular hierarchy loop detected: parent-child relationship cycle in category hierarchy");
            }
            visited.add(currentParent);
            currentParent = categoryRepository.findById(currentParent)
                    .map(JobCategoryEntity::getParentId)
                    .orElse(null);
        }
    }

    private JobCategoryDto mapCategoryToDto(JobCategoryEntity entity) {
        return JobCategoryDto.builder()
                .id(entity.getId())
                .name(entity.getName())
                .slug(entity.getSlug())
                .description(entity.getDescription())
                .parentId(entity.getParentId())
                .isActive(entity.getIsActive())
                .displayOrder(entity.getDisplayOrder())
                .build();
    }

    // =========================================================================
    // 2. SKILLS TAXONOMY & ALIASES
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<SkillTaxonomyDto> getPopularSkills(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        return skillRepository.findTop50ByIsActiveTrueOrderByNameAsc().stream()
                .limit(safeLimit)
                .map(this::mapSkillToTaxonomyDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SkillSearchResultDto> searchSkills(String query, int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 50);
        if (query == null || query.trim().isBlank()) {
            return skillRepository.findTop50ByIsActiveTrueOrderByNameAsc().stream()
                    .limit(safeLimit)
                    .map(s -> SkillSearchResultDto.builder()
                            .id(s.getId())
                            .name(s.getName())
                            .canonicalName(s.getName())
                            .category(s.getCategory())
                            .isAliasMatch(false)
                            .build())
                    .collect(Collectors.toList());
        }

        String rawQuery = query.trim();
        String normQuery = rawQuery.toLowerCase().replaceAll("\\s+", " ");

        Map<Long, SkillSearchResultDto> resultMap = new LinkedHashMap<>();

        // 1. Direct canonical skills match
        List<Skill> matchedSkills = skillRepository.searchActiveSkills(normQuery);
        for (Skill s : matchedSkills) {
            resultMap.put(s.getId(), SkillSearchResultDto.builder()
                    .id(s.getId())
                    .name(s.getName())
                    .canonicalName(s.getName())
                    .category(s.getCategory())
                    .isAliasMatch(false)
                    .build());
            if (resultMap.size() >= safeLimit) break;
        }

        // 2. Skill aliases match
        if (resultMap.size() < safeLimit) {
            List<SkillAlias> matchedAliases = skillAliasRepository.searchAliases(normQuery);
            for (SkillAlias alias : matchedAliases) {
                if (!resultMap.containsKey(alias.getSkillId())) {
                    skillRepository.findById(alias.getSkillId())
                            .filter(s -> Boolean.TRUE.equals(s.getIsActive()))
                            .ifPresent(s -> resultMap.put(s.getId(), SkillSearchResultDto.builder()
                                    .id(s.getId())
                                    .name(s.getName())
                                    .canonicalName(s.getName())
                                    .category(s.getCategory())
                                    .matchedAlias(alias.getAlias())
                                    .isAliasMatch(true)
                                    .build()));
                }
                if (resultMap.size() >= safeLimit) break;
            }
        }

        return new ArrayList<>(resultMap.values());
    }

    @Override
    @Transactional(readOnly = true)
    public String resolveSkillAlias(String text) {
        if (text == null || text.trim().isBlank()) {
            return text;
        }
        String norm = text.trim().toLowerCase().replaceAll("\\s+", " ");

        // Check if it already matches a canonical skill
        Optional<Skill> directSkill = skillRepository.findByNameIgnoreCase(text.trim());
        if (directSkill.isPresent()) {
            return directSkill.get().getName();
        }

        // Check if an alias exists
        Optional<SkillAlias> alias = skillAliasRepository.findByNormalizedAlias(norm);
        if (alias.isPresent()) {
            return skillRepository.findById(alias.get().getSkillId())
                    .map(Skill::getName)
                    .orElse(text.trim());
        }

        return text.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public SkillTaxonomyDto getSkillById(Long id) {
        Skill skill = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with id: " + id));
        return mapSkillToTaxonomyDto(skill);
    }

    @Override
    @Transactional
    public SkillTaxonomyDto createSkill(SkillCreateUpdateRequest request, String actor) {
        if (request == null || request.getName() == null || request.getName().trim().isBlank()) {
            throw new BadRequestException("Skill name is required");
        }
        String name = request.getName().trim();
        String searchKey = name.toLowerCase().replaceAll("\\s+", " ");

        if (skillRepository.existsByNameIgnoreCase(name) || skillRepository.findByNameIgnoreCase(name).isPresent()) {
            throw new BadRequestException("Skill already exists with name: " + name);
        }

        Long catId = request.getCategoryId();
        String catName = request.getCategory();
        if (catId != null) {
            JobCategoryEntity cat = categoryRepository.findById(catId)
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + catId));
            catName = cat.getName();
        }

        Skill skill = Skill.builder()
                .name(name)
                .searchKey(searchKey)
                .category(catName != null ? catName : "Software Engineering")
                .categoryId(catId)
                .description(request.getDescription())
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .build();

        Skill saved = skillRepository.save(skill);

        // Add aliases
        if (request.getAliases() != null && !request.getAliases().isEmpty()) {
            saveSkillAliases(saved.getId(), request.getAliases());
        }

        logAudit(actor, "TAXONOMY_SKILL_CREATE", "Created canonical skill " + saved.getName());
        evictTaxonomyCache();
        return mapSkillToTaxonomyDto(saved);
    }

    @Override
    @Transactional
    public SkillTaxonomyDto updateSkill(Long id, SkillCreateUpdateRequest request, String actor) {
        Skill skill = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with id: " + id));

        if (request.getName() != null && !request.getName().trim().isBlank()) {
            String newName = request.getName().trim();
            Optional<Skill> existing = skillRepository.findByNameIgnoreCase(newName);
            if (existing.isPresent() && !existing.get().getId().equals(id)) {
                throw new BadRequestException("Skill name already in use: " + newName);
            }
            skill.setName(newName);
            skill.setSearchKey(newName.toLowerCase().replaceAll("\\s+", " "));
        }

        if (request.getCategoryId() != null) {
            JobCategoryEntity cat = categoryRepository.findById(request.getCategoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found with id: " + request.getCategoryId()));
            skill.setCategoryId(cat.getId());
            skill.setCategory(cat.getName());
        } else if (request.getCategory() != null) {
            skill.setCategory(request.getCategory().trim());
        }

        if (request.getDescription() != null) {
            skill.setDescription(request.getDescription().trim());
        }
        if (request.getIsActive() != null) {
            skill.setIsActive(request.getIsActive());
        }

        Skill saved = skillRepository.save(skill);

        if (request.getAliases() != null) {
            skillAliasRepository.deleteBySkillId(id);
            saveSkillAliases(id, request.getAliases());
        }

        logAudit(actor, "TAXONOMY_SKILL_UPDATE", "Updated skill id: " + id + " (" + saved.getName() + ")");
        evictTaxonomyCache();
        return mapSkillToTaxonomyDto(saved);
    }

    @Override
    @Transactional
    public void setSkillActive(Long id, boolean active, String actor) {
        Skill skill = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with id: " + id));
        skill.setIsActive(active);
        skillRepository.save(skill);
        logAudit(actor, active ? "TAXONOMY_SKILL_ACTIVATE" : "TAXONOMY_SKILL_DEACTIVATE",
                (active ? "Activated" : "Deactivated") + " skill id: " + id);
        evictTaxonomyCache();
    }

    private void saveSkillAliases(Long skillId, List<String> aliases) {
        for (String a : aliases) {
            if (a == null || a.trim().isBlank()) continue;
            String clean = a.trim();
            String norm = clean.toLowerCase().replaceAll("\\s+", " ");

            Optional<SkillAlias> existing = skillAliasRepository.findByNormalizedAlias(norm);
            if (existing.isPresent()) {
                if (!existing.get().getSkillId().equals(skillId)) {
                    throw new BadRequestException("Skill alias '" + clean + "' is already assigned to another skill");
                }
                continue;
            }

            SkillAlias sa = SkillAlias.builder()
                    .skillId(skillId)
                    .alias(clean)
                    .normalizedAlias(norm)
                    .build();
            skillAliasRepository.save(sa);
        }
    }

    private SkillTaxonomyDto mapSkillToTaxonomyDto(Skill skill) {
        List<String> aliases = skillAliasRepository.findBySkillId(skill.getId()).stream()
                .map(SkillAlias::getAlias)
                .collect(Collectors.toList());

        String catName = skill.getCategory();
        if (skill.getCategoryId() != null) {
            catName = categoryRepository.findById(skill.getCategoryId())
                    .map(JobCategoryEntity::getName)
                    .orElse(catName);
        }

        return SkillTaxonomyDto.builder()
                .id(skill.getId())
                .name(skill.getName())
                .searchKey(skill.getSearchKey())
                .category(catName)
                .categoryId(skill.getCategoryId())
                .categoryName(catName)
                .isActive(skill.getIsActive())
                .description(skill.getDescription())
                .aliases(aliases)
                .build();
    }

    // =========================================================================
    // 3. LOCATION REFERENCE CATALOG
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<LocationReferenceDto> getLocationHierarchy(boolean activeOnly) {
        List<LocationReference> countries = activeOnly
                ? locationReferenceRepository.findByTypeAndIsActiveTrueOrderByDisplayOrderAscNameAsc(LocationType.COUNTRY)
                : locationReferenceRepository.findAll().stream().filter(l -> l.getType() == LocationType.COUNTRY).collect(Collectors.toList());

        return countries.stream()
                .map(c -> mapLocationHierarchy(c, activeOnly))
                .collect(Collectors.toList());
    }

    private LocationReferenceDto mapLocationHierarchy(LocationReference loc, boolean activeOnly) {
        LocationReferenceDto dto = mapLocationToDto(loc);
        List<LocationReference> children = activeOnly
                ? locationReferenceRepository.findByParentIdAndIsActiveTrueOrderByDisplayOrderAscNameAsc(loc.getId())
                : locationReferenceRepository.findAll().stream().filter(l -> loc.getId().equals(l.getParentId())).collect(Collectors.toList());

        dto.setChildren(children.stream()
                .map(ch -> mapLocationHierarchy(ch, activeOnly))
                .collect(Collectors.toList()));
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocationReferenceDto> getCountries(boolean activeOnly) {
        List<LocationReference> list = activeOnly
                ? locationReferenceRepository.findByTypeAndIsActiveTrueOrderByDisplayOrderAscNameAsc(LocationType.COUNTRY)
                : locationReferenceRepository.findAll().stream().filter(l -> l.getType() == LocationType.COUNTRY).collect(Collectors.toList());
        return list.stream().map(this::mapLocationToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocationReferenceDto> getStatesByCountry(String countryCode, boolean activeOnly) {
        List<LocationReference> list = activeOnly
                ? locationReferenceRepository.findByCountryCodeAndIsActiveTrueOrderByDisplayOrderAscNameAsc(countryCode.trim().toUpperCase())
                : locationReferenceRepository.findAll().stream().filter(l -> countryCode.equalsIgnoreCase(l.getCountryCode())).collect(Collectors.toList());
        return list.stream()
                .filter(l -> l.getType() == LocationType.STATE)
                .map(this::mapLocationToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocationReferenceDto> getCitiesByParent(Long parentId, boolean activeOnly) {
        List<LocationReference> list = activeOnly
                ? locationReferenceRepository.findByParentIdAndIsActiveTrueOrderByDisplayOrderAscNameAsc(parentId)
                : locationReferenceRepository.findAll().stream().filter(l -> parentId.equals(l.getParentId())).collect(Collectors.toList());
        return list.stream().map(this::mapLocationToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<LocationReferenceDto> searchLocations(String query, int limit, boolean activeOnly) {
        int safeLimit = Math.min(Math.max(limit, 1), 50);
        if (query == null || query.trim().isBlank()) {
            return locationReferenceRepository.findByTypeAndIsActiveTrueOrderByDisplayOrderAscNameAsc(LocationType.CITY).stream()
                    .limit(safeLimit)
                    .map(this::mapLocationToDto)
                    .collect(Collectors.toList());
        }
        String q = query.trim();
        List<LocationReference> list = activeOnly
                ? locationReferenceRepository.searchActiveLocations(q)
                : locationReferenceRepository.searchAllLocations(q);
        return list.stream().limit(safeLimit).map(this::mapLocationToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public LocationReferenceDto getLocationById(Long id) {
        LocationReference loc = locationReferenceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location reference not found with id: " + id));
        return mapLocationToDto(loc);
    }

    @Override
    @Transactional
    public LocationReferenceDto createLocation(LocationCreateUpdateRequest request, String actor) {
        if (request == null || request.getName() == null || request.getName().trim().isBlank()) {
            throw new BadRequestException("Location name is required");
        }
        String name = request.getName().trim();
        String norm = name.toLowerCase().replaceAll("\\s+", " ");

        if (request.getParentId() != null) {
            LocationReference parent = locationReferenceRepository.findById(request.getParentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Parent location not found with id: " + request.getParentId()));
            if (!Boolean.TRUE.equals(parent.getIsActive())) {
                throw new BadRequestException("Parent location is inactive");
            }
        }

        LocationReference loc = LocationReference.builder()
                .type(request.getType() != null ? request.getType() : LocationType.CITY)
                .code(request.getCode() != null ? request.getCode().trim().toUpperCase() : null)
                .name(name)
                .normalizedName(norm)
                .countryCode(request.getCountryCode() != null ? request.getCountryCode().trim().toUpperCase() : null)
                .parentId(request.getParentId())
                .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                .displayOrder(request.getDisplayOrder() != null ? request.getDisplayOrder() : 0)
                .build();

        LocationReference saved = locationReferenceRepository.save(loc);
        logAudit(actor, "TAXONOMY_LOCATION_CREATE", "Created location reference: " + saved.getName());
        evictTaxonomyCache();
        return mapLocationToDto(saved);
    }

    @Override
    @Transactional
    public LocationReferenceDto updateLocation(Long id, LocationCreateUpdateRequest request, String actor) {
        LocationReference loc = locationReferenceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location reference not found with id: " + id));

        if (request.getName() != null && !request.getName().trim().isBlank()) {
            loc.setName(request.getName().trim());
            loc.setNormalizedName(request.getName().trim().toLowerCase().replaceAll("\\s+", " "));
        }
        if (request.getType() != null) {
            loc.setType(request.getType());
        }
        if (request.getCode() != null) {
            loc.setCode(request.getCode().trim().toUpperCase());
        }
        if (request.getCountryCode() != null) {
            loc.setCountryCode(request.getCountryCode().trim().toUpperCase());
        }
        if (request.getParentId() != null) {
            if (request.getParentId().equals(id)) {
                throw new BadRequestException("Location cannot be its own parent");
            }
            loc.setParentId(request.getParentId());
        }
        if (request.getIsActive() != null) {
            loc.setIsActive(request.getIsActive());
        }
        if (request.getDisplayOrder() != null) {
            loc.setDisplayOrder(request.getDisplayOrder());
        }

        LocationReference saved = locationReferenceRepository.save(loc);
        logAudit(actor, "TAXONOMY_LOCATION_UPDATE", "Updated location reference id: " + id);
        evictTaxonomyCache();
        return mapLocationToDto(saved);
    }

    @Override
    @Transactional
    public void setLocationActive(Long id, boolean active, String actor) {
        LocationReference loc = locationReferenceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Location reference not found with id: " + id));
        loc.setIsActive(active);
        locationReferenceRepository.save(loc);
        logAudit(actor, active ? "TAXONOMY_LOCATION_ACTIVATE" : "TAXONOMY_LOCATION_DEACTIVATE",
                (active ? "Activated" : "Deactivated") + " location id: " + id);
        evictTaxonomyCache();
    }

    private LocationReferenceDto mapLocationToDto(LocationReference loc) {
        String parentName = null;
        if (loc.getParentId() != null) {
            parentName = locationReferenceRepository.findById(loc.getParentId())
                    .map(LocationReference::getName)
                    .orElse(null);
        }
        return LocationReferenceDto.builder()
                .id(loc.getId())
                .type(loc.getType())
                .code(loc.getCode())
                .name(loc.getName())
                .countryCode(loc.getCountryCode())
                .parentId(loc.getParentId())
                .parentName(parentName)
                .isActive(loc.getIsActive())
                .displayOrder(loc.getDisplayOrder())
                .build();
    }

    // =========================================================================
    // 4. CLASSIFICATIONS & REFERENCE BUNDLE
    // =========================================================================

    @Override
    public List<ClassificationOptionDto> getEmploymentTypes() {
        return Arrays.stream(EmploymentTypeClassification.values())
                .map(e -> ClassificationOptionDto.builder()
                        .code(e.name())
                        .name(e.getDisplayName())
                        .description(e.getDescription())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public List<ClassificationOptionDto> getWorkplaceArrangements() {
        return Arrays.stream(WorkplaceArrangementClassification.values())
                .map(w -> ClassificationOptionDto.builder()
                        .code(w.name())
                        .name(w.getDisplayName())
                        .description(w.getDescription())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public List<ClassificationOptionDto> getExperienceLevels() {
        return Arrays.stream(ExperienceLevelClassification.values())
                .map(exp -> ClassificationOptionDto.builder()
                        .code(exp.name())
                        .name(exp.getDisplayName())
                        .description(exp.getDescription())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public List<ClassificationOptionDto> getEducationLevels() {
        return Arrays.stream(EducationLevelClassification.values())
                .map(edu -> ClassificationOptionDto.builder()
                        .code(edu.name())
                        .name(edu.getDisplayName())
                        .description(edu.getDescription())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ReferenceDataBundleDto getReferenceDataBundle() {
        return ReferenceDataBundleDto.builder()
                .categories(getCategoryHierarchy(true))
                .employmentTypes(getEmploymentTypes())
                .workplaceArrangements(getWorkplaceArrangements())
                .experienceLevels(getExperienceLevels())
                .educationLevels(getEducationLevels())
                .popularSkills(getPopularSkills(30))
                .popularLocations(searchLocations("", 20, true))
                .build();
    }

    // =========================================================================
    // 5. HELPER METHODS
    // =========================================================================

    private String toSlug(String text) {
        if (text == null) return "";
        return text.trim().toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
    }

    private void logAudit(String actor, String action, String details) {
        SuperAdminAuditLogService auditLogService = auditLogServiceProvider.getIfAvailable();
        if (auditLogService != null && actor != null) {
            try {
                auditLogService.logAction(null, actor, null, null, action, details);
            } catch (Exception ex) {
                log.warn("Failed to write audit log for action: {}", action, ex);
            }
        }
    }

    private void evictTaxonomyCache() {
        CacheInvalidationService cacheService = cacheInvalidationServiceProvider.getIfAvailable();
        if (cacheService != null) {
            try {
                cacheService.clearSpringCache("job_search_filters");
                cacheService.clearSpringCache("hirr_jobs");
            } catch (Exception ex) {
                log.warn("Failed to evict search/taxonomy cache", ex);
            }
        }
    }
}
