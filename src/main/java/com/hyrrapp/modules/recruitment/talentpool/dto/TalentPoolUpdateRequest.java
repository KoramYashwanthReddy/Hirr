package com.hyrrapp.modules.recruitment.talentpool.dto;

import com.hyrrapp.modules.recruitment.talentpool.entity.TalentPoolSharingScope;
import com.hyrrapp.modules.recruitment.talentpool.entity.TalentPoolStatus;
import jakarta.validation.constraints.Size;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TalentPoolUpdateRequest {

    @Size(max = 150, message = "Talent pool name must not exceed 150 characters")
    private String name;

    private String description;

    @Size(max = 50, message = "Category must not exceed 50 characters")
    private String category;

    private TalentPoolSharingScope sharingScope;

    private TalentPoolStatus status;
}

