package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClarificationRequest {

    @NotBlank(message = "Stage key is required")
    private String stageKey;

    @NotBlank(message = "Message content is required")
    @Size(min = 10, max = 2000, message = "Clarification message must be between 10 and 2000 characters")
    private String message;

    @NotBlank(message = "Category is required")
    private String category;

    @Builder.Default
    private List<String> affectedFields = new ArrayList<>();

    private boolean isInternalOnly;
}
