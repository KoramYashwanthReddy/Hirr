package com.hyrrapp.modules.recruitment.compensation.dto;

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
public class SavedComparisonResponseDto {

    private Long id;
    private Long candidateId;
    private String title;
    private String notes;

    @Builder.Default
    private List<ComparisonItemReference> items = new ArrayList<>();

    private CompensationComparisonMatrixDto matrix;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

