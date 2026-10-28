package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.hyrrapp.modules.calendar.entity.CalendarAccessLevel;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GrantCalendarPermissionRequest {

    private Long granteeUserId;

    private String granteeEmail;

    private String granteeRole;

    @NotNull(message = "Permission level is required")
    @JsonAlias({"accessLevel", "level", "permission"})
    private CalendarAccessLevel permissionLevel;

    @JsonProperty("accessLevel")
    public CalendarAccessLevel getAccessLevel() {
        return permissionLevel;
    }

    public void setAccessLevel(CalendarAccessLevel accessLevel) {
        if (this.permissionLevel == null) {
            this.permissionLevel = accessLevel;
        }
    }
}
