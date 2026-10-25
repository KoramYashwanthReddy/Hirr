package com.hyrrapp.recommendation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BatchActivityRequest {

    @NotEmpty(message = "Activities list cannot be empty")
    @Valid
    private List<ActivityRecordRequest> activities;
}
