package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignRelationshipOwnerRequest {

    @NotNull(message = "newOwnerId is required")
    private Long newOwnerId;

    private String newOwnerName;

    private String reassignmentReason;
}

