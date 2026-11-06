package com.hyrrapp.modules.resumeintelligence.skills.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.jobs.taxonomy.dto.SkillCreateUpdateRequest;
import com.hyrrapp.modules.jobs.taxonomy.entity.JobCategoryEntity;
import com.hyrrapp.modules.jobs.taxonomy.entity.SkillAlias;
import com.hyrrapp.modules.jobs.taxonomy.repository.JobCategoryRepository;
import com.hyrrapp.modules.jobs.taxonomy.repository.SkillAliasRepository;
import com.hyrrapp.modules.resumeintelligence.skills.dto.SkillReviewItemDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.SkillReviewRejectRequest;
import com.hyrrapp.modules.resumeintelligence.skills.dto.SkillReviewResolveRequest;
import com.hyrrapp.modules.resumeintelligence.skills.dto.SkillTaxonomyAdminDto;
import com.hyrrapp.modules.resumeintelligence.skills.entity.SkillReviewItemEntity;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewStatus;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewType;
import com.hyrrapp.modules.resumeintelligence.skills.repository.SkillReviewItemRepository;
import com.hyrrapp.modules.resumeintelligence.skills.service.TaxonomyAdministrationService;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.repository.SkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class TaxonomyAdministrationServiceImpl implements TaxonomyAdministrationService {

    private final SkillRepository skillRepository;
    private final SkillAliasRepository skillAliasRepository;
    private final JobCategoryRepository categoryRepository;
    private final SkillReviewItemRepository reviewItemRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SkillTaxonomyAdminDto> getSkillsAdmin(String query, Long categoryId, Boolean activeOnly, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by("name").ascending());

        // For simple query or category filtering, retrieve matching skills
        List<Skill> allMatches;
        if (query != null && !query.trim().isBlank()) {
            allMatches = skillRepository.searchByName(query.trim());
        } else if (categoryId != null) {
            allMatches = skillRepository.findByCategoryIdAndIsActiveTrueOrderByNameAsc(categoryId);
        } else {
            allMatches = skillRepository.findAll(Sort.by("name").ascending());
        }

        // In-memory filter for category / active if needed
        List<Skill> filtered = allMatches.stream()
                .filter(s -> categoryId == null || categoryId.equals(s.getCategoryId()))
                .filter(s -> activeOnly == null || !activeOnly || Boolean.TRUE.equals(s.getIsActive()))
                .collect(Collectors.toList());

        int totalElements = filtered.size();
        int totalPages = (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, totalElements);
        int toIndex = Math.min(fromIndex + safeSize, totalElements);

        List<SkillTaxonomyAdminDto> dtoList = filtered.subList(fromIndex, toIndex).stream()
                .map(this::mapSkillToAdminDto)
                .collect(Collectors.toList());

        return PageResponse.<SkillTaxonomyAdminDto>builder()
                .content(dtoList)
                .page(safePage)
                .size(safeSize)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .last(safePage >= totalPages - 1)
                .first(safePage == 0)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public SkillTaxonomyAdminDto getSkillById(Long id) {
        Skill skill = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with id: " + id));
        return mapSkillToAdminDto(skill);
    }

    @Override
    @Transactional
    public SkillTaxonomyAdminDto createSkill(SkillCreateUpdateRequest request, String actor) {
        if (request == null || request.getName() == null || request.getName().trim().isBlank()) {
            throw new BadRequestException("Skill name is required");
        }
        String name = request.getName().trim();
        String searchKey = name.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");

        if (skillRepository.existsByNameIgnoreCase(name)) {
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
                .isDeprecated(false)
                .build();

        Skill saved = skillRepository.save(skill);

        if (request.getAliases() != null && !request.getAliases().isEmpty()) {
            for (String alias : request.getAliases()) {
                addAliasInternal(saved.getId(), alias);
            }
        }

        log.info("Administrator [{}] created canonical skill [{}] (id: {})", actor, saved.getName(), saved.getId());
        return mapSkillToAdminDto(saved);
    }

    @Override
    @Transactional
    public SkillTaxonomyAdminDto updateSkill(Long id, SkillCreateUpdateRequest request, String actor) {
        Skill skill = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with id: " + id));

        if (request.getName() != null && !request.getName().trim().isBlank()) {
            String newName = request.getName().trim();
            Optional<Skill> existing = skillRepository.findByNameIgnoreCase(newName);
            if (existing.isPresent() && !existing.get().getId().equals(id)) {
                throw new BadRequestException("Skill name already in use: " + newName);
            }
            skill.setName(newName);
            skill.setSearchKey(newName.toLowerCase(Locale.ROOT).replaceAll("\\s+", " "));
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
            for (String alias : request.getAliases()) {
                addAliasInternal(saved.getId(), alias);
            }
        }

        log.info("Administrator [{}] updated canonical skill [{}] (id: {})", actor, saved.getName(), saved.getId());
        return mapSkillToAdminDto(saved);
    }

    @Override
    @Transactional
    public void setSkillActive(Long id, boolean active, String actor) {
        Skill skill = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with id: " + id));
        skill.setIsActive(active);
        skillRepository.save(skill);
        log.info("Administrator [{}] set skill [{}] active status to {}", actor, id, active);
    }

    @Override
    @Transactional
    public void deprecateSkill(Long id, boolean deprecated, Long replacementSkillId, String actor) {
        Skill skill = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with id: " + id));

        if (deprecated && replacementSkillId != null) {
            if (replacementSkillId.equals(id)) {
                throw new BadRequestException("A skill cannot be its own replacement");
            }
            Skill replacement = skillRepository.findById(replacementSkillId)
                    .orElseThrow(() -> new ResourceNotFoundException("Replacement skill not found with id: " + replacementSkillId));
            skill.setParentSkillId(replacement.getId());
        }

        skill.setIsDeprecated(deprecated);
        if (deprecated) {
            skill.setIsActive(false); // Inactivate when deprecated
        }
        skillRepository.save(skill);
        log.info("Administrator [{}] set skill [{}] deprecation to {} with replacement [{}]",
                actor, id, deprecated, replacementSkillId);
    }

    @Override
    @Transactional
    public void addAlias(Long skillId, String alias, String actor) {
        Skill skill = skillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with id: " + skillId));
        addAliasInternal(skill.getId(), alias);
        log.info("Administrator [{}] added alias [{}] to skill [{}]", actor, alias, skill.getName());
    }

    @Override
    @Transactional
    public void removeAlias(Long skillId, Long aliasId, String actor) {
        SkillAlias sa = skillAliasRepository.findById(aliasId)
                .orElseThrow(() -> new ResourceNotFoundException("Alias not found with id: " + aliasId));
        if (!sa.getSkillId().equals(skillId)) {
            throw new BadRequestException("Alias does not belong to specified skill");
        }
        skillAliasRepository.delete(sa);
        log.info("Administrator [{}] removed alias id [{}] from skill [{}]", actor, aliasId, skillId);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<SkillReviewItemDto> getReviewItems(SkillReviewStatus status, SkillReviewType type, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by("createdAt").descending());

        Page<SkillReviewItemEntity> pageResult = reviewItemRepository.searchReviewItems(status, type, pageable);

        return PageResponse.of(pageResult, this::mapReviewItemToDto);
    }

    @Override
    @Transactional
    public SkillReviewItemDto resolveReviewItem(Long id, SkillReviewResolveRequest request, String actor) {
        SkillReviewItemEntity item = reviewItemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Review item not found with id: " + id));

        if (item.getStatus() != SkillReviewStatus.PENDING) {
            throw new BadRequestException("Review item has already been resolved or rejected: " + item.getStatus());
        }

        if ("MAP_ALIAS".equalsIgnoreCase(request.getResolutionMode())) {
            if (request.getTargetSkillId() == null) {
                throw new BadRequestException("Target skill ID is required when mapping as alias");
            }
            Skill targetSkill = skillRepository.findById(request.getTargetSkillId())
                    .orElseThrow(() -> new ResourceNotFoundException("Target skill not found with id: " + request.getTargetSkillId()));

            addAliasInternal(targetSkill.getId(), item.getTerm());

            item.setStatus(SkillReviewStatus.MAPPED_AS_ALIAS);
            item.setResolvedSkillId(targetSkill.getId());
            item.setResolvedBy(actor);
            item.setResolvedAt(LocalDateTime.now());
        } else if ("CREATE_SKILL".equalsIgnoreCase(request.getResolutionMode())) {
            String skillName = request.getNewSkillName() != null && !request.getNewSkillName().trim().isBlank()
                    ? request.getNewSkillName().trim()
                    : item.getTerm();

            SkillCreateUpdateRequest createReq = new SkillCreateUpdateRequest();
            createReq.setName(skillName);
            createReq.setCategory(request.getNewSkillCategory() != null ? request.getNewSkillCategory() : "Software Engineering");
            createReq.setCategoryId(request.getNewSkillCategoryId());
            createReq.setDescription(request.getDescription());
            createReq.setIsActive(true);

            SkillTaxonomyAdminDto created = createSkill(createReq, actor);

            item.setStatus(SkillReviewStatus.APPROVED_AS_NEW_SKILL);
            item.setResolvedSkillId(created.getId());
            item.setResolvedBy(actor);
            item.setResolvedAt(LocalDateTime.now());
        } else {
            throw new BadRequestException("Invalid resolution mode: " + request.getResolutionMode());
        }

        SkillReviewItemEntity saved = reviewItemRepository.save(item);
        log.info("Administrator [{}] resolved review item [{}] with mode [{}]", actor, id, request.getResolutionMode());
        return mapReviewItemToDto(saved);
    }

    @Override
    @Transactional
    public SkillReviewItemDto rejectReviewItem(Long id, SkillReviewRejectRequest request, String actor) {
        SkillReviewItemEntity item = reviewItemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Review item not found with id: " + id));

        if (item.getStatus() != SkillReviewStatus.PENDING) {
            throw new BadRequestException("Review item has already been processed: " + item.getStatus());
        }

        item.setStatus(SkillReviewStatus.REJECTED);
        item.setResolvedBy(actor);
        item.setResolvedAt(LocalDateTime.now());

        SkillReviewItemEntity saved = reviewItemRepository.save(item);
        log.info("Administrator [{}] rejected review item [{}]", actor, id);
        return mapReviewItemToDto(saved);
    }

    private void addAliasInternal(Long skillId, String alias) {
        if (alias == null || alias.trim().isBlank()) return;
        String clean = alias.trim();
        String norm = clean.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");

        // Conflict check
        Optional<SkillAlias> existing = skillAliasRepository.findByNormalizedAlias(norm);
        if (existing.isPresent()) {
            if (!existing.get().getSkillId().equals(skillId)) {
                throw new BadRequestException("Skill alias '" + clean + "' is already assigned to another skill (ID: "
                        + existing.get().getSkillId() + ")");
            }
            return;
        }

        // Also ensure alias does not conflict with another canonical skill name
        Optional<Skill> skillWithName = skillRepository.findByNameIgnoreCase(clean);
        if (skillWithName.isPresent() && !skillWithName.get().getId().equals(skillId)) {
            throw new BadRequestException("Skill alias '" + clean + "' conflicts with an existing canonical skill name");
        }

        SkillAlias sa = SkillAlias.builder()
                .skillId(skillId)
                .alias(clean)
                .normalizedAlias(norm)
                .isActive(true)
                .build();
        skillAliasRepository.save(sa);
    }

    private SkillTaxonomyAdminDto mapSkillToAdminDto(Skill skill) {
        List<String> aliasList = skillAliasRepository.findBySkillId(skill.getId()).stream()
                .map(SkillAlias::getAlias)
                .collect(Collectors.toList());

        String parentName = null;
        if (skill.getParentSkillId() != null) {
            parentName = skillRepository.findById(skill.getParentSkillId())
                    .map(Skill::getName)
                    .orElse(null);
        }

        return SkillTaxonomyAdminDto.builder()
                .id(skill.getId())
                .name(skill.getName())
                .searchKey(skill.getSearchKey())
                .category(skill.getCategory())
                .categoryId(skill.getCategoryId())
                .description(skill.getDescription())
                .isActive(skill.getIsActive())
                .isDeprecated(skill.getIsDeprecated())
                .parentSkillId(skill.getParentSkillId())
                .parentSkillName(parentName)
                .aliases(aliasList)
                .createdAt(skill.getCreatedAt())
                .updatedAt(skill.getUpdatedAt())
                .build();
    }

    private SkillReviewItemDto mapReviewItemToDto(SkillReviewItemEntity entity) {
        List<Long> suggestedList = new ArrayList<>();
        if (entity.getSuggestedSkillIds() != null && !entity.getSuggestedSkillIds().isBlank()) {
            for (String part : entity.getSuggestedSkillIds().split(",")) {
                try {
                    suggestedList.add(Long.parseLong(part.trim()));
                } catch (NumberFormatException ignored) {}
            }
        }

        String resolvedName = null;
        if (entity.getResolvedSkillId() != null) {
            resolvedName = skillRepository.findById(entity.getResolvedSkillId())
                    .map(Skill::getName)
                    .orElse(null);
        }

        return SkillReviewItemDto.builder()
                .id(entity.getId())
                .term(entity.getTerm())
                .normalizedTerm(entity.getNormalizedTerm())
                .sourceType(entity.getSourceType())
                .documentId(entity.getDocumentId())
                .candidateId(entity.getCandidateId())
                .reviewType(entity.getReviewType())
                .suggestedSkillIds(suggestedList)
                .status(entity.getStatus())
                .resolvedSkillId(entity.getResolvedSkillId())
                .resolvedSkillName(resolvedName)
                .resolvedBy(entity.getResolvedBy())
                .resolvedAt(entity.getResolvedAt())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

