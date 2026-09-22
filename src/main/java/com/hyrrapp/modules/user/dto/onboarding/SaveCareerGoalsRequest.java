package com.hyrrapp.modules.user.dto.onboarding;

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
public class SaveCareerGoalsRequest {

    @NotEmpty(message = "At least one career goal must be selected")
    private List<String> goals;
}
