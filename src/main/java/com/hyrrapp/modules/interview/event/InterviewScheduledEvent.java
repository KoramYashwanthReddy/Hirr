package com.hyrrapp.modules.interview.event;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class InterviewScheduledEvent {
    private final Long interviewId;
    private final String actorEmail;
}

