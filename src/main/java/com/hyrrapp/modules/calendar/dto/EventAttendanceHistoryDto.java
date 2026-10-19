package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.AttendanceStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventAttendanceHistoryDto {
    private Long id;
    private Long attendanceId;
    private Long eventId;
    private Long participantId;
    private AttendanceStatus previousStatus;
    private AttendanceStatus newStatus;
    private Long changedByUserId;
    private String changedByEmail;
    private String changedByName;
    private LocalDateTime changedAt;
    private String reason;
}
