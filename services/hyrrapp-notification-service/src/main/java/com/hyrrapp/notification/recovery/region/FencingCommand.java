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
public class FencingCommand {

    @NotBlank(message = "Region ID to fence cannot be blank")
    private String regionId;

    @Builder.Default
    private boolean fenced = true;

    private String actor;

    @NotBlank(message = "Fencing reason is required")
    private String reason;

    public FencingCommand(String regionId, String actor, String reason) {
        this.regionId = regionId;
        this.fenced = true;
        this.actor = actor;
        this.reason = reason;
    }

    public boolean isFenced() {
        return fenced;
    }
}
