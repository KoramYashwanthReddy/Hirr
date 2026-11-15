package com.hyrrapp.modules.support.businesshours.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.util.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BusinessScheduleDto {

    private String id;
    private String name;
    private String description;
    private String timezone;
    private ScheduleStatus status;
    private String scope;
    private String tenantId;
    private boolean isDefault;
    private String holidayCalendarId;

    @Builder.Default
    private List<OperatingPeriodDto> operatingPeriods = new ArrayList<>();

    private Instant createdAt;
    private Instant updatedAt;
    private Instant activatedAt;
    private Instant deactivatedAt;
    private String createdBy;
    private String lastUpdatedBy;

    public void validate() {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Schedule name is required");
        }
        if (timezone == null || timezone.isBlank()) {
            throw new IllegalArgumentException("Schedule timezone is required");
        }
        try {
            ZoneId.of(timezone);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid timezone identifier: " + timezone);
        }

        if (operatingPeriods != null) {
            Map<DayOfWeek, List<OperatingPeriodDto>> dayMap = new HashMap<>();
            for (OperatingPeriodDto period : operatingPeriods) {
                period.validate();
                dayMap.computeIfAbsent(period.getDayOfWeek(), k -> new ArrayList<>()).add(period);
            }

            // Check for overlaps within the same day
            for (Map.Entry<DayOfWeek, List<OperatingPeriodDto>> entry : dayMap.entrySet()) {
                List<OperatingPeriodDto> periods = entry.getValue();
                periods.sort(Comparator.comparing(OperatingPeriodDto::getStartTime));
                for (int i = 0; i < periods.size() - 1; i++) {
                    OperatingPeriodDto current = periods.get(i);
                    OperatingPeriodDto next = periods.get(i + 1);
                    if (current.getEndTime().isAfter(next.getStartTime())) {
                        throw new IllegalArgumentException(
                                "Overlapping operating periods detected on " + entry.getKey() + ": " +
                                        current.getStartTime() + "-" + current.getEndTime() + " and " +
                                        next.getStartTime() + "-" + next.getEndTime()
                        );
                    }
                }
            }
        }
    }
}

