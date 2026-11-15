package com.hyrrapp.modules.support.ticket.creation.dto;

import com.hyrrapp.modules.support.ticket.classification.dto.CategoryDto;
import com.hyrrapp.modules.support.ticket.classification.dto.CustomFieldDefinitionDto;
import com.hyrrapp.modules.support.ticket.classification.dto.SubcategoryDto;
import com.hyrrapp.modules.support.ticket.classification.dto.TagDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GuidedTicketFormConfigDto {
    private Long requesterUserId;
    private String requesterEmail;
    private String requesterName;
    @com.fasterxml.jackson.annotation.JsonProperty("isSupportAgent")
    private boolean isSupportAgent;
    private List<String> availableCompanyContexts;
    private List<CategoryDto> categories;
    private Map<Long, List<SubcategoryDto>> subcategoriesByCategory;
    private List<TagDto> popularTags;
    private List<CustomFieldDefinitionDto> globalCustomFields;
    private List<String> supportedUrgencies;
    private List<String> supportedImpacts;
}

