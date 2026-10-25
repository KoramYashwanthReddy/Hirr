package com.hyrrapp.identity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserSessionDto {
    private String sessionId;
    private String deviceInfo;
    private String ipAddress;
    private Instant createdAt;
    private Instant lastActiveAt;
    private boolean current;
}
