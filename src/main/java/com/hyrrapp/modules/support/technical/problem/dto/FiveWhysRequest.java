package com.hyrrapp.modules.support.technical.problem.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FiveWhysRequest {

    @NotEmpty(message = "At least one Five Whys step is required")
    @Valid
    private List<FiveWhysStepDto> steps;
}
