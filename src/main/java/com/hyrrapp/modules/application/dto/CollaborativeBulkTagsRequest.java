package com.hyrrapp.modules.application.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CollaborativeBulkTagsRequest {

    @NotEmpty(message = "At least one application ID must be provided")
    private List<Long> applicationIds;

    @NotEmpty(message = "At least one tag must be provided")
    private List<String> tags;

    @Builder.Default
    private String action = "ADD"; // ADD, SET, REMOVE
}

