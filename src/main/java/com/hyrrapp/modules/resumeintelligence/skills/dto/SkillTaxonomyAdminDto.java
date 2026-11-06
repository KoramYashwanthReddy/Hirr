package com.hyrrapp.modules.resumeintelligence.skills.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillTaxonomyAdminDto {

    private Long id;
    private String name;
    private String searchKey;
    private String category;
    private Long categoryId;
    private String description;
    private Boolean isActive;
    private Boolean isDeprecated;
    private Long parentSkillId;
    private String parentSkillName;

    @Builder.Default
    private List<String> aliases = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

