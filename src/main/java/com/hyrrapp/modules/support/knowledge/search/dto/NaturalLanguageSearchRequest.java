package com.hyrrapp.modules.support.knowledge.search.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NaturalLanguageSearchRequest {

    @NotBlank(message = "Search query is required")
    @Size(min = 2, max = 500, message = "Query length must be between 2 and 500 characters")
    private String query;

    private String categoryId;

    @Builder.Default
    private String contextType = "HELP_CENTER_SEARCH";

    @Builder.Default
    private int page = 0;

    @Builder.Default
    private int size = 10;
}

