package com.hyrrapp.modules.referral.lifecycle.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReferralLifecycleStateDto {
    private Long submissionId;
    private Long companyId;
    private ReferralLifecycleState currentState;

    @JsonProperty("isTerminal")
    private boolean isTerminal;

    private Long version;
    private LocalDateTime lastTransitionAt;
    private ReferralTransitionId lastTransitionId;
    private String lastTransitionReason;
    private List<AvailableTransitionDto> permittedTransitions;
    private List<String> unresolvedPrerequisites;
}

