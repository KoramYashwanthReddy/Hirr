package com.hyrrapp.modules.support.privacy.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReleaseLegalHoldRequest {

    @NotBlank(message = "Release notes are required")
    private String releaseNotes;
}

