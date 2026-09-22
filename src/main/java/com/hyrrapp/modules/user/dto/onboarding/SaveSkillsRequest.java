package com.hyrrapp.modules.user.dto.onboarding;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaveSkillsRequest {

    @NotEmpty(message = "At least one skill must be selected")
    @Size(max = 20, message = "Maximum of 20 skills can be selected during onboarding")
    private List<String> skills;
}
