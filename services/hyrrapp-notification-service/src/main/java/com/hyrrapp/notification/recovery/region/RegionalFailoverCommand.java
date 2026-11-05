package com.hyrrapp.notification.recovery.region;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegionalFailoverCommand {

    private String sourceRegionId;

    @NotBlank(message = "Target region ID cannot be blank")
    private String targetRegionId;

    private String actor;

    @NotBlank(message = "Justification for regional failover is required")
    private String justification;

    @Builder.Default
    private boolean dryRun = false;

    @Builder.Default
    private boolean force = false;

    public RegionalFailoverCommand(String targetRegionId, String actor, String justification) {
        this.targetRegionId = targetRegionId;
        this.actor = actor;
        this.justification = justification;
        this.dryRun = false;
        this.force = false;
    }

    // Accessors for method-style and record-style calls
    public String sourceRegionId() {
        return sourceRegionId != null ? sourceRegionId : "us-east-1";
    }

    public String targetRegionId() {
        return targetRegionId;
    }

    public String actor() {
        return actor;
    }

    public String operator() {
        return actor;
    }

    public String justification() {
        return justification;
    }

    public String reason() {
        return justification;
    }

    public boolean dryRun() {
        return dryRun;
    }

    public boolean force() {
        return force;
    }

    public boolean forceUncleanFailover() {
        return force;
    }
}
