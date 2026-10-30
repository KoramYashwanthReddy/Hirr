package com.hyrrapp.modules.candidate.interviewprep.dto;

import com.hyrrapp.modules.candidate.interviewprep.entity.PrepChecklistCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateChecklistItemRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 255, message = "Title must not exceed 255 characters")
    private String title;

    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    @Builder.Default
    private PrepChecklistCategory category = PrepChecklistCategory.GENERAL;

    private Instant dueDate;

    @Builder.Default
    private Integer displayOrder = 0;
}

