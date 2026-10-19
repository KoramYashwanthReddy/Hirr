package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventParticipantSummaryDto {

    private Long eventId;

    private int totalCount;

    private int acceptedCount;

    private int declinedCount;

    private int tentativeCount;

    private int needsActionCount;

    @Builder.Default
    private List<CalendarParticipantDto> participants = new ArrayList<>();
}
