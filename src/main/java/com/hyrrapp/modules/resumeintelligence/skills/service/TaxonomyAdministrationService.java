package com.hyrrapp.modules.resumeintelligence.skills.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.jobs.taxonomy.dto.SkillCreateUpdateRequest;
import com.hyrrapp.modules.resumeintelligence.skills.dto.SkillReviewItemDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.SkillReviewRejectRequest;
import com.hyrrapp.modules.resumeintelligence.skills.dto.SkillReviewResolveRequest;
import com.hyrrapp.modules.resumeintelligence.skills.dto.SkillTaxonomyAdminDto;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewStatus;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewType;

import java.util.List;

public interface TaxonomyAdministrationService {

    PageResponse<SkillTaxonomyAdminDto> getSkillsAdmin(String query, Long categoryId, Boolean activeOnly, int page, int size);

    SkillTaxonomyAdminDto getSkillById(Long id);

    SkillTaxonomyAdminDto createSkill(SkillCreateUpdateRequest request, String actor);

    SkillTaxonomyAdminDto updateSkill(Long id, SkillCreateUpdateRequest request, String actor);

    void setSkillActive(Long id, boolean active, String actor);

    void deprecateSkill(Long id, boolean deprecated, Long replacementSkillId, String actor);

    void addAlias(Long skillId, String alias, String actor);

    void removeAlias(Long skillId, Long aliasId, String actor);

    PageResponse<SkillReviewItemDto> getReviewItems(SkillReviewStatus status, SkillReviewType type, int page, int size);

    SkillReviewItemDto resolveReviewItem(Long id, SkillReviewResolveRequest request, String actor);

    SkillReviewItemDto rejectReviewItem(Long id, SkillReviewRejectRequest request, String actor);
}

