package com.hyrrapp.modules.recruitment.talentpool.dto;

import com.hyrrapp.modules.recruitment.talentpool.entity.MemberSource;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddPoolMemberRequest {

    @NotNull(message = "Candidate user ID is required")
    private Long candidateUserId;

    @Size(max = 500, message = "Inclusion reason must not exceed 500 characters")
    private String inclusionReason;

    private List<String> tags;

    private MemberSource source;
}

