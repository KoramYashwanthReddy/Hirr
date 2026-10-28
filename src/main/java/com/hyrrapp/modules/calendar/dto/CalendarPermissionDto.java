package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.CalendarAccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarPermissionDto {

    private Long id;
    private Long calendarId;
    private Long granteeUserId;
    private String granteeName;
    private String granteeEmail;
    private String granteeRole;
    private CalendarAccessLevel permissionLevel;
    private Long grantedByUserId;
    private String grantedByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public CalendarAccessLevel getAccessLevel() {
        return permissionLevel;
    }
}
