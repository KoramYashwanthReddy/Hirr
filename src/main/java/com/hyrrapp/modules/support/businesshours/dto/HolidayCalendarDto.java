package com.hyrrapp.modules.support.businesshours.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HolidayCalendarDto {

    private String id;
    private String name;
    private String description;
    private String timezone;
    private String tenantId;
    private ScheduleStatus status;

    @Builder.Default
    private List<HolidayEntryDto> holidays = new ArrayList<>();

    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String lastUpdatedBy;

    public void validate() {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Calendar name is required");
        }
        if (timezone != null && !timezone.isBlank()) {
            try {
                ZoneId.of(timezone);
            } catch (Exception e) {
                throw new IllegalArgumentException("Invalid timezone identifier: " + timezone);
            }
        }
    }
}

