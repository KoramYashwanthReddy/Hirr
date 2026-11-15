package com.hyrrapp.modules.support.improvement.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.improvement.dto.CoachingSessionDto;
import com.hyrrapp.modules.support.improvement.dto.CompleteCoachingRequest;
import com.hyrrapp.modules.support.improvement.dto.ScheduleCoachingRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface AgentCoachingService {

    CoachingSessionDto scheduleSession(ScheduleCoachingRequest request, UserPrincipal principal);

    CoachingSessionDto rescheduleSession(String sessionId, LocalDateTime newStart, LocalDateTime newEnd, String reason, UserPrincipal principal);

    CoachingSessionDto cancelSession(String sessionId, String reason, UserPrincipal principal);

    CoachingSessionDto completeSession(String sessionId, CompleteCoachingRequest request, UserPrincipal principal);

    CoachingSessionDto getSession(String sessionId, UserPrincipal principal);

    Page<CoachingSessionDto> searchSessions(Long coachId, Long agentId, String status, Pageable pageable, UserPrincipal principal);
}

