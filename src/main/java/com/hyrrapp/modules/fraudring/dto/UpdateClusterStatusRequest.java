package com.hyrrapp.modules.fraudring.dto;

import com.hyrrapp.modules.fraudring.model.ClusterStatus;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateClusterStatusRequest {

    @NotNull(message = "Cluster status is required")
    private ClusterStatus status;

    private String reviewNotes;
}

