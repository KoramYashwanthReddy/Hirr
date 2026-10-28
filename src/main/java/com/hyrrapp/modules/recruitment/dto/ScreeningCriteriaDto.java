package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScreeningCriteriaDto {

    private Long id;
    private Long jobId;
    private Long companyId;

    @Builder.Default
    private Integer version = 1;

    @NotBlank(message = "Criteria title is required")
    private String title;

    private String description;

    @Builder.Default
    private BigDecimal minimumPassingScore = BigDecimal.valueOf(70.0);

    @Builder.Default
    private Boolean isWeighted = true;

    @Builder.Default
    private Boolean isActive = true;

    @Valid
    @Builder.Default
    private List<ScreeningCriterionItemDto> items = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
