package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateStatusRequest {

    private Boolean active;
    private String status;

    public UpdateStatusRequest(Boolean active) {
        this.active = active;
    }

    public String getResolvedStatus() {
        if (status != null && !status.trim().isEmpty()) {
            return status;
        }
        if (active != null) {
            return active ? "ACTIVE" : "SUSPENDED";
        }
        return "ACTIVE";
    }
}

