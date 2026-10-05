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
        this.status = active != null && active ? "ACTIVE" : "SUSPENDED";
    }

    public UpdateStatusRequest(String status) {
        this.status = status;
        this.active = status != null && ("ACTIVE".equalsIgnoreCase(status.trim()) || "ENABLED".equalsIgnoreCase(status.trim()));
    }

    public Boolean getActive() {
        if (active != null) {
            return active;
        }
        if (status != null && !status.trim().isEmpty()) {
            String s = status.trim().toUpperCase();
            return "ACTIVE".equals(s) || "ENABLED".equals(s);
        }
        return true;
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

