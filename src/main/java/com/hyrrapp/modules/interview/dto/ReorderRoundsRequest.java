package com.hyrrapp.modules.interview.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReorderRoundsRequest {

    @NotEmpty(message = "Ordered round IDs must not be empty")
    private List<Long> roundIds;
}

