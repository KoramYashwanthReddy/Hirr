package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.ConflictResolutionStrategy;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveConflictRequest {

    @NotNull(message = "Resolution strategy is required")
    private ConflictResolutionStrategy resolutionStrategy;

    private String resolutionNotes;
}
