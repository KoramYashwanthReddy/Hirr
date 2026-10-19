package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.AttendanceStatus;
import com.hyrrapp.modules.calendar.entity.CalendarParticipantRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventAttendanceDto {
    private Long id;
    private Long eventId;
    private Long participantId;
    private Long userId;
    private String email;
    private String name;
    private CalendarParticipantRole role;
    private AttendanceStatus status;
    private LocalDateTime checkInTime;
    private LocalDateTime checkOutTime;
    private String notes;
    private String absenceReason;
    private Long recordedByUserId;
    private String recordedByEmail;
    private String recordedByName;
    private LocalDateTime recordedAt;
    private LocalDateTime updatedAt;
}
