package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.CalendarScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarDto {
    private Long id;
    private String name;
    private String description;
    private CalendarScope scope;
    private Long ownerUserId;
    private String ownerName;
    private Long companyId;
    private String companyName;
    private String timezone;
    private String color;
    private boolean isPrimary;
    private boolean isActive;
    private Long eventCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
