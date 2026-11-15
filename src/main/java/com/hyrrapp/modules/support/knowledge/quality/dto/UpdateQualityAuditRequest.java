package com.hyrrapp.modules.support.knowledge.quality.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateQualityAuditRequest {

    @Builder.Default
    private List<AuditChecklistItemDto> checklist = new ArrayList<>();

    @Size(max = 2000, message = "Conclusion notes must not exceed 2000 characters")
    private String conclusionNotes;

    private boolean submit;
}

