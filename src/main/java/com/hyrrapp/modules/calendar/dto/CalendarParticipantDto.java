package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.CalendarParticipantRole;
import com.hyrrapp.modules.calendar.entity.CalendarParticipantStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarParticipantDto {
    private Long id;
    private Long eventId;
    private Long userId;
    private String email;
    private String name;
    private CalendarParticipantRole role;
    private CalendarParticipantStatus status;
    private com.hyrrapp.modules.calendar.entity.AttendanceStatus attendanceStatus;
    private LocalDateTime invitedAt;
    private LocalDateTime respondedAt;
}
