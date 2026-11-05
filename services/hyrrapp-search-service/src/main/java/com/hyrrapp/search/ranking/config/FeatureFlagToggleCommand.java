package com.hyrrapp.search.ranking.config;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureFlagToggleCommand {

    @NotNull(message = "enabled flag must not be null")
    private Boolean enabled;
}

